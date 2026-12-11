CREATE TABLE resources (
    tenant varchar(40) NOT NULL,
    id integer NOT NULL,
    owner_id varchar(40) NOT NULL,
    version bigint NOT NULL CHECK (version > 0),
    backup_evidence varchar(64),
    payload varchar(80),
    destroyed boolean NOT NULL DEFAULT false,
    PRIMARY KEY (tenant,id),
    CHECK ((destroyed AND payload IS NULL) OR (NOT destroyed AND payload IS NOT NULL))
);
CREATE TABLE dependencies (
    tenant varchar(40) NOT NULL,
    resource_id integer NOT NULL,
    application_id integer NOT NULL,
    PRIMARY KEY (tenant,resource_id,application_id),
    FOREIGN KEY (tenant,resource_id) REFERENCES resources(tenant,id)
);
CREATE TABLE impact_plans (
    id uuid PRIMARY KEY,
    tenant varchar(40) NOT NULL,
    resource_id integer NOT NULL,
    proposer varchar(40) NOT NULL,
    resource_version bigint NOT NULL,
    dependency_roster varchar(80) NOT NULL,
    backup_evidence varchar(64),
    expires_at bigint NOT NULL,
    digest char(64) NOT NULL,
    state varchar(10) NOT NULL CHECK (state IN ('PREPARED','APPROVED','EXECUTED')),
    approver varchar(40),
    CHECK ((state = 'PREPARED' AND approver IS NULL)
        OR (state IN ('APPROVED','EXECUTED') AND approver IS NOT NULL AND approver <> proposer)),
    FOREIGN KEY (tenant,resource_id) REFERENCES resources(tenant,id)
);
CREATE TABLE receipts (
    plan_id uuid PRIMARY KEY REFERENCES impact_plans(id),
    tenant varchar(40) NOT NULL,
    resource_id integer NOT NULL,
    removed_count integer NOT NULL CHECK (removed_count >= 0),
    UNIQUE (tenant,resource_id),
    FOREIGN KEY (tenant,resource_id) REFERENCES resources(tenant,id)
);
INSERT INTO resources VALUES
 ('tenant-a',17,'operator',1,'backup-fixture-1','synthetic payload',false),
 ('tenant-b',17,'foreign',1,'backup-fixture-2','foreign synthetic payload',false);
INSERT INTO dependencies VALUES ('tenant-a',17,101),('tenant-a',17,102),('tenant-b',17,101);
