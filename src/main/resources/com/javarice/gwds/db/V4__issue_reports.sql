-- =====================================================================================
-- Grovia: Issue reports -- schema version 4
-- Clients, suppliers and riders report problems; administrators reply with feedback.
-- =====================================================================================

CREATE TABLE IF NOT EXISTS issue_reports (
    report_id       INT UNSIGNED   NOT NULL AUTO_INCREMENT,
    reporter_id     INT UNSIGNED   NOT NULL,
    category        VARCHAR(40)    NOT NULL,
    subject         VARCHAR(120)   NOT NULL,
    description     VARCHAR(2000)  NOT NULL,
    status          VARCHAR(20)    NOT NULL DEFAULT 'OPEN',
    submitted_at    DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    admin_feedback  VARCHAR(2000)  NOT NULL DEFAULT '',
    responded_by    INT UNSIGNED   NULL,
    responded_at    DATETIME       NULL,
    CONSTRAINT pk_issue_reports PRIMARY KEY (report_id),
    CONSTRAINT fk_report_reporter FOREIGN KEY (reporter_id) REFERENCES users (user_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_report_responder FOREIGN KEY (responded_by) REFERENCES users (user_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_report_status CHECK (status IN ('OPEN', 'IN_PROGRESS', 'RESOLVED')),
    INDEX ix_report_status_time (status, submitted_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci
  COMMENT = 'Problems reported by clients, suppliers and riders, with administrator feedback';
