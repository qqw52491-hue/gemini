CREATE TABLE IF NOT EXISTS users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(100) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL,
    role VARCHAR(50) NOT NULL
);

-- Initial Data (Only if needed, better handled in app but good for setup)
-- INSERT INTO users (username, password, role) VALUES ('admin', 'password', 'admin') ON DUPLICATE KEY UPDATE username=username;
