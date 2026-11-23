package org.example.aihelper.debate.agent;

import dev.langchain4j.mcp.McpToolProvider;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.rag.content.retriever.ContentRetriever;
import dev.langchain4j.service.AiServices;
import jakarta.annotation.Resource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

@Configuration
public class DebateAgentFactory {

    @Resource
    private StreamingChatModel qwenStreamingChatModel;

    @Resource
    private McpToolProvider mcpToolProvider;

    @Resource
    private ContentRetriever contentRetriever;

    @Resource
    private DebateMemoryStore debateMemoryStore;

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
                .chatMemoryProvider(debateMemoryStore::getOrCreate)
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
                .chatMemoryProvider(debateMemoryStore::getOrCreate)
                .toolProvider(mcpToolProvider)
                .contentRetriever(contentRetriever)
                .build();
    }
}
