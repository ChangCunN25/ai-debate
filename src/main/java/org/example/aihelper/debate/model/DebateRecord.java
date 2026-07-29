package org.example.aihelper.debate.model;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class DebateRecord {
    private Long id;
    private String topic;
    private Integer totalRounds;
    private String proSummary;
    private String conSummary;
    private String vote;
    private LocalDateTime createdAt;
}
