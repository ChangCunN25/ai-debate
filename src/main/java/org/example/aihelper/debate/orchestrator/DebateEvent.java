package org.example.aihelper.debate.orchestrator;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record DebateEvent(
        String type,
        String tempId,
        String topic,
        Integer totalRounds,
        Integer roundNumber,
        String side,
        String content,
        String proSummary,
        String conSummary,
        String message,
        Long id,
        String vote
) {
    public static DebateEvent debateStarted(String tempId, String topic, int totalRounds) {
        return new DebateEvent("debate-started", tempId, topic, totalRounds, null, null, null, null, null, null, null, null);
    }

    public static DebateEvent roundStarted(int round, String side) {
        return new DebateEvent("round-started", null, null, null, round, side, null, null, null, null, null, null);
    }

    public static DebateEvent token(String text) {
        return new DebateEvent("token", null, null, null, null, null, text, null, null, null, null, null);
    }

    public static DebateEvent speechCompleted(int round, String side, String content) {
        return new DebateEvent("speech-completed", null, null, null, round, side, content, null, null, null, null, null);
    }

    public static DebateEvent roundCompleted(int round) {
        return new DebateEvent("round-completed", null, null, null, round, null, null, null, null, null, null, null);
    }

    public static DebateEvent summarizing() {
        return new DebateEvent("summarizing", null, null, null, null, null, null, null, null, null, null, null);
    }

    public static DebateEvent debateCompleted(String tempId, String proSummary, String conSummary) {
        return new DebateEvent("debate-completed", tempId, null, null, null, null, null, proSummary, conSummary, null, null, null);
    }

    public static DebateEvent saved(Long id, String vote) {
        return new DebateEvent("saved", null, null, null, null, null, null, null, null, null, id, vote);
    }

    public static DebateEvent error(String message) {
        return new DebateEvent("error", null, null, null, null, null, null, null, null, message, null, null);
    }
}
