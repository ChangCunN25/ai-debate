package org.example.aihelper.debate.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;

/** 为模型调用提供独立且有界的线程池，避免占用公共 ForkJoinPool。 */
@Configuration
public class DebateAsyncConfig {

    @Bean("debateTaskExecutor")
    public Executor debateTaskExecutor(
            @Value("${debate.async.core-size:2}") int coreSize,
            @Value("${debate.async.max-size:8}") int maxSize,
            @Value("${debate.async.queue-capacity:50}") int queueCapacity) {
        int safeCoreSize = Math.max(1, coreSize);
        int safeMaxSize = Math.max(safeCoreSize, maxSize);

        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(safeCoreSize);
        executor.setMaxPoolSize(safeMaxSize);
        executor.setQueueCapacity(Math.max(1, queueCapacity));
        executor.setThreadNamePrefix("debate-ai-");
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
        executor.initialize();
        return executor;
    }
}
