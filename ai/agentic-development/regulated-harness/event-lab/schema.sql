CREATE TABLE rhe_account (
    tenant varchar(40) NOT NULL,
    account_id varchar(40) NOT NULL,
    invested_cents bigint NOT NULL CHECK (invested_cents >= 0),
    PRIMARY KEY (tenant, account_id)
);
CREATE TABLE rhe_inbox (
    tenant varchar(40) NOT NULL,
    event_id varchar(40) NOT NULL,
    payload_hash char(64) NOT NULL,
    PRIMARY KEY (tenant,event_id)
);
