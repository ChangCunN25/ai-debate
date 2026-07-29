package org.example.aihelper.sensitive;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 敏感词过滤编排器 — 管线总入口。
 * <p>
 * 四阶段管道：去噪清洗 → 归一化 → DFA匹配 → 命中屏蔽。
 * <p>
 * Spring {@code @Service}，Controller 正常通过 {@code @Resource} 注入；
 * Guardrail（LangChain4j 反射实例化）通过 {@link #getInstance()} 获取。
 *
 * <pre>
 *   // Controller 用法
 *   &#64;Resource private SensitiveWordFilter filter;
 *   SensitiveWordFilterResult r = filter.filter(topic);
 *
 *   // Guardrail 用法
 *   SensitiveWordFilterResult r = SensitiveWordFilter.getInstance().filter(text);
 * </pre>
 */
@Slf4j
@Service
public class SensitiveWordFilter {

    /** 单例引用，供 LangChain4j Guardrail 访问 */
    private static volatile SensitiveWordFilter INSTANCE;

    private final SensitiveWordProperties properties;
    private final TextDenoiser denoiser;
    private final TextNormalizer normalizer;
    private final DFASensitiveWordMatcher matcher;
    private final SensitiveWordLoader loader;

    public SensitiveWordFilter(SensitiveWordProperties properties,
                               TextDenoiser denoiser,
                               TextNormalizer normalizer,
                               DFASensitiveWordMatcher matcher,
                               SensitiveWordLoader loader) {
        this.properties = properties;
        this.denoiser = denoiser;
        this.normalizer = normalizer;
        this.matcher = matcher;
        this.loader = loader;
    }

    @PostConstruct
    void init() {
        if (properties.isEnabled()) {
            List<String> words = loader.load();
            matcher.buildTrie(words);
            log.info("SensitiveWordFilter 已启动，词典总数: {}", words.size());
        } else {
            log.warn("SensitiveWordFilter 已被配置禁用");
        }
        INSTANCE = this;
    }

    /**
     * 获取单例。供 LangChain4j 反射创建的 Guardrail 使用。
     */
    public static SensitiveWordFilter getInstance() {
        return INSTANCE;
    }

    /**
     * 四阶段敏感词过滤。
     *
     * @param rawText 用户原始输入
     * @return 过滤结果：通过或屏蔽
     */
    public SensitiveWordFilterResult filter(String rawText) {
        if (!properties.isEnabled()) {
            return SensitiveWordFilterResult.pass();
        }

        // Stage 1: 去噪清洗 — 剥离 emoji / 标点 / 空白 / 特殊字符
        String cleaned = denoiser.denoise(rawText);
        if (cleaned.isEmpty()) {
            return SensitiveWordFilterResult.pass();
        }

        // Stage 2: 归一化 — 繁体→简体 + 小写
        String normalized = normalizer.normalize(cleaned);

        // Stage 3: DFA 匹配
        String matched = matcher.findFirst(normalized);

        // Stage 4: 命中判断
        if (matched != null) {
            List<String> allMatches = matcher.findAll(normalized);
            log.warn("敏感词命中: input={}, cleaned={}, matched={}", rawText, normalized, allMatches);
            return SensitiveWordFilterResult.block(properties.getBlockMessage(), allMatches);
        }

        return SensitiveWordFilterResult.pass();
    }
}
