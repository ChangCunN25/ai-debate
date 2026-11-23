package org.example.aihelper.debate.orchestrator;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.response.ChatResponse;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.example.aihelper.debate.agent.DebateAgent;
import org.example.aihelper.debate.agent.DebateMemoryStore;
import org.example.aihelper.debate.mapper.DebateRecordMapper;
import org.example.aihelper.debate.model.DebateRecord;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

/**
 * 辩论编排器 —— 整个辩论系统的"指挥家"。
 * <p>
 * 职责：
 * 1. 管理每场辩论的 SSE 水龙头（Sinks.Many），前端通过它实时接收数据
 * 2. 控制辩论轮次：正方 → 反方 → 正方 → 反方 → ...
 * 3. 辩论结束后调用 AI 归纳双方论点
 * 4. 用户投票后写入 MySQL
 * <p>
 * 两类运行时状态：
 * - sinks: tempId → SSE 水龙头，使用 ConcurrentHashMap 支持跨线程读写
 * - pendingDebates: tempId → 待投票归纳结果，使用 Caffeine 限制容量并自动过期
 * <p>
 * sinks 为什么用 ConcurrentHashMap？
 * 后台辩论线程 和 用户投票的 HTTP 线程 可能同时操作同一个 Map，
 * 普通 HashMap 并发读写会出问题，ConcurrentHashMap 线程安全。
 */
@Slf4j
@Service
public class DebateOrchestrator {

    @Resource
    private DebateAgent proDebateAgent;

    @Resource
    private DebateAgent conDebateAgent;

    @Resource
    private DebateRecordMapper debateRecordMapper;

    /** 非流式的聊天模型，用于辩论结束后的归纳总结 */
    @Resource(name = "MyqwenChatModel")
    private ChatModel chatModel;

    @Resource
    private DebateMemoryStore debateMemoryStore;

    @Resource(name = "debateTaskExecutor")
    private Executor debateTaskExecutor;

    private final ObjectMapper objectMapper = new ObjectMapper();

    /** tempId → SSE 水龙头。前端通过 Flux 从水龙头接数据 */
    private final ConcurrentHashMap<String, Sinks.Many<DebateEvent>> sinks = new ConcurrentHashMap<>();

    /** tempId → 辩论结束后暂存的归纳结果；超过 TTL 未投票会自动释放。 */
    private final Cache<String, PendingDebate> pendingDebates;

    /** 内存暂存的辩论归纳结果 */
    private record PendingDebate(String topic, int totalRounds, String proSummary, String conSummary) {
    }

    public DebateOrchestrator(
            @Value("${debate.pending.max-size:1000}") long pendingMaxSize,
            @Value("${debate.pending.ttl-minutes:30}") long pendingTtlMinutes) {
        this.pendingDebates = Caffeine.newBuilder()
                .maximumSize(Math.max(1, pendingMaxSize))
                .expireAfterWrite(Duration.ofMinutes(Math.max(1, pendingTtlMinutes)))
                .build();
    }

    // ==================== SSE 水龙头管理 ====================

    /**
     * 为一个新辩论创建 SSE 水龙头。
     * 返回的 Flux（水管）交给 Controller → 前端 SSE 连接。
     */
    public Sinks.Many<DebateEvent> createSink(String tempId) {
        Sinks.Many<DebateEvent> sink = Sinks.many().unicast().onBackpressureBuffer();
        sinks.put(tempId, sink);
        return sink;
    }

    public Sinks.Many<DebateEvent> getSink(String tempId) {
        return sinks.get(tempId);
    }

    public void removeSink(String tempId) {
        sinks.remove(tempId);
    }

    // ==================== 辩论主流程 ====================

    /**
     * 启动一场辩论。用 CompletableFuture.runAsync 在后台线程执行，
     * 主 HTTP 线程立刻返回 SSE 连接，不会卡住。
     */
    public void startDebate(String tempId, String topic, int totalRounds) {
        Sinks.Many<DebateEvent> sink = sinks.get(tempId);
        if (sink == null) {
            log.warn("No sink found for tempId: {}", tempId);
            return;
        }

        try {
            CompletableFuture.runAsync(
                    () -> runDebate(tempId, topic, totalRounds, sink),
                    debateTaskExecutor
            ).exceptionally(error -> {
                handleAsyncFailure(tempId, sink, error);
                return null;
            });
        } catch (RejectedExecutionException e) {
            // 队列已满时 runAsync 会在当前请求线程直接抛异常，这里转换成 SSE 可见错误。
            handleAsyncFailure(tempId, sink, e);
        }
    }

    private void handleAsyncFailure(String tempId, Sinks.Many<DebateEvent> sink, Throwable error) {
        log.error("Failed to schedule debate: tempId={}", tempId, error);
        sink.tryEmitNext(DebateEvent.error("当前辩论任务较多，请稍后重试"));
        sink.tryEmitComplete();
        debateMemoryStore.clearDebate(tempId);
    }

    /** 后台线程执行的辩论核心逻辑 */
    private void runDebate(String tempId, String topic, int totalRounds, Sinks.Many<DebateEvent> sink) {
        try {
            // 1. 通知前端：辩论开始
            sink.tryEmitNext(DebateEvent.debateStarted(tempId, topic, totalRounds));

            // 每个 AI 辩手有独立的记忆空间（通过 memoryId 隔离）
            String proMemoryId = tempId + "-pro";
            String conMemoryId = tempId + "-con";

            StringBuilder proTranscript = new StringBuilder(); // 正方全部发言（用于归纳）
            StringBuilder conTranscript = new StringBuilder(); // 反方全部发言（用于归纳）
            String lastConSpeech = null;
            String lastProSpeech = null;

            // 2. 逐轮辩论
            for (int round = 1; round <= totalRounds; round++) {
                // —— 正方发言 ——
                sink.tryEmitNext(DebateEvent.roundStarted(round, "PRO"));
                String proUserMsg = buildUserMessage(topic, round, totalRounds, "正方", lastConSpeech);
                String proSpeech = executeTurn(proDebateAgent, proMemoryId, proUserMsg, sink);
                proTranscript.append("【第").append(round).append("轮正方】").append(proSpeech).append("\n");
                lastProSpeech = proSpeech;
                sink.tryEmitNext(DebateEvent.speechCompleted(round, "PRO", proSpeech));

                // —— 反方发言 ——
                sink.tryEmitNext(DebateEvent.roundStarted(round, "CON"));
                String conUserMsg = buildUserMessage(topic, round, totalRounds, "反方", lastProSpeech);
                String conSpeech = executeTurn(conDebateAgent, conMemoryId, conUserMsg, sink);
                conTranscript.append("【第").append(round).append("轮反方】").append(conSpeech).append("\n");
                lastConSpeech = conSpeech;
                sink.tryEmitNext(DebateEvent.speechCompleted(round, "CON", conSpeech));

                sink.tryEmitNext(DebateEvent.roundCompleted(round));
            }

            // 3. 辩论结束 → AI 归纳双方论点
            sink.tryEmitNext(DebateEvent.summarizing());
            String proSummary = "";
            String conSummary = "";
            try {
                String summaryJson = generateSummary(topic, proTranscript.toString(), conTranscript.toString());
                JsonNode node = objectMapper.readTree(summaryJson);
                proSummary = node.has("pro") ? node.get("pro").asText() : "";
                conSummary = node.has("con") ? node.get("con").asText() : "";
            } catch (Exception e) {
                log.error("Failed to parse summary JSON", e);
                proSummary = "归纳失败";
                conSummary = "归纳失败";
            }

            // 4. 暂存归纳结果，等待用户投票（不投票不写库）
            pendingDebates.put(tempId, new PendingDebate(topic, totalRounds, proSummary, conSummary));
            sink.tryEmitNext(DebateEvent.debateCompleted(tempId, proSummary, conSummary));

        } catch (Exception e) {
            log.error("Debate error for tempId: {}", tempId, e);
            sink.tryEmitNext(DebateEvent.error("辩论异常: " + e.getMessage()));
        } finally {
            // 本场模型调用已经结束，立即释放正反方上下文；待投票摘要由独立 TTL 缓存保存。
            debateMemoryStore.clearDebate(tempId);
            sink.tryEmitComplete();
        }
    }

    // ==================== 单轮发言 ====================

    /**
     * 构造发给 AI 辩手的消息。
     * 包含：辩题、当前轮次、发言类型（立论/反驳/总结）、对方上一轮发言。
     */
    private String buildUserMessage(String topic, int round, int totalRounds,
                                    String side, String opponentLastSpeech) {
        StringBuilder sb = new StringBuilder();
        sb.append("辩题：").append(topic).append("\n");
        sb.append("第 ").append(round).append(" / ").append(totalRounds).append(" 轮，你是").append(side).append("\n");

        if (round == 1) {
            sb.append("请发表你的开篇立论。\n");
        } else if (round == totalRounds) {
            sb.append("请发表你的总结陈词，梳理己方核心观点。\n");
        } else {
            sb.append("请针对对方上一轮发言进行反驳，并巩固己方观点。\n");
        }

        if (opponentLastSpeech != null && !opponentLastSpeech.isEmpty()) {
            sb.append("对方上一轮发言：").append(opponentLastSpeech).append("\n");
        }

        sb.append("请简洁发言，最多150字。可以使用 web_search 搜索数据支撑观点，但每轮最多引用2条外部来源，非强制，看情况使用。");
        return sb.toString();
    }

    /**
     * 执行一次 AI 发言。
     * AI 生成的内容按句子发送（遇到句号/逗号/换行时），让前端有思考的感觉。
     * 全部发送完毕后返回完整文本。
     */
    private String executeTurn(DebateAgent agent, String memoryId, String userMessage,
                               Sinks.Many<DebateEvent> sink) {
        try {
            Flux<String> flux = agent.debate(memoryId, userMessage);

            StringBuilder sentence = new StringBuilder();
            StringBuilder fullText = new StringBuilder();
            int charCount = 0;
            boolean firstChunkSent = false;

            String delimiters = ",。！？；\n";

            for (String token : flux.toIterable()) {
                sentence.append(token);
                fullText.append(token);
                charCount++;

                boolean shouldSend = !firstChunkSent;
                if (!shouldSend) {
                    for (int i = 0; i < delimiters.length(); i++) {
                        if (token.indexOf(delimiters.charAt(i)) >= 0) {
                            shouldSend = true;
                            break;
                        }
                    }
                }
                if (!shouldSend && charCount >= 20) {
                    shouldSend = true;
                }
                firstChunkSent = true;

                if (shouldSend && sentence.length() > 0) {
                    Sinks.EmitResult result = sink.tryEmitNext(DebateEvent.token(sentence.toString()));
                    if (result == Sinks.EmitResult.FAIL_ZERO_SUBSCRIBER) {
                        log.warn("token event dropped: no subscriber yet");
                    }
                    sentence.setLength(0);
                    charCount = 0;
                }
            }

            if (sentence.length() > 0) {
                Sinks.EmitResult result = sink.tryEmitNext(DebateEvent.token(sentence.toString()));
                if (result == Sinks.EmitResult.FAIL_ZERO_SUBSCRIBER) {
                    log.warn("final token event dropped: no subscriber yet");
                }
            }

            String result = fullText.toString();
            if (result.isEmpty()) {
                log.warn("AI returned empty response for memoryId: {}", memoryId);
                return "（发言内容为空）";
            }
            return cleanToolMarkers(result);
        } catch (Exception e) {
            log.error("AI debate execution failed: {}", e.getMessage(), e);
            return "（发言异常：" + e.getMessage() + "）";
        }
    }

    /**
     * 清理AI响应中的工具调用标记（如 {web_search_pro(...)}）
     * 如果工具调用未被执行，会直接显示在文本中，需要移除
     */
    private String cleanToolMarkers(String text) {
        return text.replaceAll("\\{web_search_pro\\([^}]+\\)\\s*", "");
    }

    // ==================== AI 归纳 ====================

    /**
     * 把正反方全场发言发给 AI，让它归纳出双方核心论点。
     * 用非流式 ChatModel 调用，因为归纳不需要实时展示。
     */
    private String generateSummary(String topic, String proTranscript, String conTranscript) {
        String prompt =
                "辩题：" + topic + "\n\n" +
                        "正方发言记录：\n" + proTranscript + "\n" +
                        "反方发言记录：\n" + conTranscript + "\n" +
                        "请归纳双方核心论点，每方3-5条，每条不超过50字。用JSON格式返回：\n" +
                        "{\"pro\": \"论点1；论点2；论点3\", \"con\": \"论点1；论点2；论点3\"}\n" +
                        "只返回JSON，不要其他内容。";

        ChatMessage sysMsg = SystemMessage.from("你是一个辩论总结助手，只返回JSON。");
        ChatMessage userMsg = UserMessage.from(prompt);
        ChatResponse response = chatModel.chat(sysMsg, userMsg);
        return response.aiMessage().text();
    }

    // ==================== 投票 & 入库 ====================

    /**
     * 用户投票后调用。从 pendingDebates 取出归纳结果，和投票一起 INSERT 入库。
     *
     * @return true 入库成功，false 找不到对应辩论（可能已过期或已投票）
     */
    public boolean voteAndSave(String tempId, String vote) {
        PendingDebate pending = pendingDebates.asMap().remove(tempId);
        if (pending == null) {
            return false;
        }

        DebateRecord record = new DebateRecord();
        record.setTopic(pending.topic());
        record.setTotalRounds(pending.totalRounds());
        record.setProSummary(pending.proSummary());
        record.setConSummary(pending.conSummary());
        record.setVote(vote);

        try {
            int rows = debateRecordMapper.insert(record);
            if (rows > 0) {
                return true;
            }
            pendingDebates.put(tempId, pending);
            return false;
        } catch (RuntimeException e) {
            // 数据库瞬时异常时恢复待投票数据，允许用户重试。
            pendingDebates.put(tempId, pending);
            throw e;
        }
    }

    public boolean hasPending(String tempId) {
        return pendingDebates.getIfPresent(tempId) != null;
    }

    // ==================== 历史记录 ====================

    public List<DebateRecord> listRecords() {
        return debateRecordMapper.selectAll();
    }

    public DebateRecord getRecord(Long id) {
        return debateRecordMapper.selectById(id);
    }
}
