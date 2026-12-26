-- Legacy credentials have no digest or reliable account scope. Require reissue.
DELETE FROM refresh_token;
DELETE FROM invitation;

ALTER TABLE refresh_token ADD COLUMN account_type VARCHAR(16) NOT NULL;
ALTER TABLE refresh_token ALTER COLUMN refresh_token SET NOT NULL;
ALTER TABLE refresh_token ADD CONSTRAINT uk_refresh_token_digest UNIQUE (refresh_token);
ALTER TABLE invitation ALTER COLUMN code SET NOT NULL;
ALTER TABLE invitation ADD CONSTRAINT uk_invitation_code_digest UNIQUE (code);
