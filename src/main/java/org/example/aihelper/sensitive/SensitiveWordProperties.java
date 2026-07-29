package org.example.aihelper.sensitive;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 敏感词过滤配置属性，对应 application.yml 中的 sensitive-word 前缀。
 */
@Data
@Component
@ConfigurationProperties(prefix = "sensitive-word")
public class SensitiveWordProperties {

    /** 是否启用敏感词过滤，默认 true */
    private boolean enabled = true;

    /** 敏感词词典文件路径（classpath 下），每行一个词，#开头为注释 */
    private String dictLocation = "classpath:sensitive-words/sensitive-words.txt";

    /** 命中敏感词后返回给用户的提示信息 */
    private String blockMessage = "输入包含不当内容，请修改后重试";
}
