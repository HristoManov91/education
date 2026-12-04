CREATE TABLE aa_workflow(
tenant varchar(80) NOT NULL, id varchar(80) NOT NULL, owner_id varchar(80) NOT NULL,
revision bigint NOT NULL CHECK(revision>0), cents bigint NOT NULL CHECK(cents>=0),
status varchar(12) NOT NULL CHECK(status IN ('WAITING','ACCEPTED','REJECTED')),
PRIMARY KEY(tenant,id));

CREATE TABLE aa_inbox(
tenant varchar(80) NOT NULL, workflow_id varchar(80) NOT NULL,
event_id varchar(80) NOT NULL, revision bigint NOT NULL, cents bigint NOT NULL,
accepted boolean NOT NULL, PRIMARY KEY(tenant,workflow_id,event_id),
FOREIGN KEY(tenant,workflow_id) REFERENCES aa_workflow(tenant,id));

CREATE TABLE aa_effect(
tenant varchar(80) NOT NULL, workflow_id varchar(80) NOT NULL, cents bigint NOT NULL CHECK(cents>=0),
PRIMARY KEY(tenant,workflow_id),
FOREIGN KEY(tenant,workflow_id) REFERENCES aa_workflow(tenant,id));

CREATE TABLE aa_outbox(
tenant varchar(80) NOT NULL, workflow_id varchar(80) NOT NULL, event_id varchar(80) NOT NULL,
status varchar(12) NOT NULL, PRIMARY KEY(tenant,workflow_id,event_id),
FOREIGN KEY(tenant,workflow_id,event_id) REFERENCES aa_inbox(tenant,workflow_id,event_id));
