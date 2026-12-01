-- Apply only after all legacy readers/writers are retired and retention is approved.
ALTER TABLE edu_ac_document DROP COLUMN legacy_note;
