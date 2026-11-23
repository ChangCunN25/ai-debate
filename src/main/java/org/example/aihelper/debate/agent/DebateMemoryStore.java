package org.example.aihelper.debate.agent;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import dev.langchain4j.memory.ChatMemory;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * 辩论记忆仓库。
 *
 * <p>隔离键格式为：{@code debateId-pro} / {@code debateId-con}。
 * 每个角色只看到自己的历史消息；对方上一轮发言由编排器显式传入，避免共享整段上下文。</p>
 */
@Slf4j
@Component
public class DebateMemoryStore {

    private static final int MAX_MESSAGES_PER_ROLE = 10;

    private final Cache<String, ChatMemory> memories;

    public DebateMemoryStore(
            @Value("${debate.memory.max-size:2000}") long maxSize,
            @Value("${debate.memory.ttl-minutes:30}") long ttlMinutes) {
        long safeMaxSize = Math.max(2, maxSize);
        long safeTtlMinutes = Math.max(1, ttlMinutes);
        this.memories = Caffeine.<String, ChatMemory>newBuilder()
                .maximumSize(safeMaxSize)
                .expireAfterAccess(Duration.ofMinutes(safeTtlMinutes))
                .removalListener((memoryId, memory, cause) ->
                        log.debug("Debate memory removed: memoryId={}, cause={}", memoryId, cause))
                .build();
    }

    public ChatMemory getOrCreate(Object memoryId) {
        String key = String.valueOf(memoryId);
        return memories.get(key,
                ignored -> MessageWindowChatMemory.withMaxMessages(MAX_MESSAGES_PER_ROLE));
    }

    /** 辩论结束后立即释放正、反方两份上下文。 */
    public void clearDebate(String debateId) {
        memories.invalidate(debateId + "-pro");
        memories.invalidate(debateId + "-con");
        memories.cleanUp();
    }

    long estimatedSize() {
        return memories.estimatedSize();
    }
}
