-- It's better to manage data with migrations (e.g., Flyway) or handle duplicates in code.
-- For this demo, we'll just insert if empty or ignore errors manually in specific envs.
-- But since H2 is gone, be careful with re-runs on MySQL.
-- Let's comment out data initialization to prevent duplicates on restart, 
-- or use INSERT IGNORE if supported, or just let user manage data.
-- Since user asked for MySQL and persistence, repeated INSERTs will fail or duplicate.
-- Clearing this file for safety in persistent mode unless we add checks.

-- If you really want initial data for a fresh DB:
INSERT IGNORE INTO appointments (id, patient_name, department, status, appointment_time, notes) VALUES 
(1, '张三', '内科', '待支付', '2023-10-25 09:30:00', '轻微头痛'),
(2, '李四', '外科', '已完成', '2023-10-24 14:00:00', '骨折复查'),
(3, '王五', '皮肤科', '处理中', '2023-10-26 10:00:00', NULL),
(4, '赵六', '儿科', '重试中', '2023-10-25 11:15:00', '发烧39度');

INSERT IGNORE INTO wallet (user_id, balance) VALUES (1, 1000.00);
