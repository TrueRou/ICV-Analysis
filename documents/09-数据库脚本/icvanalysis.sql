/*
 Navicat Premium Dump SQL

 Source Server         : localhost_3306
 Source Server Type    : MariaDB
 Source Server Version : 120202 (12.2.2-MariaDB-ubu2404)
 Source Host           : localhost:3306
 Source Schema         : icvanalysis

 Target Server Type    : MariaDB
 Target Server Version : 120202 (12.2.2-MariaDB-ubu2404)
 File Encoding         : 65001

 Date: 23/04/2026 11:21:35
*/

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- ----------------------------
-- Table structure for alembic_version
-- ----------------------------
DROP TABLE IF EXISTS `alembic_version`;
CREATE TABLE `alembic_version` (
  `version_num` varchar(32) NOT NULL,
  PRIMARY KEY (`version_num`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_uca1400_ai_ci;

-- ----------------------------
-- Table structure for tbl_audit_log
-- ----------------------------
DROP TABLE IF EXISTS `tbl_audit_log`;
CREATE TABLE `tbl_audit_log` (
  `id` int(11) NOT NULL AUTO_INCREMENT,
  `user_id` int(11) DEFAULT NULL COMMENT '操作用户ID',
  `action` varchar(64) NOT NULL COMMENT '操作类型: LOGIN, LOGOUT, CREATE, UPDATE, DELETE, ASSIGN_ROLE, etc.',
  `target_type` varchar(64) NOT NULL COMMENT '目标实体类型: USER, ROLE, PERMISSION, etc.',
  `target_id` int(11) DEFAULT NULL COMMENT '目标实体ID',
  `target_desc` varchar(255) DEFAULT NULL COMMENT '目标描述信息',
  `details` text DEFAULT NULL COMMENT '操作详情JSON',
  `ip_address` varchar(45) DEFAULT NULL COMMENT 'IP地址',
  `user_agent` varchar(255) DEFAULT NULL COMMENT 'User-Agent',
  `created_at` datetime NOT NULL DEFAULT current_timestamp(),
  PRIMARY KEY (`id`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_action` (`action`),
  KEY `idx_target` (`target_type`,`target_id`),
  KEY `idx_created_at` (`created_at`),
  CONSTRAINT `fk_audit_log_user` FOREIGN KEY (`user_id`) REFERENCES `tbl_user` (`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------
-- Table structure for tbl_export_task
-- ----------------------------
DROP TABLE IF EXISTS `tbl_export_task`;
CREATE TABLE `tbl_export_task` (
  `id` int(11) NOT NULL AUTO_INCREMENT,
  `user_id` int(11) NOT NULL,
  `data_type` varchar(32) NOT NULL,
  `dataset` varchar(64) DEFAULT NULL COMMENT '导出数据集标识，如 gnss.data / lidar.scan / mmwave.object',
  `export_mode` varchar(16) DEFAULT NULL COMMENT '导出模式：summary / detail',
  `task_name` varchar(128) NOT NULL,
  `status` varchar(32) NOT NULL DEFAULT 'PENDING',
  `source_table` varchar(128) NOT NULL,
  `time_column` varchar(128) NOT NULL,
  `requested_fields` mediumtext NOT NULL,
  `filters_json` text DEFAULT NULL COMMENT '结构化筛选条件 JSON',
  `start_time` datetime DEFAULT NULL,
  `end_time` datetime DEFAULT NULL,
  `file_name` varchar(255) DEFAULT NULL,
  `file_path` varchar(512) DEFAULT NULL,
  `error_message` varchar(500) DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT current_timestamp(),
  `updated_at` datetime NOT NULL DEFAULT current_timestamp() ON UPDATE current_timestamp(),
  `finished_at` datetime DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `fk_export_task_user` (`user_id`),
  CONSTRAINT `fk_export_task_user` FOREIGN KEY (`user_id`) REFERENCES `tbl_user` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=23 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------
-- Table structure for tbl_gnss_data
-- ----------------------------
DROP TABLE IF EXISTS `tbl_gnss_data`;
CREATE TABLE `tbl_gnss_data` (
  `id` int(11) NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `timestamp` datetime(6) NOT NULL COMMENT '时间戳',
  `header` varchar(20) NOT NULL COMMENT '报文头 - $GPCHC',
  `gps_week` int(11) DEFAULT NULL COMMENT 'GPS周 - 自1980-1-6至当前的星期数',
  `gps_time` decimal(12,3) DEFAULT NULL COMMENT 'GPS时间 - 自本周日00:00:00至当前的秒数',
  `heading` decimal(8,2) DEFAULT NULL COMMENT '航向角 - 0至359.99度，北偏东顺时针为正',
  `pitch` decimal(8,2) DEFAULT NULL COMMENT '俯仰角 - (-90至90度)，车头上扬为正',
  `roll` decimal(8,2) DEFAULT NULL COMMENT '横滚角 - (-180至180度)，车身右侧为正',
  `gyro_x` decimal(10,4) DEFAULT NULL COMMENT '陀螺X轴',
  `gyro_y` decimal(10,4) DEFAULT NULL COMMENT '陀螺Y轴',
  `gyro_z` decimal(10,4) DEFAULT NULL COMMENT '陀螺Z轴',
  `acc_x` decimal(12,6) DEFAULT NULL COMMENT '加速度X轴',
  `acc_y` decimal(12,6) DEFAULT NULL COMMENT '加速度Y轴',
  `acc_z` decimal(12,6) DEFAULT NULL COMMENT '加速度Z轴',
  `latitude` decimal(12,8) DEFAULT NULL COMMENT '纬度 - (-90°至90°)',
  `longitude` decimal(13,8) DEFAULT NULL COMMENT '经度 - (-180°至180°)',
  `altitude` decimal(10,2) DEFAULT NULL COMMENT '高度 - 单位：米',
  `ve` decimal(10,4) DEFAULT NULL COMMENT '东向速度 - 单位：米/秒',
  `vn` decimal(10,4) DEFAULT NULL COMMENT '北向速度 - 单位：米/秒',
  `vu` decimal(10,4) DEFAULT NULL COMMENT '天向速度 - 单位：米/秒',
  `v` decimal(10,4) DEFAULT NULL COMMENT '车辆速度',
  `nsv1` int(11) DEFAULT NULL COMMENT '主天线卫星数',
  `nsv2` int(11) DEFAULT NULL COMMENT '副天线卫星数',
  `status` int(11) DEFAULT NULL COMMENT '系统/卫星状态',
  `age` int(11) DEFAULT NULL COMMENT '差分延时',
  `warning` int(11) DEFAULT NULL COMMENT '预留/警告',
  `cs` varchar(10) DEFAULT NULL COMMENT '校验',
  `crlf` varchar(10) DEFAULT NULL COMMENT '固定包尾',
  `raw_data` text DEFAULT NULL COMMENT '原始数据行',
  `created_at` datetime(6) NOT NULL DEFAULT current_timestamp(6) COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_timestamp` (`timestamp`),
  KEY `idx_gps_time` (`gps_week`,`gps_time`),
  KEY `idx_location` (`latitude`,`longitude`),
  KEY `idx_created_at` (`created_at`)
) ENGINE=InnoDB AUTO_INCREMENT=55632 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='GNSS数据表 - $GPCHC协议';

-- ----------------------------
-- Table structure for tbl_laser_lidar_frame
-- ----------------------------
DROP TABLE IF EXISTS `tbl_laser_lidar_frame`;
CREATE TABLE `tbl_laser_lidar_frame` (
  `id` int(11) NOT NULL AUTO_INCREMENT,
  `scan_id` int(11) NOT NULL,
  `frame_index` int(11) NOT NULL,
  `point_count` int(11) NOT NULL DEFAULT 0,
  `timestamp_start` double DEFAULT NULL,
  `timestamp_end` double DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_laser_frame_scan` (`scan_id`),
  CONSTRAINT `fk_laser_frame_scan` FOREIGN KEY (`scan_id`) REFERENCES `tbl_laser_lidar_scan` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=12053 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_uca1400_ai_ci;

-- ----------------------------
-- Table structure for tbl_laser_lidar_fusion_config
-- ----------------------------
DROP TABLE IF EXISTS `tbl_laser_lidar_fusion_config`;
CREATE TABLE `tbl_laser_lidar_fusion_config` (
  `id` int(11) NOT NULL AUTO_INCREMENT,
  `scan_id` int(11) DEFAULT NULL,
  `name` varchar(100) NOT NULL DEFAULT 'default',
  `yaw_deg` double NOT NULL DEFAULT -222,
  `pitch_deg` double NOT NULL DEFAULT 0,
  `roll_deg` double NOT NULL DEFAULT 0,
  `trans_x` double NOT NULL DEFAULT -0.03,
  `trans_y` double NOT NULL DEFAULT 0.88,
  `trans_z` double NOT NULL DEFAULT -0.18,
  `camera_fx` double NOT NULL DEFAULT 2041.23,
  `camera_fy` double NOT NULL DEFAULT 2038.77,
  `camera_cx` double NOT NULL DEFAULT 997.69,
  `camera_cy` double NOT NULL DEFAULT 544.68,
  `dist_k1` double NOT NULL DEFAULT -0.529,
  `dist_k2` double NOT NULL DEFAULT 0.375,
  `dist_p1` double NOT NULL DEFAULT 0,
  `dist_p2` double NOT NULL DEFAULT 0,
  `dist_k3` double NOT NULL DEFAULT 0,
  `point_size` int(11) NOT NULL DEFAULT 2,
  `min_intensity` int(11) NOT NULL DEFAULT 10,
  `min_distance` double NOT NULL DEFAULT 0.2,
  `max_distance` double NOT NULL DEFAULT 500,
  `filter_ground` tinyint(1) NOT NULL DEFAULT 0,
  `ground_z_threshold` double NOT NULL DEFAULT -2.5,
  `created_at` datetime(6) NOT NULL DEFAULT current_timestamp(6),
  PRIMARY KEY (`id`),
  KEY `fk_fusion_config_scan` (`scan_id`),
  CONSTRAINT `fk_fusion_config_scan` FOREIGN KEY (`scan_id`) REFERENCES `tbl_laser_lidar_scan` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_uca1400_ai_ci;

-- ----------------------------
-- Table structure for tbl_laser_lidar_point
-- ----------------------------
DROP TABLE IF EXISTS `tbl_laser_lidar_point`;
CREATE TABLE `tbl_laser_lidar_point` (
  `id` int(11) NOT NULL AUTO_INCREMENT,
  `scan_id` int(11) NOT NULL,
  `frame_id` int(11) NOT NULL,
  `timestamp` double NOT NULL,
  `x` double NOT NULL,
  `y` double NOT NULL,
  `z` double NOT NULL,
  `intensity` int(11) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_laser_point_scan` (`scan_id`),
  KEY `idx_laser_point_frame` (`frame_id`),
  KEY `idx_laser_point_timestamp` (`timestamp`),
  CONSTRAINT `fk_laser_point_frame` FOREIGN KEY (`frame_id`) REFERENCES `tbl_laser_lidar_frame` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_laser_point_scan` FOREIGN KEY (`scan_id`) REFERENCES `tbl_laser_lidar_scan` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=18896589 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_uca1400_ai_ci;

-- ----------------------------
-- Table structure for tbl_laser_lidar_scan
-- ----------------------------
DROP TABLE IF EXISTS `tbl_laser_lidar_scan`;
CREATE TABLE `tbl_laser_lidar_scan` (
  `id` int(11) NOT NULL AUTO_INCREMENT,
  `capture_file` varchar(255) NOT NULL,
  `imported_frames` int(11) NOT NULL DEFAULT 0,
  `imported_points` int(11) NOT NULL DEFAULT 0,
  `downsample_ratio` int(11) NOT NULL DEFAULT 1,
  `created_at` datetime(6) NOT NULL DEFAULT current_timestamp(6),
  PRIMARY KEY (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=7 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_uca1400_ai_ci;

-- ----------------------------
-- Table structure for tbl_login_log
-- ----------------------------
DROP TABLE IF EXISTS `tbl_login_log`;
CREATE TABLE `tbl_login_log` (
  `id` int(11) NOT NULL AUTO_INCREMENT,
  `user_id` int(11) DEFAULT NULL COMMENT '登录用户ID',
  `username` varchar(64) NOT NULL COMMENT '登录用户名',
  `login_status` varchar(16) NOT NULL COMMENT '登录状态: SUCCESS, FAILED',
  `failure_reason` varchar(128) DEFAULT NULL COMMENT '失败原因',
  `ip_address` varchar(45) DEFAULT NULL COMMENT 'IP地址',
  `user_agent` varchar(255) DEFAULT NULL COMMENT 'User-Agent',
  `created_at` datetime NOT NULL DEFAULT current_timestamp(),
  PRIMARY KEY (`id`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_username` (`username`),
  KEY `idx_status` (`login_status`),
  KEY `idx_created_at` (`created_at`),
  CONSTRAINT `fk_login_log_user` FOREIGN KEY (`user_id`) REFERENCES `tbl_user` (`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------
-- Table structure for tbl_mm_wave_object
-- ----------------------------
DROP TABLE IF EXISTS `tbl_mm_wave_object`;
CREATE TABLE `tbl_mm_wave_object` (
  `id` int(11) NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `scan_id` int(11) NOT NULL COMMENT '所属扫描记录ID',
  `timestamp` datetime(6) DEFAULT NULL COMMENT '时间戳',
  `created_at` datetime NOT NULL DEFAULT current_timestamp() COMMENT '创建时间',
  `meas_counter` int(11) DEFAULT NULL COMMENT '测量周期计数器',
  `nof_objects` int(11) DEFAULT NULL COMMENT '当前周期目标数量',
  `interface_version` int(11) DEFAULT NULL COMMENT '接口版本',
  `object_id` int(11) DEFAULT NULL COMMENT '雷达分配的目标ID',
  `dist_long` double DEFAULT NULL COMMENT '纵向距离(m)，res=0.2，offset=-500',
  `dist_lat` double DEFAULT NULL COMMENT '横向距离(m)，res=0.2，offset=-204.6',
  `vrel_long` double DEFAULT NULL COMMENT '纵向相对速度(m/s)，res=0.25，offset=-128',
  `vrel_lat` double DEFAULT NULL COMMENT '横向相对速度(m/s)，res=0.25，offset=-64',
  `rcs` double DEFAULT NULL COMMENT '雷达截面积(dBm²)，res=0.5，offset=-64',
  `dyn_prop` int(11) DEFAULT NULL COMMENT '动态属性（运动/静止等）',
  `dist_long_rms` int(11) DEFAULT NULL COMMENT '纵向距离RMS',
  `dist_lat_rms` int(11) DEFAULT NULL COMMENT '横向距离RMS',
  `vrel_long_rms` int(11) DEFAULT NULL COMMENT '纵向速度RMS',
  `vrel_lat_rms` int(11) DEFAULT NULL COMMENT '横向速度RMS',
  `arel_long_rms` int(11) DEFAULT NULL COMMENT '纵向加速度RMS',
  `arel_lat_rms` int(11) DEFAULT NULL COMMENT '横向加速度RMS',
  `orientation_rms` int(11) DEFAULT NULL COMMENT '方向角RMS',
  `prob_of_exist` int(11) DEFAULT NULL COMMENT '存在概率',
  `meas_state` int(11) DEFAULT NULL COMMENT '测量状态',
  `arel_long` double DEFAULT NULL COMMENT '纵向加速度(m/s²)，res=0.01，offset=-10',
  `arel_lat` double DEFAULT NULL COMMENT '横向加速度(m/s²)，res=0.01，offset=-2.5',
  `orientation_angle` double DEFAULT NULL COMMENT '方向角(°)，res=0.4，offset=-180',
  `object_length` double DEFAULT NULL COMMENT '目标长度(m)，res=0.2',
  `object_width` double DEFAULT NULL COMMENT '目标宽度(m)，res=0.2',
  `object_class` int(11) DEFAULT NULL COMMENT '目标分类',
  `collision_warning` int(11) DEFAULT NULL COMMENT '碰撞预警',
  PRIMARY KEY (`id`) USING BTREE,
  KEY `idx_scan_id` (`scan_id`) USING BTREE,
  KEY `idx_timestamp` (`timestamp`) USING BTREE,
  KEY `idx_meas_counter` (`meas_counter`) USING BTREE,
  KEY `idx_created_at` (`created_at`) USING BTREE,
  CONSTRAINT `tbl_mm_wave_object_ibfk_1` FOREIGN KEY (`scan_id`) REFERENCES `tbl_mm_wave_scan` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=350283 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ROW_FORMAT=DYNAMIC COMMENT='毫米波雷达目标对象表';

-- ----------------------------
-- Table structure for tbl_mm_wave_scan
-- ----------------------------
DROP TABLE IF EXISTS `tbl_mm_wave_scan`;
CREATE TABLE `tbl_mm_wave_scan` (
  `id` int(11) NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `file_name` varchar(255) DEFAULT NULL COMMENT '导入文件名',
  `sensor_id` int(11) DEFAULT NULL COMMENT '传感器编号',
  `total_frames` int(11) DEFAULT NULL COMMENT '解析的CAN帧总数',
  `objects_stored` int(11) DEFAULT NULL COMMENT '入库的目标对象数',
  `status` varchar(20) DEFAULT NULL COMMENT '处理状态（processing/processed）',
  `created_at` datetime NOT NULL DEFAULT current_timestamp() COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  KEY `idx_file_name` (`file_name`) USING BTREE,
  KEY `idx_created_at` (`created_at`) USING BTREE
) ENGINE=InnoDB AUTO_INCREMENT=15 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci ROW_FORMAT=DYNAMIC COMMENT='毫米波雷达扫描记录表';

-- ----------------------------
-- Table structure for tbl_permission
-- ----------------------------
DROP TABLE IF EXISTS `tbl_permission`;
CREATE TABLE `tbl_permission` (
  `id` int(11) NOT NULL AUTO_INCREMENT,
  `code` varchar(128) NOT NULL,
  `name` varchar(64) NOT NULL,
  `description` varchar(255) DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT current_timestamp(),
  `updated_at` datetime NOT NULL DEFAULT current_timestamp() ON UPDATE current_timestamp(),
  PRIMARY KEY (`id`),
  UNIQUE KEY `code` (`code`)
) ENGINE=InnoDB AUTO_INCREMENT=29 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------
-- Table structure for tbl_role
-- ----------------------------
DROP TABLE IF EXISTS `tbl_role`;
CREATE TABLE `tbl_role` (
  `id` int(11) NOT NULL AUTO_INCREMENT,
  `code` varchar(64) NOT NULL,
  `name` varchar(64) NOT NULL,
  `description` varchar(255) DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT current_timestamp(),
  `updated_at` datetime NOT NULL DEFAULT current_timestamp() ON UPDATE current_timestamp(),
  PRIMARY KEY (`id`),
  UNIQUE KEY `code` (`code`)
) ENGINE=InnoDB AUTO_INCREMENT=13 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------
-- Table structure for tbl_role_permission
-- ----------------------------
DROP TABLE IF EXISTS `tbl_role_permission`;
CREATE TABLE `tbl_role_permission` (
  `id` int(11) NOT NULL AUTO_INCREMENT,
  `role_id` int(11) NOT NULL,
  `permission_id` int(11) NOT NULL,
  `created_at` datetime NOT NULL DEFAULT current_timestamp(),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_role_permission` (`role_id`,`permission_id`),
  KEY `fk_role_permission_permission` (`permission_id`),
  CONSTRAINT `fk_role_permission_permission` FOREIGN KEY (`permission_id`) REFERENCES `tbl_permission` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_role_permission_role` FOREIGN KEY (`role_id`) REFERENCES `tbl_role` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=41 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------
-- Table structure for tbl_user
-- ----------------------------
DROP TABLE IF EXISTS `tbl_user`;
CREATE TABLE `tbl_user` (
  `id` int(11) NOT NULL AUTO_INCREMENT,
  `username` varchar(255) NOT NULL,
  `password` varchar(255) NOT NULL,
  `email` varchar(255) NOT NULL,
  `created_at` datetime NOT NULL DEFAULT current_timestamp() ON UPDATE current_timestamp(),
  `updated_at` datetime NOT NULL DEFAULT current_timestamp() ON UPDATE current_timestamp(),
  PRIMARY KEY (`id`),
  KEY `username` (`username`)
) ENGINE=InnoDB AUTO_INCREMENT=16 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------
-- Table structure for tbl_user_role
-- ----------------------------
DROP TABLE IF EXISTS `tbl_user_role`;
CREATE TABLE `tbl_user_role` (
  `id` int(11) NOT NULL AUTO_INCREMENT,
  `user_id` int(11) NOT NULL,
  `role_id` int(11) NOT NULL,
  `created_at` datetime NOT NULL DEFAULT current_timestamp(),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_role` (`user_id`,`role_id`),
  KEY `fk_user_role_role` (`role_id`),
  CONSTRAINT `fk_user_role_role` FOREIGN KEY (`role_id`) REFERENCES `tbl_role` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_user_role_user` FOREIGN KEY (`user_id`) REFERENCES `tbl_user` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=16 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------
-- Table structure for tbl_video_file_record
-- ----------------------------
DROP TABLE IF EXISTS `tbl_video_file_record`;
CREATE TABLE `tbl_video_file_record` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `original_name` varchar(255) NOT NULL,
  `stored_name` varchar(255) NOT NULL,
  `file_path` varchar(500) NOT NULL,
  `file_size` bigint(20) NOT NULL,
  `file_type` varchar(100) DEFAULT NULL,
  `description` varchar(500) DEFAULT NULL,
  `duration` varchar(20) DEFAULT NULL,
  `resolution` varchar(50) DEFAULT NULL,
  `upload_time` datetime NOT NULL DEFAULT current_timestamp(),
  PRIMARY KEY (`id`),
  KEY `idx_upload_time` (`upload_time`),
  KEY `idx_file_type` (`file_type`)
) ENGINE=InnoDB AUTO_INCREMENT=44 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_uca1400_ai_ci;

-- ----------------------------
-- Table structure for tbl_video_frame_record
-- ----------------------------
DROP TABLE IF EXISTS `tbl_video_frame_record`;
CREATE TABLE `tbl_video_frame_record` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `camera_id` varchar(64) NOT NULL,
  `frame_number` bigint(20) NOT NULL,
  `timestamp` bigint(20) NOT NULL,
  `datetime` datetime NOT NULL,
  `image_format` varchar(10) NOT NULL,
  `width` int(11) NOT NULL,
  `height` int(11) NOT NULL,
  `image_path` varchar(512) NOT NULL,
  `source_topic` varchar(256) NOT NULL,
  `image_size` bigint(20) DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT current_timestamp(),
  `remark` varchar(512) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_camera_timestamp` (`camera_id`,`timestamp`),
  KEY `idx_timestamp` (`timestamp`)
) ENGINE=InnoDB AUTO_INCREMENT=323641 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_uca1400_ai_ci;

-- ----------------------------
-- Table structure for tbl_video_process_record
-- ----------------------------
DROP TABLE IF EXISTS `tbl_video_process_record`;
CREATE TABLE `tbl_video_process_record` (
  `id` bigint(20) NOT NULL AUTO_INCREMENT,
  `video_file_id` bigint(20) NOT NULL,
  `original_name` varchar(255) NOT NULL,
  `stored_name` varchar(255) NOT NULL,
  `video_path` varchar(500) NOT NULL,
  `frame_count` int(11) DEFAULT NULL,
  `extracted_count` int(11) DEFAULT NULL,
  `fps` double DEFAULT NULL,
  `duration_seconds` double DEFAULT NULL,
  `video_width` int(11) DEFAULT NULL,
  `video_height` int(11) DEFAULT NULL,
  `codec_name` varchar(50) DEFAULT NULL,
  `bitrate` bigint(20) DEFAULT NULL,
  `output_directory` varchar(500) DEFAULT NULL,
  `compression_quality` int(11) DEFAULT NULL,
  `target_width` int(11) DEFAULT NULL,
  `target_height` int(11) DEFAULT NULL,
  `status` varchar(20) NOT NULL,
  `error_message` varchar(1000) DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT current_timestamp(),
  `updated_at` datetime DEFAULT NULL,
  `completed_at` datetime DEFAULT NULL,
  `frame_interval` int(11) DEFAULT NULL,
  `file_mtime` bigint(20) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_video_file_id` (`video_file_id`),
  KEY `idx_process_status` (`status`),
  KEY `idx_created_at` (`created_at`)
) ENGINE=InnoDB AUTO_INCREMENT=58 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_uca1400_ai_ci;

SET FOREIGN_KEY_CHECKS = 1;
