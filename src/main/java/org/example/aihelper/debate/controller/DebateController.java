package org.example.aihelper.debate.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.Resource;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.example.aihelper.debate.model.DebateRecord;
import org.example.aihelper.debate.orchestrator.DebateEvent;
import org.example.aihelper.debate.orchestrator.DebateOrchestrator;
import org.example.aihelper.sensitive.SensitiveWordFilter;
import org.example.aihelper.sensitive.SensitiveWordFilterResult;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/debate")
public class DebateController {

    @Resource
    private DebateOrchestrator orchestrator;

    @Resource
    private SensitiveWordFilter sensitiveWordFilter;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @SneakyThrows
    private String toJson(DebateEvent event) {
        return objectMapper.writeValueAsString(event);
    }

    @PostMapping(value = "/start", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<String>> start(@RequestBody Map<String, Object> body) {
        String topic = (String) body.get("topic");
        if (topic == null || topic.isBlank()) {
            return Flux.just(ServerSentEvent.<String>builder()
                    .event("error")
                    .data("{\"message\":\"辩题不能为空\"}")
                    .build());
        }

        // 敏感词前置过滤（防御纵深 Layer 1）
        SensitiveWordFilterResult filterResult = sensitiveWordFilter.filter(topic);
        if (!filterResult.passed()) {
            return Flux.just(ServerSentEvent.<String>builder()
                    .event("error")
                    .data("{\"message\":\"" + filterResult.reason() + "\"}")
                    .build());
        }

        int rounds = 3;
        Object roundsObj = body.get("rounds");
        if (roundsObj instanceof Number num) {
            rounds = num.intValue();
        }
        if (rounds < 1 || rounds > 3) {
            rounds = 3;
        }

        // 使用完整 UUID，避免短 ID 在长期运行或并发场景下发生碰撞并串用记忆。
        String tempId = UUID.randomUUID().toString();

        Sinks.Many<DebateEvent> sink = orchestrator.createSink(tempId);
        orchestrator.startDebate(tempId, topic, rounds);

        return sink.asFlux()
                .map(event -> ServerSentEvent.<String>builder()
                        .event(event.type())
                        .data(toJson(event))
                        .build())
                .doFinally(signalType -> orchestrator.removeSink(tempId));
    }

    @PostMapping("/{tempId}/vote")
    public Map<String, Object> vote(@PathVariable String tempId, @RequestBody Map<String, String> body) {
        String vote = body.get("vote");
        if (!"PRO".equals(vote) && !"CON".equals(vote)) {
            return Map.of("success", false, "message", "vote must be PRO or CON");
        }
        boolean ok = orchestrator.voteAndSave(tempId, vote);
        if (ok) {
            return Map.of("success", true, "message", "saved");
        }
        return Map.of("success", false, "message", "debate not found or already voted");
    }

    @GetMapping("/list")
    public List<DebateRecord> list() {
        return orchestrator.listRecords();
    }
}
