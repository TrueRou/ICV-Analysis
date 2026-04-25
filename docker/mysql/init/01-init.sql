SET NAMES utf8mb4;
SET time_zone = '+08:00';

CREATE TABLE IF NOT EXISTS tbl_user (
  id INT PRIMARY KEY AUTO_INCREMENT,
  username VARCHAR(100) NOT NULL,
  password VARCHAR(255) NOT NULL,
  email VARCHAR(255) NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_user_username (username),
  UNIQUE KEY uk_user_email (email)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS tbl_role (
  id INT PRIMARY KEY AUTO_INCREMENT,
  code VARCHAR(100) NOT NULL,
  name VARCHAR(100) NOT NULL,
  description VARCHAR(500) NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_role_code (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS tbl_permission (
  id INT PRIMARY KEY AUTO_INCREMENT,
  code VARCHAR(100) NOT NULL,
  name VARCHAR(100) NOT NULL,
  description VARCHAR(500) NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_permission_code (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS tbl_user_role (
  id INT PRIMARY KEY AUTO_INCREMENT,
  user_id INT NOT NULL,
  role_id INT NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_user_role (user_id, role_id),
  KEY idx_user_role_role_id (role_id),
  CONSTRAINT fk_user_role_user FOREIGN KEY (user_id) REFERENCES tbl_user (id) ON DELETE CASCADE,
  CONSTRAINT fk_user_role_role FOREIGN KEY (role_id) REFERENCES tbl_role (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS tbl_role_permission (
  id INT PRIMARY KEY AUTO_INCREMENT,
  role_id INT NOT NULL,
  permission_id INT NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_role_permission (role_id, permission_id),
  KEY idx_role_permission_permission_id (permission_id),
  CONSTRAINT fk_role_permission_role FOREIGN KEY (role_id) REFERENCES tbl_role (id) ON DELETE CASCADE,
  CONSTRAINT fk_role_permission_permission FOREIGN KEY (permission_id) REFERENCES tbl_permission (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS tbl_audit_log (
  id INT PRIMARY KEY AUTO_INCREMENT,
  user_id INT NULL,
  action VARCHAR(100) NOT NULL,
  target_type VARCHAR(100) NULL,
  target_id INT NULL,
  target_desc VARCHAR(500) NULL,
  details TEXT NULL,
  ip_address VARCHAR(64) NULL,
  user_agent VARCHAR(512) NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_audit_user_id (user_id),
  KEY idx_audit_action (action),
  KEY idx_audit_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS tbl_login_log (
  id INT PRIMARY KEY AUTO_INCREMENT,
  user_id INT NULL,
  username VARCHAR(100) NULL,
  login_status VARCHAR(50) NOT NULL,
  failure_reason VARCHAR(500) NULL,
  ip_address VARCHAR(64) NULL,
  user_agent VARCHAR(512) NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_login_user_id (user_id),
  KEY idx_login_username (username),
  KEY idx_login_status (login_status),
  KEY idx_login_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS tbl_gnss_data (
  id INT PRIMARY KEY AUTO_INCREMENT,
  timestamp DATETIME(6) NULL,
  header VARCHAR(64) NULL,
  gps_week INT NULL,
  gps_time DOUBLE NULL,
  heading DOUBLE NULL,
  pitch DOUBLE NULL,
  roll DOUBLE NULL,
  gyro_x DOUBLE NULL,
  gyro_y DOUBLE NULL,
  gyro_z DOUBLE NULL,
  acc_x DOUBLE NULL,
  acc_y DOUBLE NULL,
  acc_z DOUBLE NULL,
  latitude DOUBLE NULL,
  longitude DOUBLE NULL,
  altitude DOUBLE NULL,
  ve DOUBLE NULL,
  vn DOUBLE NULL,
  vu DOUBLE NULL,
  v DOUBLE NULL,
  nsv1 INT NULL,
  nsv2 INT NULL,
  status INT NULL,
  age INT NULL,
  warning INT NULL,
  cs VARCHAR(64) NULL,
  crlf VARCHAR(64) NULL,
  raw_data TEXT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_gnss_timestamp (timestamp),
  KEY idx_gnss_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS tbl_mm_wave_scan (
  id INT PRIMARY KEY AUTO_INCREMENT,
  file_name VARCHAR(255) NULL,
  sensor_id INT NULL,
  total_frames INT NULL,
  objects_stored INT NULL,
  status VARCHAR(20) NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_file_name (file_name),
  KEY idx_mm_scan_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS tbl_mm_wave_object (
  id INT PRIMARY KEY AUTO_INCREMENT,
  scan_id INT NOT NULL,
  timestamp DATETIME(6) NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  meas_counter INT NULL,
  nof_objects INT NULL,
  interface_version INT NULL,
  object_id INT NULL,
  dist_long DOUBLE NULL,
  dist_lat DOUBLE NULL,
  vrel_long DOUBLE NULL,
  vrel_lat DOUBLE NULL,
  rcs DOUBLE NULL,
  dyn_prop INT NULL,
  dist_long_rms INT NULL,
  dist_lat_rms INT NULL,
  vrel_long_rms INT NULL,
  vrel_lat_rms INT NULL,
  arel_long_rms INT NULL,
  arel_lat_rms INT NULL,
  orientation_rms INT NULL,
  prob_of_exist INT NULL,
  meas_state INT NULL,
  arel_long DOUBLE NULL,
  arel_lat DOUBLE NULL,
  orientation_angle DOUBLE NULL,
  object_length DOUBLE NULL,
  object_width DOUBLE NULL,
  object_class INT NULL,
  collision_warning INT NULL,
  KEY idx_mm_obj_scan_id (scan_id),
  KEY idx_mm_obj_timestamp (timestamp)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS tbl_laser_lidar_scan (
  id INT PRIMARY KEY AUTO_INCREMENT,
  capture_file VARCHAR(255) NULL,
  imported_frames INT NULL,
  imported_points INT NULL,
  downsample_ratio INT NULL,
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  KEY idx_laser_scan_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS tbl_laser_lidar_frame (
  id INT PRIMARY KEY AUTO_INCREMENT,
  scan_id INT NOT NULL,
  frame_index INT NULL,
  point_count INT NULL,
  timestamp_start DOUBLE NULL,
  timestamp_end DOUBLE NULL,
  KEY idx_laser_frame_scan_id (scan_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS tbl_laser_lidar_point (
  id INT PRIMARY KEY AUTO_INCREMENT,
  scan_id INT NOT NULL,
  frame_id INT NOT NULL,
  timestamp DOUBLE NULL,
  x DOUBLE NULL,
  y DOUBLE NULL,
  z DOUBLE NULL,
  intensity INT NULL,
  KEY idx_laser_point_scan_id (scan_id),
  KEY idx_laser_point_frame_id (frame_id),
  KEY idx_laser_point_timestamp (timestamp)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS tbl_laser_lidar_fusion_config (
  id INT PRIMARY KEY AUTO_INCREMENT,
  scan_id INT NULL,
  name VARCHAR(100) NOT NULL DEFAULT 'default',
  yaw_deg DOUBLE NOT NULL DEFAULT -217.0,
  pitch_deg DOUBLE NOT NULL DEFAULT -2.1,
  roll_deg DOUBLE NOT NULL DEFAULT -1.1,
  trans_x DOUBLE NOT NULL DEFAULT 0.03,
  trans_y DOUBLE NOT NULL DEFAULT -0.88,
  trans_z DOUBLE NOT NULL DEFAULT 0.62,
  camera_fx DOUBLE NOT NULL DEFAULT 2041.23,
  camera_fy DOUBLE NOT NULL DEFAULT 2038.77,
  camera_cx DOUBLE NOT NULL DEFAULT 997.69,
  camera_cy DOUBLE NOT NULL DEFAULT 544.68,
  dist_k1 DOUBLE NOT NULL DEFAULT -0.529,
  dist_k2 DOUBLE NOT NULL DEFAULT 0.375,
  dist_p1 DOUBLE NOT NULL DEFAULT 0,
  dist_p2 DOUBLE NOT NULL DEFAULT 0,
  dist_k3 DOUBLE NOT NULL DEFAULT 0,
  point_size INT NOT NULL DEFAULT 2,
  min_intensity INT NOT NULL DEFAULT 10,
  min_distance DOUBLE NOT NULL DEFAULT 0,
  max_distance DOUBLE NOT NULL DEFAULT 500,
  filter_ground BOOLEAN NOT NULL DEFAULT FALSE,
  ground_z_threshold DOUBLE NOT NULL DEFAULT -2.5,
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  KEY idx_laser_fusion_scan_id (scan_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS tbl_video_file_record (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  original_name VARCHAR(255) NOT NULL,
  stored_name VARCHAR(255) NOT NULL,
  file_path VARCHAR(500) NOT NULL,
  file_size BIGINT NOT NULL,
  file_type VARCHAR(100) NULL,
  description VARCHAR(500) NULL,
  duration VARCHAR(20) NULL,
  resolution VARCHAR(50) NULL,
  upload_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_upload_time (upload_time),
  KEY idx_file_type (file_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS tbl_video_frame_record (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  camera_id VARCHAR(64) NOT NULL,
  frame_number BIGINT NOT NULL,
  timestamp BIGINT NOT NULL,
  datetime DATETIME NOT NULL,
  image_format VARCHAR(10) NOT NULL,
  width INT NOT NULL,
  height INT NOT NULL,
  image_path VARCHAR(512) NOT NULL,
  source_topic VARCHAR(256) NOT NULL DEFAULT '',
  image_size BIGINT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  remark VARCHAR(512) NULL,
  KEY idx_camera_timestamp (camera_id, timestamp),
  KEY idx_timestamp (timestamp)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS tbl_video_process_record (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  video_file_id BIGINT NOT NULL,
  original_name VARCHAR(255) NOT NULL,
  stored_name VARCHAR(255) NOT NULL,
  video_path VARCHAR(500) NOT NULL,
  frame_count INT NULL,
  extracted_count INT NULL,
  fps DOUBLE NULL,
  duration_seconds DOUBLE NULL,
  video_width INT NULL,
  video_height INT NULL,
  codec_name VARCHAR(50) NULL,
  bitrate BIGINT NULL,
  output_directory VARCHAR(500) NULL,
  compression_quality INT NULL,
  target_width INT NULL,
  target_height INT NULL,
  status VARCHAR(20) NOT NULL,
  error_message VARCHAR(1000) NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NULL,
  completed_at DATETIME NULL,
  frame_interval INT NULL,
  file_mtime BIGINT NULL,
  KEY idx_video_file_id (video_file_id),
  KEY idx_process_status (status),
  KEY idx_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS tbl_export_task (
  id INT PRIMARY KEY AUTO_INCREMENT,
  user_id INT NOT NULL,
  data_type VARCHAR(50) NOT NULL,
  dataset VARCHAR(100) NULL,
  export_mode VARCHAR(50) NULL,
  task_name VARCHAR(255) NOT NULL,
  status VARCHAR(30) NOT NULL,
  source_table VARCHAR(100) NULL,
  time_column VARCHAR(100) NULL,
  requested_fields TEXT NULL,
  filters_json TEXT NULL,
  start_time DATETIME NULL,
  end_time DATETIME NULL,
  file_name VARCHAR(255) NULL,
  file_path VARCHAR(500) NULL,
  error_message TEXT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  finished_at DATETIME NULL,
  KEY idx_export_user_id (user_id),
  KEY idx_export_status (status),
  KEY idx_export_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO tbl_permission (code, name, description) VALUES
  ('user:access', '访问用户信息', '查看当前用户访问权限'),
  ('user:manage', '用户管理', '管理系统用户和用户角色'),
  ('role:manage', '角色权限管理', '管理角色、权限和授权关系'),
  ('gnss:import', '导入 GNSS 数据', '上传并解析 GNSS 数据'),
  ('gnss:delete', '删除 GNSS 数据', '清空或删除 GNSS 数据'),
  ('laser:import', '导入激光雷达数据', '上传并解析激光雷达数据'),
  ('mmwave:import', '导入毫米波雷达数据', '上传并解析毫米波雷达数据'),
  ('export:create', '创建导出任务', '创建数据导出任务')
ON DUPLICATE KEY UPDATE name = VALUES(name), description = VALUES(description);

INSERT INTO tbl_role (code, name, description) VALUES
  ('admin', '管理员', '拥有系统全部权限'),
  ('student', '学生', '默认注册用户角色，可访问基础功能')
ON DUPLICATE KEY UPDATE name = VALUES(name), description = VALUES(description);

INSERT IGNORE INTO tbl_role_permission (role_id, permission_id)
SELECT r.id, p.id FROM tbl_role r JOIN tbl_permission p
WHERE r.code = 'admin';

INSERT IGNORE INTO tbl_role_permission (role_id, permission_id)
SELECT r.id, p.id FROM tbl_role r JOIN tbl_permission p
WHERE r.code = 'student' AND p.code IN ('user:access');
