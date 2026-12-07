INSERT INTO nlq_customer(id,tenant_id,owner_id,city,company,revenue_cents,last_order) VALUES
(1,'tenant-a','alice','Berlin','Alpha% Labs',10000,DATE '2026-07-01'),
(2,'tenant-a','alice','Munich','Beta_ Studio',20000,DATE '2026-09-30'),
(3,'tenant-a','alice','Berlin','AlphaX Labs',15000,DATE '2026-10-01'),
(4,'tenant-a','alice','Hamburg','Omega',5000,DATE '2026-12-06'),
(5,'tenant-a','alice',NULL,'Null City',30000,NULL),
(6,'tenant-a','bob','Berlin','Restricted',15000,DATE '2026-09-01'),
(7,'tenant-b','alice','Berlin','Foreign',15000,DATE '2026-09-01'),
(8,'tenant-a','alice','Munich','Gamma!',10000,DATE '2026-12-01');
