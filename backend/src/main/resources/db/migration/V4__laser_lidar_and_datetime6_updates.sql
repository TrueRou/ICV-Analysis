-- ============================================================
-- V4: 激光雷达表重建 + 全局 DATETIME(6) 升级
-- ============================================================

-- 1. DROP 激光雷达旧表（有外键依赖，按顺序删除）
DROP TABLE IF EXISTS `tbl_laser_lidar_point`;
DROP TABLE IF EXISTS `tbl_laser_lidar_frame`;
DROP TABLE IF EXISTS `tbl_laser_lidar_scan`;

-- 2. 重建 tbl_laser_lidar_scan
CREATE TABLE `tbl_laser_lidar_scan` (
    `id`                            INT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `capture_file`                  VARCHAR(255) COMMENT '抓包文件名',
    `motor_rpm`                     INT COMMENT '电机转速',
    `echo_mode`                     VARCHAR(20) COMMENT '回波模式',
    `horizontal_correction_a1_deg`  DOUBLE COMMENT '水平校正A1(°)',
    `horizontal_correction_a2_deg`  DOUBLE COMMENT '水平校正A2(°)',
    `horizontal_correction_a3_deg`  DOUBLE COMMENT '水平校正A3(°)',
    `horizontal_correction_a4_deg`  DOUBLE COMMENT '水平校正A4(°)',
    `imported_packets`              INT COMMENT '导入的数据包数',
    `imported_points`               INT COMMENT '导入的点数',
    `imported_frames`               INT COMMENT '导入的帧数',
    `observed_difop_packets`        INT COMMENT '观测到的DIFOP包数',
    `started_at`                    DATETIME(6) COMMENT '扫描开始时间',
    `ended_at`                      DATETIME(6) COMMENT '扫描结束时间',
    `created_at`                    DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '创建时间',
    PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='激光雷达扫描记录表';

-- 3. 重建 tbl_laser_lidar_frame（移除 packet_utc_time, created_at）
CREATE TABLE `tbl_laser_lidar_frame` (
    `id`                INT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `scan_id`           INT NOT NULL COMMENT '所属扫描记录ID',
    `frame_index`       INT COMMENT '帧索引',
    `packet_index`      INT COMMENT '数据包索引',
    `point_count`       INT COMMENT '点数',
    `pcap_timestamp`    DATETIME(6) COMMENT 'PCAP抓包时间戳',
    `azimuth_start_deg` DOUBLE COMMENT '方位角起始(°)',
    `azimuth_end_deg`   DOUBLE COMMENT '方位角结束(°)',
    PRIMARY KEY (`id`),
    INDEX `idx_scan_id` (`scan_id`),
    CONSTRAINT `fk_laser_frame_scan` FOREIGN KEY (`scan_id`) REFERENCES `tbl_laser_lidar_scan` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='激光雷达帧表';

-- 4. 重建 tbl_laser_lidar_point
--    移除: capture_file, source_ip, destination_ip, echo_mode, pcap_timestamp,
--          packet_utc_time, firing_time_utc, created_at
--    新增: real_timestamp_us
CREATE TABLE `tbl_laser_lidar_point` (
    `id`                        INT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `scan_id`                   INT NOT NULL COMMENT '所属扫描记录ID',
    `frame_id`                  INT NOT NULL COMMENT '所属帧ID',
    `packet_index`              INT COMMENT '数据包索引',
    `block_index`               INT COMMENT '数据块索引',
    `channel_index`             INT COMMENT '通道索引',
    `return_index`              INT COMMENT '回波索引',
    `device_timestamp_us`       BIGINT COMMENT '设备时间戳(μs)',
    `channel_firing_offset_us`  DOUBLE COMMENT '通道发射偏移(μs)',
    `real_timestamp_us`         BIGINT COMMENT '真实时间戳(μs)，由帧pcap_timestamp偏移计算',
    `raw_distance`              INT COMMENT '原始距离值',
    `distance_meters`           DOUBLE COMMENT '距离(m)',
    `intensity`                 INT COMMENT '反射强度',
    `relative_azimuth_deg`      DOUBLE COMMENT '相对方位角(°)',
    `horizontal_correction_deg` DOUBLE COMMENT '水平校正(°)',
    `corrected_azimuth_deg`     DOUBLE COMMENT '校正后方位角(°)',
    `vertical_angle_deg`        DOUBLE COMMENT '垂直角(°)',
    `x_meters`                  DOUBLE COMMENT 'X坐标(m)',
    `y_meters`                  DOUBLE COMMENT 'Y坐标(m)',
    `z_meters`                  DOUBLE COMMENT 'Z坐标(m)',
    PRIMARY KEY (`id`),
    INDEX `idx_scan_id` (`scan_id`),
    INDEX `idx_frame_id` (`frame_id`),
    INDEX `idx_real_timestamp` (`real_timestamp_us`),
    CONSTRAINT `fk_laser_point_scan` FOREIGN KEY (`scan_id`) REFERENCES `tbl_laser_lidar_scan` (`id`),
    CONSTRAINT `fk_laser_point_frame` FOREIGN KEY (`frame_id`) REFERENCES `tbl_laser_lidar_frame` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='激光雷达点云明细表';

-- 5. 毫米波雷达表 DATETIME → DATETIME(6)
ALTER TABLE `tbl_mm_wave_scan` MODIFY `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '创建时间';
ALTER TABLE `tbl_mm_wave_object` MODIFY `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '创建时间';

-- 6. GNSS表 DATETIME → DATETIME(6)
ALTER TABLE `tbl_gnss_data` MODIFY `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '创建时间';
