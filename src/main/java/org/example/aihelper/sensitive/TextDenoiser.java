package org.example.aihelper.sensitive;

import org.springframework.stereotype.Component;

/**
 * 文本去噪器 — 管线第一阶段。
 * <p>
 * 只保留 CJK 字符和 ASCII 字母，剥离 emoji、标点、数字、空白等噪声。
 * 白名单策略：定义什么是"可保留"，其余全部丢弃。
 * <p>
 * 可防御的绕过手段：空格注入、标点注入、emoji 注入、数字混淆等。
 */
@Component
public class TextDenoiser {

    /**
     * 对输入文本去噪，保留 CJK 字符和 ASCII 字母。
     */
    public String denoise(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder(raw.length());
        raw.codePoints().forEachOrdered(cp -> {
            if (isKeepable(cp)) {
                sb.appendCodePoint(cp);
            }
        });
        return sb.toString();
    }

    /**
     * 判断 Unicode 码点是否可保留。
     * 保留规则：ASCII 字母 (A-Z, a-z) + CJK 统一表意文字。
     */
    private static boolean isKeepable(int cp) {
        // ASCII 字母
        if ((cp >= 'a' && cp <= 'z') || (cp >= 'A' && cp <= 'Z')) {
            return true;
        }
        // CJK 统一表意文字 (U+4E00–U+9FFF)
        if (cp >= 0x4E00 && cp <= 0x9FFF) {
            return true;
        }
        // CJK 扩展 A (U+3400–U+4DBF)
        if (cp >= 0x3400 && cp <= 0x4DBF) {
            return true;
        }
        // CJK 兼容表意文字 (U+F900–U+FAFF)
        return cp >= 0xF900 && cp <= 0xFAFF;
    }
}
