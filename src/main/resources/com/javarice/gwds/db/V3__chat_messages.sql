-- =====================================================================================
-- Grovia: Role-scoped Direct Chat & Escalation System -- schema version 3
-- Supports Supplier <-> Admin, Supplier <-> Client, Supplier <-> Rider, and Client <-> Rider.
-- =====================================================================================

CREATE TABLE IF NOT EXISTS chat_messages (
    message_id    INT UNSIGNED   NOT NULL AUTO_INCREMENT,
    sender_id     INT UNSIGNED   NOT NULL,
    recipient_id  INT UNSIGNED   NOT NULL,
    body          VARCHAR(1000)  NOT NULL,
    sent_at       DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_read       TINYINT(1)     NOT NULL DEFAULT 0,
    CONSTRAINT pk_chat_messages PRIMARY KEY (message_id),
    CONSTRAINT fk_chat_sender FOREIGN KEY (sender_id) REFERENCES users (user_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_chat_recipient FOREIGN KEY (recipient_id) REFERENCES users (user_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT ck_chat_not_self CHECK (sender_id <> recipient_id),
    INDEX ix_chat_pair_time (sender_id, recipient_id, sent_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci
  COMMENT = 'Role-scoped direct messages between platform participants';
