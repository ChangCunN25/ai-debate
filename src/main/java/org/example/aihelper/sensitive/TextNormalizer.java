package org.example.aihelper.sensitive;

import com.github.houbb.opencc4j.util.ZhConverterUtil;
import org.springframework.stereotype.Component;

/**
 * 文本归一化器 — 管线第二阶段。
 * <p>
 * 1. 繁体中文 → 简体中文（基于 OpenCC，静态工具方法）
 * 2. 英文/拼音 → 小写（配合 DFA 做大小写不敏感匹配）
 * <p>
 * 可防御的绕过手段：繁体字绕过、大小写混淆绕过。
 */
@Component
public class TextNormalizer {

    /**
     * 归一化：繁体→简体 + 小写。
     *
     * @param text 去噪后的文本
     * @return 归一化后的文本
     */
    public String normalize(String text) {
        if (text == null || text.isEmpty()) {
            return "";
        }
        // 1. 繁体 → 简体
        String simplified = ZhConverterUtil.toSimple(text);
        // 2. 转小写（处理英文词和拼音）
        return simplified.toLowerCase();
    }
}
