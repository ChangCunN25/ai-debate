package org.example.aihelper.debate.agent;

import dev.langchain4j.memory.ChatMemory;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;

class DebateMemoryStoreTest {

    @Test
    void shouldIsolateMemoryByDebateAndSideAndReleaseItAfterCompletion() {
        DebateMemoryStore store = new DebateMemoryStore(20, 30);

        ChatMemory debateOnePro = store.getOrCreate("debate-1-pro");
        ChatMemory debateOneProAgain = store.getOrCreate("debate-1-pro");
        ChatMemory debateOneCon = store.getOrCreate("debate-1-con");
        ChatMemory debateTwoPro = store.getOrCreate("debate-2-pro");

        assertSame(debateOnePro, debateOneProAgain);
        assertNotSame(debateOnePro, debateOneCon);
        assertNotSame(debateOnePro, debateTwoPro);
        assertEquals(3, store.estimatedSize());

        store.clearDebate("debate-1");

        assertEquals(1, store.estimatedSize());
        assertNotSame(debateOnePro, store.getOrCreate("debate-1-pro"));
    }
}
