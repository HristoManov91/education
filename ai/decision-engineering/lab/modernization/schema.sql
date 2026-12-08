CREATE SEQUENCE mig_claim_seq START WITH 1 INCREMENT BY 1;
CREATE TABLE mig_claim (
  id bigint PRIMARY KEY,
  amount_cents bigint NOT NULL CHECK (amount_cents >= 0),
  partner boolean NOT NULL,
  decision varchar(16) NOT NULL CHECK (decision IN ('AUTO','REVIEW'))
);
