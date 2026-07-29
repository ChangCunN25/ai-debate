CREATE TABLE IF NOT EXISTS debate_record (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    topic         VARCHAR(500) NOT NULL COMMENT '辩题',
    total_rounds  INT          NOT NULL COMMENT '总轮数',
    pro_summary   VARCHAR(500) COMMENT '正方论点',
    con_summary   VARCHAR(500) COMMENT '反方论点',
    vote          VARCHAR(10)  COMMENT 'PRO / CON',
    created_at    TIMESTAMP    DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='辩论记录表';
