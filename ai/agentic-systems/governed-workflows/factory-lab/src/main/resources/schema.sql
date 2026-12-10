
CREATE TABLE sf_project (
    project_id varchar(64) PRIMARY KEY,
    base_sha varchar(40) NOT NULL,
    config_digest varchar(64) NOT NULL,
    paused boolean NOT NULL DEFAULT false,
    halted boolean NOT NULL DEFAULT false
);

CREATE TABLE sf_item (
    project_id varchar(64) NOT NULL REFERENCES sf_project(project_id),
    item_id varchar(64) NOT NULL,
    position integer NOT NULL CHECK (position >= 0),
    spec_digest varchar(64) NOT NULL,
    config_digest varchar(64) NOT NULL,
    reviewed_spec_base varchar(40) NOT NULL,
    creator varchar(64) NOT NULL,
    reviewer varchar(64) NOT NULL CHECK (reviewer <> creator),
    risk varchar(8) NOT NULL CHECK (risk IN ('LOW','MEDIUM')),
    state varchar(20) NOT NULL DEFAULT 'QUEUED'
        CHECK (state IN ('QUEUED','STARTING','RUNNING','AWAITING_REVIEW','RECONCILE','DONE')),
    epoch bigint NOT NULL DEFAULT 0 CHECK (epoch >= 0),
    lease_until timestamptz,
    attempt_base varchar(40),
    run_id varchar(64),
    candidate_head varchar(40),
    integration_receipt varchar(64),
    PRIMARY KEY (project_id,item_id),
    UNIQUE (project_id,position),
    CHECK (
        (state='QUEUED' AND lease_until IS NULL AND attempt_base IS NULL AND run_id IS NULL
            AND candidate_head IS NULL AND integration_receipt IS NULL)
        OR (state IN ('STARTING','RECONCILE') AND epoch > 0 AND lease_until IS NOT NULL AND attempt_base IS NOT NULL
            AND run_id IS NULL AND candidate_head IS NULL AND integration_receipt IS NULL)
        OR (state='RUNNING' AND epoch > 0 AND lease_until IS NOT NULL AND attempt_base IS NOT NULL
            AND run_id IS NOT NULL AND candidate_head IS NULL AND integration_receipt IS NULL)
        OR (state='AWAITING_REVIEW' AND epoch > 0 AND lease_until IS NOT NULL AND attempt_base IS NOT NULL
            AND run_id IS NOT NULL AND candidate_head IS NOT NULL AND integration_receipt IS NULL)
        OR (state='DONE' AND epoch > 0 AND lease_until IS NOT NULL AND attempt_base IS NOT NULL
            AND run_id IS NOT NULL AND candidate_head IS NOT NULL AND integration_receipt IS NOT NULL)
    )
);

CREATE UNIQUE INDEX sf_one_held ON sf_item(project_id)
    WHERE state IN ('STARTING','RUNNING','AWAITING_REVIEW','RECONCILE');

CREATE TABLE sf_dependency (
    project_id varchar(64) NOT NULL,
    item_id varchar(64) NOT NULL,
    requires_id varchar(64) NOT NULL,
    PRIMARY KEY (project_id,item_id,requires_id),
    FOREIGN KEY (project_id,item_id) REFERENCES sf_item(project_id,item_id),
    FOREIGN KEY (project_id,requires_id) REFERENCES sf_item(project_id,item_id),
    CHECK (item_id <> requires_id)
);

CREATE TABLE sf_event (
    sequence_id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    project_id varchar(64) NOT NULL,
    item_id varchar(64) NOT NULL,
    epoch bigint NOT NULL CHECK (epoch >= 0),
    kind varchar(40) NOT NULL,
    observation_id varchar(64),
    FOREIGN KEY(project_id,item_id) REFERENCES sf_item(project_id,item_id)
);
