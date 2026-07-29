package org.example.aihelper.sensitive;

import java.util.List;

/**
 * 敏感词过滤结果。
 *
 * @param passed       是否通过（true=放行，false=屏蔽）
 * @param reason       不通过时的原因描述
 * @param matchedWords 匹配到的敏感词列表（用于审计日志）
 */
public record SensitiveWordFilterResult(
        boolean passed,
        String reason,
        List<String> matchedWords) {

    public static SensitiveWordFilterResult pass() {
        return new SensitiveWordFilterResult(true, null, List.of());
    }

    public static SensitiveWordFilterResult block(String reason, List<String> matchedWords) {
        return new SensitiveWordFilterResult(false, reason, matchedWords);
    }
}
