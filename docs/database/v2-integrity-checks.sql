-- Serveflow V2 integrity checks (psql script, two parts)
--
-- Usage on an EMPTY database:
--   1. Apply V1 only (flyway migrate -target=1, or run V1__init_schema.sql)
--   2. psql -f this file with -v part=1   -> seeds data, including a row the backfill must handle
--   3. Apply V2
--   4. psql -f this file with -v part=2   -> valid inserts succeed, F1..F8 must each fail with ERROR
--
-- The automated equivalent is backend/src/test/java/lk/serveflow/shared/SchemaRelationshipIntegrityTest.java

\if :{?part}
\else
  \echo 'Pass -v part=1 or -v part=2'
  \quit
\endif

SELECT :part = 1 AS is_part1 \gset
\if :is_part1
\set ON_ERROR_STOP 1
INSERT INTO tenants(id,name,slug) VALUES ('a0000000-0000-0000-0000-000000000001','A','tenant-a');
INSERT INTO users(id,email,password_hash,full_name) VALUES ('f0000000-0000-0000-0000-000000000001','u@a.lk','h','U');
INSERT INTO restaurants(id,tenant_id,name) VALUES
 ('b0000000-0000-0000-0000-000000000001','a0000000-0000-0000-0000-000000000001','Burger House'),
 ('b0000000-0000-0000-0000-000000000002','a0000000-0000-0000-0000-000000000001','Pizza Palace');
INSERT INTO branches(id,tenant_id,restaurant_id,name,code,timezone) VALUES
 ('c0000000-0000-0000-0000-000000000001','a0000000-0000-0000-0000-000000000001','b0000000-0000-0000-0000-000000000001','Colombo','CMB','Asia/Colombo');
INSERT INTO menu_categories(id,tenant_id,restaurant_id,name) VALUES
 ('d0000000-0000-0000-0000-000000000001','a0000000-0000-0000-0000-000000000001','b0000000-0000-0000-0000-000000000001','Burgers'),
 ('d0000000-0000-0000-0000-000000000002','a0000000-0000-0000-0000-000000000001','b0000000-0000-0000-0000-000000000002','Pizza');
INSERT INTO menu_items(id,tenant_id,restaurant_id,category_id,name,base_price) VALUES
 ('e0000000-0000-0000-0000-000000000001','a0000000-0000-0000-0000-000000000001','b0000000-0000-0000-0000-000000000001','d0000000-0000-0000-0000-000000000001','Burger',1000),
 ('e0000000-0000-0000-0000-000000000002','a0000000-0000-0000-0000-000000000001','b0000000-0000-0000-0000-000000000002','d0000000-0000-0000-0000-000000000002','Pizza',2000);
INSERT INTO modifier_groups(id,tenant_id,restaurant_id,name) VALUES
 ('10000000-0000-0000-0000-0000000000a1','a0000000-0000-0000-0000-000000000001','b0000000-0000-0000-0000-000000000001','Size'),
 ('10000000-0000-0000-0000-0000000000a2','a0000000-0000-0000-0000-000000000001','b0000000-0000-0000-0000-000000000001','Sauce'),
 ('10000000-0000-0000-0000-0000000000b1','a0000000-0000-0000-0000-000000000001','b0000000-0000-0000-0000-000000000002','Crust');
INSERT INTO modifier_options(id,tenant_id,modifier_group_id,name,additional_price) VALUES
 ('20000000-0000-0000-0000-0000000000a1','a0000000-0000-0000-0000-000000000001','10000000-0000-0000-0000-0000000000a1','Large',200),
 ('20000000-0000-0000-0000-0000000000a2','a0000000-0000-0000-0000-000000000001','10000000-0000-0000-0000-0000000000a2','BBQ',50),
 ('20000000-0000-0000-0000-0000000000b1','a0000000-0000-0000-0000-000000000001','10000000-0000-0000-0000-0000000000b1','Thin',0);
INSERT INTO orders(id,tenant_id,branch_id,created_by,order_number,business_date,order_type,source,status,subtotal,service_charge_rate,tax_rate,total_amount,public_token) VALUES
 ('30000000-0000-0000-0000-000000000001','a0000000-0000-0000-0000-000000000001','c0000000-0000-0000-0000-000000000001','f0000000-0000-0000-0000-000000000001','261115-001','2026-11-15','TAKEAWAY','POS','ACCEPTED',1200,0,0,1200,'pub-aaaaaaaaaaaaaaaaaaaaaa1'),
 ('30000000-0000-0000-0000-000000000002','a0000000-0000-0000-0000-000000000001','c0000000-0000-0000-0000-000000000001','f0000000-0000-0000-0000-000000000001','261115-002','2026-11-15','TAKEAWAY','POS','ACCEPTED',1000,0,0,1000,'pub-aaaaaaaaaaaaaaaaaaaaaa2');
INSERT INTO order_items(id,tenant_id,order_id,menu_item_id,item_name,unit_price,quantity,modifiers_total,line_total) VALUES
 ('40000000-0000-0000-0000-000000000001','a0000000-0000-0000-0000-000000000001','30000000-0000-0000-0000-000000000001','e0000000-0000-0000-0000-000000000001','Burger',1000,1,200,1200);
INSERT INTO order_item_modifiers(tenant_id,order_item_id,modifier_option_id,group_name,option_name,additional_price) VALUES
 ('a0000000-0000-0000-0000-000000000001','40000000-0000-0000-0000-000000000001','20000000-0000-0000-0000-0000000000a1','Size','Large',200);
INSERT INTO payments(id,tenant_id,branch_id,order_id,method,amount,recorded_by) VALUES
 ('50000000-0000-0000-0000-000000000001','a0000000-0000-0000-0000-000000000001','c0000000-0000-0000-0000-000000000001','30000000-0000-0000-0000-000000000001','CARD',1200,'f0000000-0000-0000-0000-000000000001'),
 ('50000000-0000-0000-0000-000000000002','a0000000-0000-0000-0000-000000000001','c0000000-0000-0000-0000-000000000001','30000000-0000-0000-0000-000000000002','CARD',1000,'f0000000-0000-0000-0000-000000000001');
\else
\set ON_ERROR_STOP 0
\echo ==== backfill check
SELECT (SELECT restaurant_id FROM orders WHERE id='30000000-0000-0000-0000-000000000001') AS order_rest,
       (SELECT restaurant_id FROM order_items LIMIT 1) AS item_rest,
       (SELECT modifier_group_id FROM order_item_modifiers LIMIT 1) AS mod_group;
\echo ==== VALID (must succeed)
INSERT INTO payments(tenant_id,branch_id,order_id,payment_type,method,amount,refunded_payment_id,recorded_by) VALUES ('a0000000-0000-0000-0000-000000000001','c0000000-0000-0000-0000-000000000001','30000000-0000-0000-0000-000000000001','REFUND','CARD',100,'50000000-0000-0000-0000-000000000001','f0000000-0000-0000-0000-000000000001');
INSERT INTO order_item_modifiers(tenant_id,restaurant_id,order_item_id,modifier_group_id,modifier_option_id,group_name,option_name,additional_price) VALUES ('a0000000-0000-0000-0000-000000000001','b0000000-0000-0000-0000-000000000001','40000000-0000-0000-0000-000000000001','10000000-0000-0000-0000-0000000000a2','20000000-0000-0000-0000-0000000000a2','Sauce','BBQ',50);
\echo ==== EXPECTED FAILURES
\echo F1 order item from other restaurant (honest restaurant_id)
INSERT INTO order_items(tenant_id,restaurant_id,order_id,menu_item_id,item_name,unit_price,quantity,line_total) VALUES ('a0000000-0000-0000-0000-000000000001','b0000000-0000-0000-0000-000000000001','30000000-0000-0000-0000-000000000001','e0000000-0000-0000-0000-000000000002','Pizza',2000,1,2000);
\echo F2 order item lying about restaurant_id
INSERT INTO order_items(tenant_id,restaurant_id,order_id,menu_item_id,item_name,unit_price,quantity,line_total) VALUES ('a0000000-0000-0000-0000-000000000001','b0000000-0000-0000-0000-000000000002','30000000-0000-0000-0000-000000000001','e0000000-0000-0000-0000-000000000002','Pizza',2000,1,2000);
\echo F3 order claiming wrong restaurant for its branch
INSERT INTO orders(tenant_id,restaurant_id,branch_id,created_by,order_number,business_date,order_type,source,status,subtotal,service_charge_rate,tax_rate,total_amount,public_token) VALUES ('a0000000-0000-0000-0000-000000000001','b0000000-0000-0000-0000-000000000002','c0000000-0000-0000-0000-000000000001','f0000000-0000-0000-0000-000000000001','261115-009','2026-11-15','TAKEAWAY','POS','ACCEPTED',0,0,0,0,'pub-aaaaaaaaaaaaaaaaaaaaaa9');
\echo F4 refund of another order payment
INSERT INTO payments(tenant_id,branch_id,order_id,payment_type,method,amount,refunded_payment_id,recorded_by) VALUES ('a0000000-0000-0000-0000-000000000001','c0000000-0000-0000-0000-000000000001','30000000-0000-0000-0000-000000000001','REFUND','CARD',100,'50000000-0000-0000-0000-000000000002','f0000000-0000-0000-0000-000000000001');
\echo F5 option from other restaurant (honest group)
INSERT INTO order_item_modifiers(tenant_id,restaurant_id,order_item_id,modifier_group_id,modifier_option_id,group_name,option_name,additional_price) VALUES ('a0000000-0000-0000-0000-000000000001','b0000000-0000-0000-0000-000000000001','40000000-0000-0000-0000-000000000001','10000000-0000-0000-0000-0000000000b1','20000000-0000-0000-0000-0000000000b1','Crust','Thin',0);
\echo F6 option paired with the wrong group
INSERT INTO order_item_modifiers(tenant_id,restaurant_id,order_item_id,modifier_group_id,modifier_option_id,group_name,option_name,additional_price) VALUES ('a0000000-0000-0000-0000-000000000001','b0000000-0000-0000-0000-000000000001','40000000-0000-0000-0000-000000000001','10000000-0000-0000-0000-0000000000a1','20000000-0000-0000-0000-0000000000b1','Size','Thin',0);
\echo F7 same option twice on one item
INSERT INTO order_item_modifiers(tenant_id,restaurant_id,order_item_id,modifier_group_id,modifier_option_id,group_name,option_name,additional_price) VALUES ('a0000000-0000-0000-0000-000000000001','b0000000-0000-0000-0000-000000000001','40000000-0000-0000-0000-000000000001','10000000-0000-0000-0000-0000000000a1','20000000-0000-0000-0000-0000000000a1','Size','Large',200);
\echo F8 modifier row lying about restaurant
INSERT INTO order_item_modifiers(tenant_id,restaurant_id,order_item_id,modifier_group_id,modifier_option_id,group_name,option_name,additional_price) VALUES ('a0000000-0000-0000-0000-000000000001','b0000000-0000-0000-0000-000000000002','40000000-0000-0000-0000-000000000001','10000000-0000-0000-0000-0000000000b1','20000000-0000-0000-0000-0000000000b1','Crust','Thin',0);
\endif
