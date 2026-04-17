CREATE TABLE IF NOT EXISTS tbl_audit_log (
    id INT PRIMARY KEY AUTO_INCREMENT,
    user_id INT NULL COMMENT '操作用户ID',
    action VARCHAR(64) NOT NULL COMMENT '操作类型: LOGIN, LOGOUT, CREATE, UPDATE, DELETE, ASSIGN_ROLE, etc.',
    target_type VARCHAR(64) NOT NULL COMMENT '目标实体类型: USER, ROLE, PERMISSION, etc.',
    target_id INT NULL COMMENT '目标实体ID',
    target_desc VARCHAR(255) NULL COMMENT '目标描述信息',
    details TEXT NULL COMMENT '操作详情JSON',
    ip_address VARCHAR(45) NULL COMMENT 'IP地址',
    user_agent VARCHAR(255) NULL COMMENT 'User-Agent',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_user_id (user_id),
    INDEX idx_action (action),
    INDEX idx_target (target_type, target_id),
    INDEX idx_created_at (created_at),
    CONSTRAINT fk_audit_log_user FOREIGN KEY (user_id) REFERENCES tbl_user(id) ON DELETE SET NULL
) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS tbl_login_log (
    id INT PRIMARY KEY AUTO_INCREMENT,
    user_id INT NULL COMMENT '登录用户ID',
    username VARCHAR(64) NOT NULL COMMENT '登录用户名',
    login_status VARCHAR(16) NOT NULL COMMENT '登录状态: SUCCESS, FAILED',
    failure_reason VARCHAR(128) NULL COMMENT '失败原因',
    ip_address VARCHAR(45) NULL COMMENT 'IP地址',
    user_agent VARCHAR(255) NULL COMMENT 'User-Agent',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_user_id (user_id),
    INDEX idx_username (username),
    INDEX idx_status (login_status),
    INDEX idx_created_at (created_at),
    CONSTRAINT fk_login_log_user FOREIGN KEY (user_id) REFERENCES tbl_user(id) ON DELETE SET NULL
) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
