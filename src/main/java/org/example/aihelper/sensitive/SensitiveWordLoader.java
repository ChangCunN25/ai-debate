package org.example.aihelper.sensitive;

import com.github.houbb.pinyin.constant.enums.PinyinStyleEnum;
import com.github.houbb.pinyin.util.PinyinHelper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * 敏感词词典加载器。
 * <p>
 * 从 classpath 下加载词典文件（每行一个词，#开头为注释），
 * 自动为包含中文的敏感词生成拼音变体，防止用拼音绕过。
 */
@Slf4j
@Component
public class SensitiveWordLoader {

    private final SensitiveWordProperties properties;
    private final ResourceLoader resourceLoader;

    public SensitiveWordLoader(SensitiveWordProperties properties, ResourceLoader resourceLoader) {
        this.properties = properties;
        this.resourceLoader = resourceLoader;
    }

    /**
     * 加载词典，返回原始词 + 拼音变体的合并列表。
     */
    public List<String> load() {
        List<String> raw = loadRaw();
        List<String> expanded = new ArrayList<>(raw);
        for (String word : raw) {
            if (containsChinese(word)) {
                // 生成无音调拼音（如 "杀人" → "sha ren" → "sharen"）
                String pinyin = PinyinHelper.toPinyin(word, PinyinStyleEnum.NORMAL);
                if (pinyin != null && !pinyin.isEmpty()) {
                    // 去掉空格： "sha ren" → "sharen"
                    String compact = pinyin.replaceAll("[^a-z]", "");
                    if (!compact.isEmpty() && !raw.contains(compact)) {
                        expanded.add(compact);
                    }
                }
            }
        }
        log.info("敏感词词典加载完成: 原始 {} 个 + 拼音变体 = 共 {} 个", raw.size(), expanded.size());
        return expanded;
    }

    private List<String> loadRaw() {
        List<String> words = new ArrayList<>();
        String location = properties.getDictLocation();
        try {
            Resource resource = resourceLoader.getResource(location);
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    line = line.strip();
                    // 跳过空行和注释行
                    if (line.isEmpty() || line.startsWith("#")) {
                        continue;
                    }
                    words.add(line);
                }
            }
        } catch (IOException e) {
            log.error("加载敏感词词典失败: {}", location, e);
        }
        return words;
    }

    /** 判断字符串是否包含中文字符 */
    private static boolean containsChinese(String s) {
        return s.codePoints().anyMatch(cp ->
                (cp >= 0x4E00 && cp <= 0x9FFF)
                        || (cp >= 0x3400 && cp <= 0x4DBF)
                        || (cp >= 0xF900 && cp <= 0xFAFF));
    }
}
