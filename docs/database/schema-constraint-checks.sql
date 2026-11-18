-- Serveflow schema constraint checks (psql script)
-- Run against an EMPTY database after applying the Flyway migrations:
--   psql "postgresql://serveflow:serveflow@localhost:5433/serveflow_check" -f docs/database/schema-constraint-checks.sql
-- Everything before the "EXPECTED FAILURES" marker must succeed; all 11 statements after it must fail with ERROR.
\set ON_ERROR_STOP 0
-- seed two tenants
INSERT INTO tenants(id,name,slug) VALUES ('00000000-0000-0000-0000-00000000000a','A','tenant-a'),('00000000-0000-0000-0000-00000000000b','B','tenant-b');
INSERT INTO users(id,email,password_hash,full_name) VALUES ('00000000-0000-0000-0000-000000000001','x@y.lk','h','U') ;
INSERT INTO restaurants(id,tenant_id,name) VALUES ('10000000-0000-0000-0000-00000000000a','00000000-0000-0000-0000-00000000000a','R-A'),('10000000-0000-0000-0000-00000000000b','00000000-0000-0000-0000-00000000000b','R-B');
INSERT INTO branches(id,tenant_id,restaurant_id,name,code,timezone,service_charge_rate,tax_rate) VALUES
 ('20000000-0000-0000-0000-00000000000a','00000000-0000-0000-0000-00000000000a','10000000-0000-0000-0000-00000000000a','Colombo','CMB','Asia/Colombo',0.10,0.18),
 ('20000000-0000-0000-0000-00000000000b','00000000-0000-0000-0000-00000000000b','10000000-0000-0000-0000-00000000000b','Galle','GAL','Asia/Colombo',0,0);
INSERT INTO menu_categories(id,tenant_id,restaurant_id,name) VALUES ('30000000-0000-0000-0000-00000000000a','00000000-0000-0000-0000-00000000000a','10000000-0000-0000-0000-00000000000a','Burgers'),('30000000-0000-0000-0000-00000000000b','00000000-0000-0000-0000-00000000000b','10000000-0000-0000-0000-00000000000b','Pizza');
INSERT INTO menu_items(id,tenant_id,restaurant_id,category_id,name,base_price) VALUES ('40000000-0000-0000-0000-00000000000a','00000000-0000-0000-0000-00000000000a','10000000-0000-0000-0000-00000000000a','30000000-0000-0000-0000-00000000000a','Cheeseburger',1000.00);
INSERT INTO dining_tables(id,tenant_id,branch_id,table_number,qr_token) VALUES ('50000000-0000-0000-0000-00000000000a','00000000-0000-0000-0000-00000000000a','20000000-0000-0000-0000-00000000000a','T1','abcdefghijklmnopqrstuvwxyz012345');
INSERT INTO tenant_memberships(id,tenant_id,user_id,role,all_branches) VALUES ('60000000-0000-0000-0000-00000000000a','00000000-0000-0000-0000-00000000000a','00000000-0000-0000-0000-000000000001','OWNER',true);
INSERT INTO orders(id,tenant_id,branch_id,table_id,created_by,order_number,business_date,order_type,source,status,subtotal,service_charge_rate,service_charge_amount,tax_rate,tax_amount,total_amount,public_token)
 VALUES ('70000000-0000-0000-0000-00000000000a','00000000-0000-0000-0000-00000000000a','20000000-0000-0000-0000-00000000000a','50000000-0000-0000-0000-00000000000a',NULL,'261115-001','2026-11-15','DINE_IN','QR','NEW',2000,0.10,200,0.18,396,2596,'pubtoken-aaaaaaaaaaaaaaaa');
INSERT INTO order_items(tenant_id,order_id,menu_item_id,item_name,unit_price,quantity,line_total) VALUES ('00000000-0000-0000-0000-00000000000a','70000000-0000-0000-0000-00000000000a','40000000-0000-0000-0000-00000000000a','Cheeseburger',1000,2,2000);
INSERT INTO payments(id,tenant_id,branch_id,order_id,method,amount,tendered_amount,change_amount,recorded_by) VALUES ('80000000-0000-0000-0000-00000000000a','00000000-0000-0000-0000-00000000000a','20000000-0000-0000-0000-00000000000a','70000000-0000-0000-0000-00000000000a','CASH',2596,3000,404,'00000000-0000-0000-0000-000000000001');
INSERT INTO payments(tenant_id,branch_id,order_id,payment_type,method,amount,refunded_payment_id,recorded_by) VALUES ('00000000-0000-0000-0000-00000000000a','20000000-0000-0000-0000-00000000000a','70000000-0000-0000-0000-00000000000a','REFUND','CASH',100,'80000000-0000-0000-0000-00000000000a','00000000-0000-0000-0000-000000000001');
INSERT INTO branch_order_counters(branch_id,business_date,tenant_id) VALUES ('20000000-0000-0000-0000-00000000000a','2026-11-15','00000000-0000-0000-0000-00000000000a')
 ON CONFLICT (branch_id,business_date) DO UPDATE SET last_value = branch_order_counters.last_value + 1 RETURNING last_value;
\echo ==== EXPECTED FAILURES BELOW ====
\echo 1 cross-tenant branch on restaurant
INSERT INTO branches(tenant_id,restaurant_id,name,code,timezone) VALUES ('00000000-0000-0000-0000-00000000000a','10000000-0000-0000-0000-00000000000b','X','XX','Asia/Colombo');
\echo 2 item with category from other restaurant
INSERT INTO menu_items(tenant_id,restaurant_id,category_id,name,base_price) VALUES ('00000000-0000-0000-0000-00000000000a','10000000-0000-0000-0000-00000000000a','30000000-0000-0000-0000-00000000000b','Bad',1);
\echo 3 branch override for other restaurant item
INSERT INTO branch_menu_items(tenant_id,restaurant_id,branch_id,menu_item_id) VALUES ('00000000-0000-0000-0000-00000000000b','10000000-0000-0000-0000-00000000000b','20000000-0000-0000-0000-00000000000b','40000000-0000-0000-0000-00000000000a');
\echo 4 order on tenant B using tenant A table
INSERT INTO orders(tenant_id,branch_id,table_id,order_number,business_date,order_type,source,status,subtotal,service_charge_rate,tax_rate,total_amount,public_token) VALUES ('00000000-0000-0000-0000-00000000000b','20000000-0000-0000-0000-00000000000b','50000000-0000-0000-0000-00000000000a','1','2026-11-15','DINE_IN','QR','NEW',0,0,0,0,'tok2-aaaaaaaaaaaaaaaaaaaa');
\echo 5 QR takeaway
INSERT INTO orders(tenant_id,branch_id,order_number,business_date,order_type,source,status,subtotal,service_charge_rate,tax_rate,total_amount,public_token) VALUES ('00000000-0000-0000-0000-00000000000a','20000000-0000-0000-0000-00000000000a','2','2026-11-15','TAKEAWAY','QR','NEW',0,0,0,0,'tok3-aaaaaaaaaaaaaaaaaaaa');
\echo 6 duplicate order number
INSERT INTO orders(tenant_id,branch_id,created_by,order_number,business_date,order_type,source,status,subtotal,service_charge_rate,tax_rate,total_amount,public_token) VALUES ('00000000-0000-0000-0000-00000000000a','20000000-0000-0000-0000-00000000000a','00000000-0000-0000-0000-000000000001','261115-001','2026-11-15','TAKEAWAY','POS','ACCEPTED',0,0,0,0,'tok4-aaaaaaaaaaaaaaaaaaaa');
\echo 7 payment with wrong branch
INSERT INTO payments(tenant_id,branch_id,order_id,method,amount,recorded_by) VALUES ('00000000-0000-0000-0000-00000000000b','20000000-0000-0000-0000-00000000000b','70000000-0000-0000-0000-00000000000a','CARD',1,'00000000-0000-0000-0000-000000000001');
\echo 8 bad change calc
INSERT INTO payments(tenant_id,branch_id,order_id,method,amount,tendered_amount,change_amount,recorded_by) VALUES ('00000000-0000-0000-0000-00000000000a','20000000-0000-0000-0000-00000000000a','70000000-0000-0000-0000-00000000000a','CASH',100,500,1,'00000000-0000-0000-0000-000000000001');
\echo 9 owner without all_branches
INSERT INTO tenant_memberships(tenant_id,user_id,role) VALUES ('00000000-0000-0000-0000-00000000000b','00000000-0000-0000-0000-000000000001','OWNER');
\echo 10 cancelled without reason
UPDATE orders SET status='CANCELLED' WHERE id='70000000-0000-0000-0000-00000000000a';
\echo 11 branch membership to other tenant branch
INSERT INTO branch_memberships(tenant_id,membership_id,branch_id) VALUES ('00000000-0000-0000-0000-00000000000a','60000000-0000-0000-0000-00000000000a','20000000-0000-0000-0000-00000000000b');
