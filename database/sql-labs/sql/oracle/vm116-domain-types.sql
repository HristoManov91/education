-- Oracle 19c, SQL*Plus/SQLcl, manual-only. Run in disposable empty schema.
SET SERVEROUTPUT ON
SET AUTOCOMMIT OFF
WHENEVER SQLERROR EXIT SQL.SQLCODE ROLLBACK
CREATE TABLE vm116_type_domain (
  id RAW(16) PRIMARY KEY,
  state_code VARCHAR2(1 CHAR) NOT NULL CHECK(state_code IN ('N','C')),
  renewal_day DATE CHECK(renewal_day >= DATE '2000-01-01' AND renewal_day < DATE '2001-01-01' AND renewal_day=TRUNC(renewal_day)),
  event_at TIMESTAMP(6) WITH TIME ZONE NOT NULL,
  source_offset NUMBER(6,0) NOT NULL,
  zone_name VARCHAR2(80 CHAR) NOT NULL
);
INSERT INTO vm116_type_domain VALUES (
 HEXTORAW('00112233445546778899AABBCCDDEEFF'),'N',DATE '2000-02-29',
 TO_TIMESTAMP_TZ('2026-10-25 03:30:00 +03:00','YYYY-MM-DD HH24:MI:SS TZH:TZM'),
 10800,'Europe/Sofia');
INSERT INTO vm116_type_domain VALUES (
 HEXTORAW('00112233445546778899AABBCCDDEEFE'),'C',NULL,
 TO_TIMESTAMP_TZ('2026-10-25 03:30:00 +02:00','YYYY-MM-DD HH24:MI:SS TZH:TZM'),
 7200,'Europe/Sofia');
COMMIT;
DECLARE first_utc TIMESTAMP; second_utc TIMESTAMP; bytes NUMBER; renewal DATE;
BEGIN
 SELECT SYS_EXTRACT_UTC(event_at),VSIZE(id),renewal_day INTO first_utc,bytes,renewal
 FROM vm116_type_domain WHERE state_code='N';
 SELECT SYS_EXTRACT_UTC(event_at) INTO second_utc FROM vm116_type_domain WHERE state_code='C';
 IF first_utc<>TIMESTAMP '2026-10-25 00:30:00' OR second_utc<>TIMESTAMP '2026-10-25 01:30:00'
    OR bytes<>16 OR renewal<>DATE '2000-02-29' THEN
   RAISE_APPLICATION_ERROR(-20501,'Unexpected temporal/RAW mapping');
 END IF;
 BEGIN
   UPDATE vm116_type_domain SET state_code='X' WHERE state_code='N';
   RAISE_APPLICATION_ERROR(-20502,'Expected CHECK violation');
 EXCEPTION WHEN OTHERS THEN IF SQLCODE<>-2290 THEN RAISE; END IF;
 END;
END;
/
ROLLBACK;
-- Observe original numeric offset, UTC extraction and Oracle variable NUMBER size.
SELECT RAWTOHEX(id), TO_CHAR(event_at,'YYYY-MM-DD HH24:MI:SS TZH:TZM'),
 SYS_EXTRACT_UTC(event_at),source_offset,zone_name FROM vm116_type_domain ORDER BY event_at;
SELECT VSIZE(CAST(1 AS NUMBER(5,0))),VSIZE(CAST(1 AS NUMBER(19,0))),
 VSIZE(CAST(1234567890123456789 AS NUMBER(19,0))) FROM dual;
-- DATE includes time; native SQL proof, not JDBC LocalDate mapping.
SELECT TO_CHAR(TO_DATE('2026-10-25 13:30:00','YYYY-MM-DD HH24:MI:SS'),'YYYY-MM-DD HH24:MI:SS') FROM dual;
PROMPT Review observed results on Oracle; fixtures left for inspection. No Oracle execution claimed.
