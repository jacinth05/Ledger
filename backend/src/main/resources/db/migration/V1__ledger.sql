CREATE TABLE users (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 name VARCHAR(100) NOT NULL,
 email VARCHAR(254) NOT NULL UNIQUE,
 password_hash VARCHAR(100) NOT NULL,
 user_role VARCHAR(20) NOT NULL DEFAULT 'USER'
);
CREATE TABLE categories (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 user_id BIGINT NOT NULL,
 name VARCHAR(60) NOT NULL,
 kind VARCHAR(7) NOT NULL CHECK(kind IN ('INCOME','EXPENSE')),
 UNIQUE(user_id,name,kind), UNIQUE(id,user_id,kind),
 FOREIGN KEY(user_id) REFERENCES users(id)
);
CREATE TABLE transactions (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 user_id BIGINT NOT NULL,
 category_id BIGINT NOT NULL,
 kind VARCHAR(7) NOT NULL CHECK(kind IN ('INCOME','EXPENSE')),
 amount DECIMAL(12,2) NOT NULL CHECK(amount>0),
 transaction_date DATE NOT NULL,
 description VARCHAR(255) NOT NULL DEFAULT '',
 FOREIGN KEY(user_id) REFERENCES users(id),
 FOREIGN KEY(category_id,user_id,kind) REFERENCES categories(id,user_id,kind)
);
CREATE INDEX tx_owner_date ON transactions(user_id,transaction_date);
CREATE TABLE budgets (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 user_id BIGINT NOT NULL,
 budget_year INT NOT NULL CHECK(budget_year BETWEEN 1900 AND 9999),
 budget_month INT NOT NULL CHECK(budget_month BETWEEN 1 AND 12),
 amount_limit DECIMAL(12,2) NOT NULL CHECK(amount_limit>0),
 UNIQUE(user_id,budget_year,budget_month),
 FOREIGN KEY(user_id) REFERENCES users(id)
);
CREATE TABLE refresh_tokens (
 id BIGINT AUTO_INCREMENT PRIMARY KEY,
 user_id BIGINT NOT NULL,
 token_hash VARCHAR(64) NOT NULL UNIQUE,
 expires_at BIGINT NOT NULL,
 FOREIGN KEY(user_id) REFERENCES users(id)
);
