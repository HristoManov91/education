-- Old applications omit status on INSERT. The default supports their writes.
ALTER TABLE edu_ac_document ADD COLUMN status VARCHAR(16) NOT NULL DEFAULT 'OPEN';
ALTER TABLE edu_ac_document ADD CONSTRAINT edu_ac_status_ck
    CHECK (status IN ('OPEN', 'PUBLISHED'));
