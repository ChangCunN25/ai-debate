package org.example.aihelper.sensitive;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * DFA 敏感词匹配器 — 管线第三阶段。
 * <p>
 * 基于 Trie（前缀树）实现 DFA 多模式匹配。
 * 时间复杂度 O(n·L)，n = 文本长度，L = 最长敏感词长度。
 * 线程安全：Trie 只构建一次，后续只读。
 */
@Component
public class DFASensitiveWordMatcher {

    /** Trie 节点 */
    private static class TrieNode {
        final Map<Character, TrieNode> children = new HashMap<>();
        boolean isEnd;      // 是否是一个完整敏感词的结尾
        String word;        // 完整敏感词（仅在 isEnd 时有效）
    }

    private volatile TrieNode root;

    /**
     * 构建 DFA Trie。必须在 match 调用前执行，通常由 {@code @PostConstruct} 调用。
     */
    public void buildTrie(List<String> words) {
        TrieNode newRoot = new TrieNode();
        for (String word : words) {
            if (word == null || word.isEmpty()) {
                continue;
            }
            TrieNode node = newRoot;
            for (int i = 0; i < word.length(); i++) {
                node = node.children.computeIfAbsent(word.charAt(i), k -> new TrieNode());
            }
            node.isEnd = true;
            node.word = word;
        }
        this.root = newRoot;
    }

    /**
     * 查找第一个匹配的敏感词，未找到返回 null。
     * <p>
     * 算法：对文本的每个起始位置 i，沿 Trie 向下走，遇到 isEnd 即返回。
     */
    public String findFirst(String text) {
        TrieNode r = root;
        if (r == null || text == null || text.isEmpty()) {
            return null;
        }
        int n = text.length();
        for (int i = 0; i < n; i++) {
            TrieNode node = r;
            for (int j = i; j < n; j++) {
                node = node.children.get(text.charAt(j));
                if (node == null) {
                    break;
                }
                if (node.isEnd) {
                    return node.word;
                }
            }
        }
        return null;
    }

    /**
     * 查找所有匹配的敏感词（用于审计日志）。
     */
    public List<String> findAll(String text) {
        List<String> matches = new ArrayList<>();
        TrieNode r = root;
        if (r == null || text == null || text.isEmpty()) {
            return matches;
        }
        int n = text.length();
        for (int i = 0; i < n; i++) {
            TrieNode node = r;
            for (int j = i; j < n; j++) {
                node = node.children.get(text.charAt(j));
                if (node == null) {
                    break;
                }
                if (node.isEnd) {
                    matches.add(node.word);
                    break; // 找到以 i 开头的最短匹配即跳到下一个起始位置
                }
            }
        }
        return matches;
    }
}
