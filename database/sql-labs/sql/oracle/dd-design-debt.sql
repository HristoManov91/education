-- Oracle 19c manual lab; disposable schema only. Execute once on a fresh lab user.
-- DDL commits implicitly: do not run in a production transaction.
CREATE TABLE dd_selection (
    selection_id NUMBER(19,0) NOT NULL,
    direction VARCHAR2(8) NOT NULL,
    fare_id VARCHAR2(64) NOT NULL,
    cents NUMBER(19,0) NOT NULL,
    CONSTRAINT dd_selection_pk PRIMARY KEY (selection_id, direction),
    CONSTRAINT dd_direction_ck CHECK (direction IN ('OUTBOUND','INBOUND')),
    CONSTRAINT dd_price_ck CHECK (cents BETWEEN 0 AND 9223372036854775807),
    CONSTRAINT dd_fare_ck CHECK (TRIM(fare_id) IS NOT NULL)
);
CREATE TABLE dd_booking (
    id NUMBER(19,0) PRIMARY KEY,
    status VARCHAR2(12) NOT NULL,
    version NUMBER(19,0) NOT NULL,
    CONSTRAINT dd_status_ck CHECK (status IN ('PENDING','COMPLETED','CANCELLED')),
    CONSTRAINT dd_version_ck CHECK (version BETWEEN 0 AND 9223372036854775807)
);
INSERT INTO dd_selection VALUES (1,'OUTBOUND','fare-a',1000);
INSERT INTO dd_booking VALUES (1,'PENDING',0);
COMMIT;

-- Negative checks, execute individually; expected ORA-00001, ORA-01400, ORA-02290.
-- INSERT INTO dd_selection VALUES (1,'OUTBOUND','fare-b',2000);
-- INSERT INTO dd_selection VALUES (2,NULL,'fare-x',1000);
-- INSERT INTO dd_selection VALUES (2,'INBOUND','fare-x',-1);
-- INSERT INTO dd_selection VALUES (2,'INBOUND',' ',1);
-- Oracle empty string is NULL; CHECK UNKNOWN otherwise passes, so NOT NULL matters.

UPDATE dd_selection SET fare_id='fare-b', cents=1500
WHERE selection_id=1 AND direction='OUTBOUND';
ROLLBACK;
SELECT fare_id,cents FROM dd_selection WHERE selection_id=1;

-- Disable client auto-commit. Separate sessions A and B, both READ COMMITTED:
-- A: SELECT status,version FROM dd_booking WHERE id=1;
-- B: SELECT status,version FROM dd_booking WHERE id=1;
-- A: UPDATE dd_booking SET status='COMPLETED',version=version+1
--    WHERE id=1 AND status='PENDING' AND version=0; -- 1 row; do not commit yet
-- B: UPDATE dd_booking SET status='CANCELLED',version=version+1
--    WHERE id=1 AND status='PENDING' AND version=0; -- waits on row lock
-- A: COMMIT;
-- B: observe 0 affected rows; COMMIT;
-- SELECT status,version FROM dd_booking WHERE id=1; -- COMPLETED,1
-- Reverse winner in a fresh fixture. In SERIALIZABLE, handle serialization failures
-- (e.g. ORA-08177) via a fresh transaction, not forced success.
-- Cleanup: DROP TABLE dd_selection; DROP TABLE dd_booking;
