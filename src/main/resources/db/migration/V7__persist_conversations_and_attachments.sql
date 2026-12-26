-- Merge legacy duplicate conversation containers without discarding their messages.
WITH canonical AS (
    SELECT ticket_id, min(id) AS chat_id FROM chat WHERE ticket_id IS NOT NULL GROUP BY ticket_id
)
UPDATE history h SET chat_id = canonical.chat_id
FROM chat c JOIN canonical ON c.ticket_id = canonical.ticket_id
WHERE h.chat_id = c.id AND c.id <> canonical.chat_id;

DELETE FROM chat duplicates USING chat kept
WHERE duplicates.ticket_id = kept.ticket_id AND duplicates.id > kept.id;

UPDATE chat SET is_active = true WHERE is_active IS NULL;
ALTER TABLE chat ALTER COLUMN is_active SET NOT NULL;
CREATE UNIQUE INDEX ux_chat_ticket ON chat (ticket_id);
ALTER TABLE history ADD COLUMN client_message_id UUID;
CREATE INDEX ix_message_chat_cursor ON history (chat_id, id);
CREATE UNIQUE INDEX ux_message_customer_retry ON history (chat_id, customer_id, client_message_id)
    WHERE customer_id IS NOT NULL AND client_message_id IS NOT NULL;
CREATE UNIQUE INDEX ux_message_staff_retry ON history (chat_id, agent_id, client_message_id)
    WHERE agent_id IS NOT NULL AND client_message_id IS NOT NULL;

CREATE TABLE ticket_attachment (
    id UUID PRIMARY KEY,
    ticket_id BIGINT NOT NULL REFERENCES ticket (id),
    message_id BIGINT REFERENCES history (id),
    file_name VARCHAR(150) NOT NULL,
    content_type VARCHAR(50) NOT NULL,
    size_bytes BIGINT NOT NULL CHECK (size_bytes > 0),
    uploader_type VARCHAR(16) NOT NULL CHECK (uploader_type IN ('CUSTOMER', 'EMPLOYEE')),
    uploader_id BIGINT NOT NULL,
    content BYTEA NOT NULL CHECK (octet_length(content) = size_bytes),
    created_at TIMESTAMP WITHOUT TIME ZONE,
    updated_at TIMESTAMP WITHOUT TIME ZONE
);
CREATE INDEX ix_attachment_ticket_message ON ticket_attachment (ticket_id, message_id);
CREATE INDEX ix_attachment_uploader ON ticket_attachment (uploader_type, uploader_id);
