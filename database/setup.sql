-- Run once as a local MySQL administrator. Choose a new password and update .env.
CREATE DATABASE IF NOT EXISTS expense_manager CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER 'expense_app'@'localhost' IDENTIFIED BY 'CHANGE_ME';
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, REFERENCES
  ON expense_manager.* TO 'expense_app'@'localhost';
-- Flyway creates the tables at startup.
