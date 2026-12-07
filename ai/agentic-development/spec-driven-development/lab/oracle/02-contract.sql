WHENEVER SQLERROR EXIT SQL.SQLCODE
SET SERVEROUTPUT ON
-- Fresh dedicated schema only; no DROP or real data.
DECLARE
 ids VARCHAR2(200); cap NUMBER; occupied NUMBER; booking_id NUMBER;
BEGIN
 INSERT INTO sd_room VALUES('A101','hotel-a',2);
 INSERT INTO sd_room VALUES('A102','hotel-a',4);
 INSERT INTO sd_room VALUES('B101','hotel-b',4);
 INSERT INTO sd_booking(tenant_id,room_id,owner_id,check_in,check_out,guests,status)
 VALUES('hotel-a','A101','bob',DATE '2027-01-08',DATE '2027-01-10',1,'CONFIRMED');
 SELECT LISTAGG(room_id,',') WITHIN GROUP(ORDER BY room_id) INTO ids
 FROM sd_room r WHERE r.tenant_id='hotel-a' AND r.capacity>=2
 AND NOT EXISTS(SELECT 1 FROM sd_booking b WHERE b.tenant_id=r.tenant_id AND b.room_id=r.room_id
 AND b.status='CONFIRMED' AND b.check_in<DATE '2027-01-12' AND b.check_out>DATE '2027-01-10');
 IF ids IS NULL OR ids<>'A101,A102' THEN RAISE_APPLICATION_ERROR(-20001,'Unexpected search '||ids); END IF;
 SELECT capacity INTO cap FROM sd_room WHERE tenant_id='hotel-a' AND room_id='A101' FOR UPDATE;
 SELECT COUNT(*) INTO occupied FROM sd_booking WHERE tenant_id='hotel-a' AND room_id='A101'
 AND status='CONFIRMED' AND check_in<DATE '2027-01-12' AND check_out>DATE '2027-01-10';
 IF cap<2 OR occupied<>0 THEN RAISE_APPLICATION_ERROR(-20002,'Unexpected conflict'); END IF;
 INSERT INTO sd_booking(tenant_id,room_id,owner_id,check_in,check_out,guests,status)
 VALUES('hotel-a','A101','alice',DATE '2027-01-10',DATE '2027-01-12',2,'CONFIRMED') RETURNING id INTO booking_id;
 UPDATE sd_booking SET status='CANCELLED' WHERE id=booking_id AND tenant_id='hotel-a' AND owner_id='bob' AND status='CONFIRMED';
 IF SQL%ROWCOUNT<>0 THEN RAISE_APPLICATION_ERROR(-20003,'Foreign cancel'); END IF;
 UPDATE sd_booking SET status='CANCELLED' WHERE id=booking_id AND tenant_id='hotel-a' AND owner_id='alice' AND status='CONFIRMED';
 IF SQL%ROWCOUNT<>1 THEN RAISE_APPLICATION_ERROR(-20004,'Owner cancel'); END IF;
 UPDATE sd_booking SET status='CANCELLED' WHERE id=booking_id AND tenant_id='hotel-a' AND owner_id='alice' AND status='CONFIRMED';
 IF SQL%ROWCOUNT<>0 THEN RAISE_APPLICATION_ERROR(-20005,'Repeated transition'); END IF;
 DBMS_OUTPUT.PUT_LINE('SDD_ORACLE_CONTRACT_PASS');
 ROLLBACK;
END;
/
