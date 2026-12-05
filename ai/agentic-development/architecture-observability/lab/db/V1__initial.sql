CREATE SCHEMA aog_lab;
CREATE TABLE aog_lab.customer(id bigint PRIMARY KEY);
CREATE TABLE aog_lab.orders(id bigint PRIMARY KEY, customer_id bigint NOT NULL REFERENCES aog_lab.customer(id));
