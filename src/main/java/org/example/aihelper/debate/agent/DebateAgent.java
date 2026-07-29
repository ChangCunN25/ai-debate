package org.example.aihelper.debate.agent;

import dev.langchain4j.service.MemoryId;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.guardrail.InputGuardrails;
import org.example.aihelper.guardrail.SafeInputGuardRail;
import reactor.core.publisher.Flux;

@InputGuardrails({SafeInputGuardRail.class})
public interface DebateAgent {
    Flux<String> debate(@MemoryId String memoryId, @UserMessage String userMessage);
}
