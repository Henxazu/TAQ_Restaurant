-- ============================================================================
-- TAQ_Restaurant Seed Data (Week 1 / Week 4 Demo Seed)
-- Target: 1 Admin, 2 Staff, 1 demo Customer, 10 Dining Tables, 15 Menu Items,
--         plus idempotent historical PAID orders & bookings for Reports/History.
-- Activated by the `dev` profile (spring.sql.init.mode=always):
--   mvn spring-boot:run "-Dspring-boot.run.profiles=dev"
-- Every statement is idempotent, so restarting the app never duplicates rows.
--
-- Demo accounts (BCrypt hashes below):
--   admin@taq.vn     / Admin@123     (ROLE_ADMIN)
--   staff1@taq.vn    / Staff@123     (ROLE_STAFF)
--   staff2@taq.vn    / Staff@123     (ROLE_STAFF)
--   customer@taq.vn  / Customer@123  (ROLE_CUSTOMER)
-- ============================================================================

-- ---------------------------------------------------------------------------
-- 1. Users (email and phone are UNIQUE -> INSERT IGNORE)
-- ---------------------------------------------------------------------------
INSERT IGNORE INTO users (full_name, email, phone, password_hash, role, status, created_at, updated_at) VALUES
('Quản trị viên',   'admin@taq.vn',    '0900000001', '$2a$10$l9nH1Uo1tSbwxnxYBDJ4kO452ZKbjMCbdv/0TuBzgN7DPIVIFUrDu', 'ROLE_ADMIN',    'ACTIVE', NOW(), NOW()),
('Nhân viên Một',   'staff1@taq.vn',   '0900000002', '$2a$10$44XaulzOc.GSe7WmZrcVw.OgerAswk8MkjfRg7nl///iWwoUkblpu', 'ROLE_STAFF',    'ACTIVE', NOW(), NOW()),
('Nhân viên Hai',   'staff2@taq.vn',   '0900000003', '$2a$10$44XaulzOc.GSe7WmZrcVw.OgerAswk8MkjfRg7nl///iWwoUkblpu', 'ROLE_STAFF',    'ACTIVE', NOW(), NOW()),
('Nguyễn An',       'customer@taq.vn', '0900000004', '$2a$10$fH6xn3F.0KM7VDqbnyjdFeWSgDt48RC3d7bQDtKTwqDx9AzTj8cCO', 'ROLE_CUSTOMER', 'ACTIVE', NOW(), NOW());

-- ---------------------------------------------------------------------------
-- 2. Categories (name is UNIQUE). The last one is inactive: hidden from the
--    public menu (US-CUST-01 validation rule).
-- ---------------------------------------------------------------------------
INSERT IGNORE INTO categories (name, description, is_active, created_at) VALUES
('Khai vị',      'Món khai vị nhẹ nhàng mở đầu bữa ăn',    1, NOW()),
('Món chính',    'Các món chính đậm đà',                    1, NOW()),
('Lẩu & Nướng',  'Lẩu và đồ nướng cho nhóm bạn',            1, NOW()),
('Tráng miệng',  'Món ngọt kết thúc bữa ăn',                1, NOW()),
('Đồ uống',      'Nước giải khát, trà và cà phê',           1, NOW()),
('Món theo mùa', 'Danh mục tạm ngưng (đang ẩn khỏi menu)', 0, NOW());

-- ---------------------------------------------------------------------------
-- 3. Dining tables (table_code is UNIQUE). version starts at 0 (@Version).
-- ---------------------------------------------------------------------------
INSERT IGNORE INTO dining_tables (table_code, capacity, zone, status, version) VALUES
('T-01', 2, 'Tầng 1', 'AVAILABLE', 0),
('T-02', 2, 'Tầng 1', 'AVAILABLE', 0),
('T-03', 4, 'Tầng 1', 'AVAILABLE', 0),
('T-04', 4, 'Tầng 1', 'AVAILABLE', 0),
('T-05', 4, 'Tầng 1', 'AVAILABLE', 0),
('T-06', 6, 'Tầng 2', 'AVAILABLE', 0),
('T-07', 6, 'Tầng 2', 'AVAILABLE', 0),
('T-08', 8, 'Tầng 2', 'AVAILABLE', 0),
('T-09', 8, 'Tầng 2', 'AVAILABLE', 0),
('T-10', 12, 'Phòng VIP', 'AVAILABLE', 0);

-- ---------------------------------------------------------------------------
-- 4. Menu items: 15 dishes (3 per active category), 2 marked Out of Stock.
--    Guarded by NOT EXISTS on name so reruns do not duplicate dishes.
-- ---------------------------------------------------------------------------
INSERT INTO menu_items (category_id, name, description, price, image_url, is_available, is_deleted, created_at, updated_at)
SELECT c.id, v.name, v.description, v.price, v.image_url, v.is_available, 0, NOW(), NOW()
FROM (
    SELECT 'Khai vị' AS cat, 'Gỏi cuốn tôm thịt' AS name, 'Gỏi cuốn tươi với tôm, thịt luộc và rau thơm' AS description, 65000.00 AS price, '/images/dishes/goi-cuon.svg' AS image_url, 1 AS is_available
    UNION ALL SELECT 'Khai vị', 'Chả giò hải sản', 'Chả giò chiên giòn nhân hải sản', 79000.00, '/images/dishes/cha-gio.svg', 1
    UNION ALL SELECT 'Khai vị', 'Súp cua trứng bắc thảo', 'Súp cua nóng hổi với trứng bắc thảo', 59000.00, '/images/dishes/sup-cua.svg', 1
    UNION ALL SELECT 'Món chính', 'Bò bít tết sốt tiêu đen', 'Bò Úc áp chảo, sốt tiêu đen, khoai tây nghiền', 185000.00, '/images/dishes/bo-bit-tet.svg', 1
    UNION ALL SELECT 'Món chính', 'Cá hồi áp chảo', 'Cá hồi Na Uy áp chảo, sốt chanh dây', 215000.00, '/images/dishes/ca-hoi.svg', 1
    UNION ALL SELECT 'Món chính', 'Cơm chiên hải sản', 'Cơm chiên tôm, mực và rau củ', 95000.00, '/images/dishes/com-chien.svg', 0
    UNION ALL SELECT 'Lẩu & Nướng', 'Lẩu thái hải sản', 'Lẩu chua cay với tôm, mực, nghêu (2-3 người)', 320000.00, '/images/dishes/lau-thai.svg', 1
    UNION ALL SELECT 'Lẩu & Nướng', 'Sườn heo nướng mật ong', 'Sườn heo nướng than hoa ướp mật ong', 165000.00, '/images/dishes/suon-nuong.svg', 1
    UNION ALL SELECT 'Lẩu & Nướng', 'Bò nướng lá lốt', 'Bò cuốn lá lốt nướng thơm lừng', 135000.00, '/images/dishes/bo-la-lot.svg', 1
    UNION ALL SELECT 'Tráng miệng', 'Bánh flan caramel', 'Bánh flan mềm mịn với caramel', 35000.00, '/images/dishes/flan.svg', 1
    UNION ALL SELECT 'Tráng miệng', 'Chè khúc bạch', 'Chè khúc bạch hạnh nhân mát lạnh', 45000.00, '/images/dishes/khuc-bach.svg', 1
    UNION ALL SELECT 'Tráng miệng', 'Kem dừa', 'Kem dừa béo thơm phục vụ trong trái dừa', 55000.00, '/images/dishes/kem-dua.svg', 0
    UNION ALL SELECT 'Đồ uống', 'Trà đào cam sả', 'Trà đào thanh mát với cam và sả', 49000.00, '/images/dishes/tra-dao.svg', 1
    UNION ALL SELECT 'Đồ uống', 'Cà phê sữa đá', 'Cà phê phin truyền thống với sữa đặc', 39000.00, '/images/dishes/ca-phe.svg', 1
    UNION ALL SELECT 'Đồ uống', 'Nước ép cam tươi', 'Cam vắt tươi nguyên chất', 45000.00, '/images/dishes/nuoc-cam.svg', 1
) v
JOIN categories c ON c.name = v.cat
WHERE NOT EXISTS (SELECT 1 FROM menu_items m WHERE m.name = v.name);

-- Migrate legacy .jpg seed URLs to the bundled .svg illustrations idempotently
UPDATE menu_items
SET image_url = REPLACE(image_url, '.jpg', '.svg')
WHERE image_url LIKE '/images/dishes/%.jpg';

-- ---------------------------------------------------------------------------
-- 5. Historical Demo Reservations, PAID Orders & Order Items (Week 4 Analytics)
--    Keyed by unique [DEMO-SEED-XX] special_notes so restarts never duplicate.
-- ---------------------------------------------------------------------------
INSERT INTO reservations (customer_id, dining_table_id, reservation_date_time, guest_count, special_notes, status, reject_reason, created_at)
SELECT u.id, t.id, v.res_time, v.guests, v.notes, v.status, v.reject_reason, v.created_time
FROM (
    SELECT 'T-03' AS tcode, DATE_SUB(NOW(), INTERVAL 6 DAY) AS res_time, 2 AS guests, '[DEMO-SEED-01] Window table dinner' AS notes, 'COMPLETED' AS status, NULL AS reject_reason, DATE_SUB(NOW(), INTERVAL 6 DAY) AS created_time
    UNION ALL SELECT 'T-06', DATE_SUB(NOW(), INTERVAL 5 DAY), 4, '[DEMO-SEED-02] Family hotpot night', 'COMPLETED', NULL, DATE_SUB(NOW(), INTERVAL 5 DAY)
    UNION ALL SELECT 'T-04', DATE_SUB(NOW(), INTERVAL 3 DAY), 2, '[DEMO-SEED-03] Anniversary steak dinner', 'COMPLETED', NULL, DATE_SUB(NOW(), INTERVAL 3 DAY)
    UNION ALL SELECT 'T-08', DATE_SUB(NOW(), INTERVAL 2 DAY), 6, '[DEMO-SEED-04] Team celebration BBQ', 'COMPLETED', NULL, DATE_SUB(NOW(), INTERVAL 2 DAY)
    UNION ALL SELECT 'T-01', DATE_SUB(NOW(), INTERVAL 1 DAY), 2, '[DEMO-SEED-05] Quiet lunch for two', 'COMPLETED', NULL, DATE_SUB(NOW(), INTERVAL 1 DAY)
    UNION ALL SELECT 'T-05', DATE_SUB(NOW(), INTERVAL 3 HOUR), 4, '[DEMO-SEED-06] Today lunch special', 'COMPLETED', NULL, DATE_SUB(NOW(), INTERVAL 4 HOUR)
) v
JOIN users u ON u.email = 'customer@taq.vn'
JOIN dining_tables t ON t.table_code = v.tcode
WHERE NOT EXISTS (SELECT 1 FROM reservations r WHERE r.special_notes = v.notes);

INSERT INTO reservations (customer_id, dining_table_id, reservation_date_time, guest_count, special_notes, status, reject_reason, created_at)
SELECT u.id, NULL, v.res_time, v.guests, v.notes, v.status, v.reject_reason, v.created_time
FROM (
    SELECT DATE_SUB(NOW(), INTERVAL 4 DAY) AS res_time, 10 AS guests, '[DEMO-SEED-07] Large VIP request' AS notes, 'RES_REJECTED' AS status, 'VIP room already booked for private event' AS reject_reason, DATE_SUB(NOW(), INTERVAL 4 DAY) AS created_time
    UNION ALL SELECT DATE_SUB(NOW(), INTERVAL 1 DAY), 3, '[DEMO-SEED-08] Cancelled evening booking', 'RES_CANCELLED', NULL, DATE_SUB(NOW(), INTERVAL 1 DAY)
) v
JOIN users u ON u.email = 'customer@taq.vn'
WHERE NOT EXISTS (SELECT 1 FROM reservations r WHERE r.special_notes = v.notes);

INSERT INTO orders (reservation_id, dining_table_id, customer_id, status, total_amount, payment_method, paid_at, created_at)
SELECT r.id, r.dining_table_id, r.customer_id, 'PAID', v.total_amount, v.pay_method, r.reservation_date_time, r.created_at
FROM (
    SELECT '[DEMO-SEED-01] Window table dinner' AS notes, 533000.00 AS total_amount, 'CASH' AS pay_method
    UNION ALL SELECT '[DEMO-SEED-02] Family hotpot night', 831000.00, 'BANK_TRANSFER'
    UNION ALL SELECT '[DEMO-SEED-03] Anniversary steak dinner', 663000.00, 'BANK_TRANSFER'
    UNION ALL SELECT '[DEMO-SEED-04] Team celebration BBQ', 1105000.00, 'BANK_TRANSFER'
    UNION ALL SELECT '[DEMO-SEED-05] Quiet lunch for two', 402000.00, 'CASH'
    UNION ALL SELECT '[DEMO-SEED-06] Today lunch special', 633000.00, 'CASH'
) v
JOIN reservations r ON r.special_notes = v.notes
WHERE NOT EXISTS (SELECT 1 FROM orders o WHERE o.reservation_id = r.id);

INSERT INTO order_items (order_id, menu_item_id, quantity, unit_price, status, created_at)
SELECT o.id, m.id, v.qty, m.price, 'SERVED', o.created_at
FROM (
    SELECT '[DEMO-SEED-01] Window table dinner' AS notes, 'Gỏi cuốn tôm thịt' AS dish, 2 AS qty
    UNION ALL SELECT '[DEMO-SEED-01] Window table dinner', 'Bò bít tết sốt tiêu đen', 1
    UNION ALL SELECT '[DEMO-SEED-01] Window table dinner', 'Cá hồi áp chảo', 1
    UNION ALL SELECT '[DEMO-SEED-02] Family hotpot night', 'Lẩu thái hải sản', 1
    UNION ALL SELECT '[DEMO-SEED-02] Family hotpot night', 'Sườn heo nướng mật ong', 2
    UNION ALL SELECT '[DEMO-SEED-02] Family hotpot night', 'Chả giò hải sản', 1
    UNION ALL SELECT '[DEMO-SEED-02] Family hotpot night', 'Trà đào cam sả', 2
    UNION ALL SELECT '[DEMO-SEED-03] Anniversary steak dinner', 'Bò bít tết sốt tiêu đen', 2
    UNION ALL SELECT '[DEMO-SEED-03] Anniversary steak dinner', 'Cá hồi áp chảo', 1
    UNION ALL SELECT '[DEMO-SEED-03] Anniversary steak dinner', 'Cà phê sữa đá', 2
    UNION ALL SELECT '[DEMO-SEED-04] Team celebration BBQ', 'Lẩu thái hải sản', 2
    UNION ALL SELECT '[DEMO-SEED-04] Team celebration BBQ', 'Sườn heo nướng mật ong', 2
    UNION ALL SELECT '[DEMO-SEED-04] Team celebration BBQ', 'Bò nướng lá lốt', 1
    UNION ALL SELECT '[DEMO-SEED-05] Quiet lunch for two', 'Bò bít tết sốt tiêu đen', 1
    UNION ALL SELECT '[DEMO-SEED-05] Quiet lunch for two', 'Gỏi cuốn tôm thịt', 2
    UNION ALL SELECT '[DEMO-SEED-05] Quiet lunch for two', 'Cà phê sữa đá', 1
    UNION ALL SELECT '[DEMO-SEED-05] Quiet lunch for two', 'Chè khúc bạch', 1
    UNION ALL SELECT '[DEMO-SEED-06] Today lunch special', 'Cá hồi áp chảo', 2
    UNION ALL SELECT '[DEMO-SEED-06] Today lunch special', 'Chả giò hải sản', 1
    UNION ALL SELECT '[DEMO-SEED-06] Today lunch special', 'Trà đào cam sả', 2
    UNION ALL SELECT '[DEMO-SEED-06] Today lunch special', 'Nước ép cam tươi', 1
) v
JOIN reservations r ON r.special_notes = v.notes
JOIN orders o ON o.reservation_id = r.id
JOIN menu_items m ON m.name = v.dish
WHERE NOT EXISTS (SELECT 1 FROM order_items oi WHERE oi.order_id = o.id AND oi.menu_item_id = m.id);
