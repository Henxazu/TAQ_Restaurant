-- ============================================================================
-- TAQ_Restaurant Seed Data (Week 1 / Week 4 Demo Seed)
-- Target: 1 Admin, 2 Staff, 1 demo Customer, 10 Dining Tables, 15 Menu Items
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
    SELECT 'Khai vị' AS cat, 'Gỏi cuốn tôm thịt' AS name, 'Gỏi cuốn tươi với tôm, thịt luộc và rau thơm' AS description, 65000.00 AS price, '/images/dishes/goi-cuon.jpg' AS image_url, 1 AS is_available
    UNION ALL SELECT 'Khai vị', 'Chả giò hải sản', 'Chả giò chiên giòn nhân hải sản', 79000.00, '/images/dishes/cha-gio.jpg', 1
    UNION ALL SELECT 'Khai vị', 'Súp cua trứng bắc thảo', 'Súp cua nóng hổi với trứng bắc thảo', 59000.00, '/images/dishes/sup-cua.jpg', 1
    UNION ALL SELECT 'Món chính', 'Bò bít tết sốt tiêu đen', 'Bò Úc áp chảo, sốt tiêu đen, khoai tây nghiền', 185000.00, '/images/dishes/bo-bit-tet.jpg', 1
    UNION ALL SELECT 'Món chính', 'Cá hồi áp chảo', 'Cá hồi Na Uy áp chảo, sốt chanh dây', 215000.00, '/images/dishes/ca-hoi.jpg', 1
    UNION ALL SELECT 'Món chính', 'Cơm chiên hải sản', 'Cơm chiên tôm, mực và rau củ', 95000.00, '/images/dishes/com-chien.jpg', 0
    UNION ALL SELECT 'Lẩu & Nướng', 'Lẩu thái hải sản', 'Lẩu chua cay với tôm, mực, nghêu (2-3 người)', 320000.00, '/images/dishes/lau-thai.jpg', 1
    UNION ALL SELECT 'Lẩu & Nướng', 'Sườn heo nướng mật ong', 'Sườn heo nướng than hoa ướp mật ong', 165000.00, '/images/dishes/suon-nuong.jpg', 1
    UNION ALL SELECT 'Lẩu & Nướng', 'Bò nướng lá lốt', 'Bò cuốn lá lốt nướng thơm lừng', 135000.00, '/images/dishes/bo-la-lot.jpg', 1
    UNION ALL SELECT 'Tráng miệng', 'Bánh flan caramel', 'Bánh flan mềm mịn với caramel', 35000.00, '/images/dishes/flan.jpg', 1
    UNION ALL SELECT 'Tráng miệng', 'Chè khúc bạch', 'Chè khúc bạch hạnh nhân mát lạnh', 45000.00, '/images/dishes/khuc-bach.jpg', 1
    UNION ALL SELECT 'Tráng miệng', 'Kem dừa', 'Kem dừa béo thơm phục vụ trong trái dừa', 55000.00, '/images/dishes/kem-dua.jpg', 0
    UNION ALL SELECT 'Đồ uống', 'Trà đào cam sả', 'Trà đào thanh mát với cam và sả', 49000.00, '/images/dishes/tra-dao.jpg', 1
    UNION ALL SELECT 'Đồ uống', 'Cà phê sữa đá', 'Cà phê phin truyền thống với sữa đặc', 39000.00, '/images/dishes/ca-phe.jpg', 1
    UNION ALL SELECT 'Đồ uống', 'Nước ép cam tươi', 'Cam vắt tươi nguyên chất', 45000.00, '/images/dishes/nuoc-cam.jpg', 1
) v
JOIN categories c ON c.name = v.cat
WHERE NOT EXISTS (SELECT 1 FROM menu_items m WHERE m.name = v.name);
