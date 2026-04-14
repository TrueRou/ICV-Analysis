CREATE TABLE IF NOT EXISTS tbl_role (
    id INT PRIMARY KEY AUTO_INCREMENT,
    code VARCHAR(64) NOT NULL UNIQUE,
    name VARCHAR(64) NOT NULL,
    description VARCHAR(255) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS tbl_permission (
    id INT PRIMARY KEY AUTO_INCREMENT,
    code VARCHAR(128) NOT NULL UNIQUE,
    name VARCHAR(64) NOT NULL,
    description VARCHAR(255) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS tbl_user_role (
    id INT PRIMARY KEY AUTO_INCREMENT,
    user_id INT NOT NULL,
    role_id INT NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_user_role (user_id, role_id),
    CONSTRAINT fk_user_role_user FOREIGN KEY (user_id) REFERENCES tbl_user(id) ON DELETE CASCADE,
    CONSTRAINT fk_user_role_role FOREIGN KEY (role_id) REFERENCES tbl_role(id) ON DELETE CASCADE
) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS tbl_role_permission (
    id INT PRIMARY KEY AUTO_INCREMENT,
    role_id INT NOT NULL,
    permission_id INT NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_role_permission (role_id, permission_id),
    CONSTRAINT fk_role_permission_role FOREIGN KEY (role_id) REFERENCES tbl_role(id) ON DELETE CASCADE,
    CONSTRAINT fk_role_permission_permission FOREIGN KEY (permission_id) REFERENCES tbl_permission(id) ON DELETE CASCADE
) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS tbl_export_task (
    id INT PRIMARY KEY AUTO_INCREMENT,
    user_id INT NOT NULL,
    data_type VARCHAR(32) NOT NULL,
    task_name VARCHAR(128) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    source_table VARCHAR(128) NOT NULL,
    time_column VARCHAR(128) NOT NULL,
    requested_fields TEXT NOT NULL,
    start_time DATETIME NULL,
    end_time DATETIME NULL,
    file_name VARCHAR(255) NULL,
    file_path VARCHAR(512) NULL,
    error_message VARCHAR(500) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    finished_at DATETIME NULL,
    CONSTRAINT fk_export_task_user FOREIGN KEY (user_id) REFERENCES tbl_user(id) ON DELETE CASCADE
) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

ALTER TABLE tbl_role CONVERT TO CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
ALTER TABLE tbl_permission CONVERT TO CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
ALTER TABLE tbl_user_role CONVERT TO CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
ALTER TABLE tbl_role_permission CONVERT TO CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
ALTER TABLE tbl_export_task CONVERT TO CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

INSERT INTO tbl_role (code, name, description)
VALUES
    ('admin', 'Administrator', 'Full system and export management access'),
    ('teacher', 'Teacher Reviewer', 'Can access business data and export allowed reports'),
    ('student', 'Student User', 'Has restricted access to data and exports')
ON DUPLICATE KEY UPDATE
    name = VALUES(name),
    description = VALUES(description),
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO tbl_permission (code, name, description)
VALUES
    ('user:manage', 'User Management', 'Manage users and user-role relationships'),
    ('role:manage', 'Role Management', 'Manage roles and role-permission relationships'),
    ('report:export', 'Report Export', 'Create and track export tasks'),
    ('report:export:gnss', 'GNSS Export', 'Export GNSS data'),
    ('report:export:mmwave', 'Millimeter Wave Export', 'Export millimeter-wave data'),
    ('report:export:lidar', 'Lidar Export', 'Export lidar data'),
    ('report:export:all-fields', 'Custom Fields Export', 'Export user-selected fields')
ON DUPLICATE KEY UPDATE
    name = VALUES(name),
    description = VALUES(description),
    updated_at = CURRENT_TIMESTAMP;

INSERT INTO tbl_role_permission (role_id, permission_id)
SELECT role_table.id, permission_table.id
FROM tbl_role role_table
JOIN tbl_permission permission_table
WHERE role_table.code = 'admin'
ON DUPLICATE KEY UPDATE role_id = VALUES(role_id);

INSERT INTO tbl_role_permission (role_id, permission_id)
SELECT role_table.id, permission_table.id
FROM tbl_role role_table
JOIN tbl_permission permission_table
WHERE role_table.code = 'teacher'
  AND permission_table.code IN ('report:export', 'report:export:gnss', 'report:export:mmwave', 'report:export:lidar', 'report:export:all-fields')
ON DUPLICATE KEY UPDATE role_id = VALUES(role_id);

INSERT INTO tbl_role_permission (role_id, permission_id)
SELECT role_table.id, permission_table.id
FROM tbl_role role_table
JOIN tbl_permission permission_table
WHERE role_table.code = 'student'
  AND permission_table.code IN ('report:export', 'report:export:gnss')
ON DUPLICATE KEY UPDATE role_id = VALUES(role_id);