package org.example.aihelper.debate.agent;

import dev.langchain4j.mcp.McpToolProvider;
import dev.langchain4j.memory.ChatMemory;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.rag.content.retriever.ContentRetriever;
import dev.langchain4j.service.AiServices;
import jakarta.annotation.Resource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ConcurrentHashMap;

@Configuration
public class DebateAgentFactory {

    @Resource
    private StreamingChatModel qwenStreamingChatModel;

    @Resource
    private McpToolProvider mcpToolProvider;

    @Resource
    private ContentRetriever contentRetriever;

    /** memoryId → ChatMemory，同一场辩论的正/反方各自持有独立记忆 */
    private final ConcurrentHashMap<String, ChatMemory> memories = new ConcurrentHashMap<>();

    private String loadPrompt(String path) {
        try {
            var is = getClass().getClassLoader().getResourceAsStream(path);
            if (is == null) return "";
            return new String(is.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return "";
        }
    }

    @Bean
    public DebateAgent proDebateAgent() {
        String proPrompt = loadPrompt("debate-prompt/pro-debater.txt");
        return AiServices.builder(DebateAgent.class)
                .streamingChatModel(qwenStreamingChatModel)
                .systemMessageProvider(memoryId -> proPrompt)
                .chatMemoryProvider(memoryId -> memories.computeIfAbsent(
                        (String) memoryId, id -> MessageWindowChatMemory.withMaxMessages(10)))
                .toolProvider(mcpToolProvider)
                .contentRetriever(contentRetriever)
                .build();
    }

    @Bean
    public DebateAgent conDebateAgent() {
        String conPrompt = loadPrompt("debate-prompt/con-debater.txt");
        return AiServices.builder(DebateAgent.class)
                .streamingChatModel(qwenStreamingChatModel)
                .systemMessageProvider(memoryId -> conPrompt)
                .chatMemoryProvider(memoryId -> memories.computeIfAbsent(
                        (String) memoryId, id -> MessageWindowChatMemory.withMaxMessages(10)))
                .toolProvider(mcpToolProvider)
                .contentRetriever(contentRetriever)
                .build();
    }
}
