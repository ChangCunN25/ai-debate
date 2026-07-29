package org.example.aihelper.guardrail;

import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.guardrail.InputGuardrail;
import dev.langchain4j.guardrail.InputGuardrailResult;
import org.example.aihelper.sensitive.SensitiveWordFilter;
import org.example.aihelper.sensitive.SensitiveWordFilterResult;

/**
 * 输入安全护栏 —— 四阶段敏感词过滤。
 * <p>
 * 管线：去噪清洗 → 归一化（繁→简 + 小写）→ DFA 匹配 → 命中屏蔽。
 * <p>
 * 通过 {@code @InputGuardrails({SafeInputGuardRail.class})} 注解在
 * {@code DebateAgent} 上，LangChain4j 在每次 AI 调用前自动触发此护栏。
 */
public class SafeInputGuardRail implements InputGuardrail {

    @Override
    public InputGuardrailResult validate(UserMessage userMessage) {
        SensitiveWordFilter filter = SensitiveWordFilter.getInstance();
        if (filter == null) {
            // 过滤器尚未初始化，放行（Spring @PostConstruct 会在收到请求前完成初始化）
            return success();
        }

        String text = userMessage.singleText();
        SensitiveWordFilterResult result = filter.filter(text);

        if (!result.passed()) {
            return fatal(result.reason());
        }
        return success();
    }
}
