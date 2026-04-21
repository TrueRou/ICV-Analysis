-- 激光雷达表结构重构：简化为 parser_v3.py 数据模型
-- 旧数据不兼容，直接 DROP 重建

DROP TABLE IF EXISTS tbl_laser_lidar_point;
DROP TABLE IF EXISTS tbl_laser_lidar_frame;
DROP TABLE IF EXISTS tbl_laser_lidar_scan;

CREATE TABLE tbl_laser_lidar_scan (
    id               INT AUTO_INCREMENT PRIMARY KEY,
    capture_file     VARCHAR(255) NOT NULL,
    imported_frames  INT          NOT NULL DEFAULT 0,
    imported_points  INT          NOT NULL DEFAULT 0,
    downsample_ratio INT          NOT NULL DEFAULT 1,
    created_at       DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE tbl_laser_lidar_frame (
    id              INT AUTO_INCREMENT PRIMARY KEY,
    scan_id         INT    NOT NULL,
    frame_index     INT    NOT NULL,
    point_count     INT    NOT NULL DEFAULT 0,
    timestamp_start DOUBLE NULL,
    timestamp_end   DOUBLE NULL,
    CONSTRAINT fk_laser_frame_scan FOREIGN KEY (scan_id) REFERENCES tbl_laser_lidar_scan(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE INDEX idx_laser_frame_scan ON tbl_laser_lidar_frame(scan_id);

CREATE TABLE tbl_laser_lidar_point (
    id        INT AUTO_INCREMENT PRIMARY KEY,
    scan_id   INT    NOT NULL,
    frame_id  INT    NOT NULL,
    timestamp DOUBLE NOT NULL,
    x         DOUBLE NOT NULL,
    y         DOUBLE NOT NULL,
    z         DOUBLE NOT NULL,
    intensity INT    NOT NULL,
    CONSTRAINT fk_laser_point_scan  FOREIGN KEY (scan_id)  REFERENCES tbl_laser_lidar_scan(id)  ON DELETE CASCADE,
    CONSTRAINT fk_laser_point_frame FOREIGN KEY (frame_id) REFERENCES tbl_laser_lidar_frame(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE INDEX idx_laser_point_scan      ON tbl_laser_lidar_point(scan_id);
CREATE INDEX idx_laser_point_frame     ON tbl_laser_lidar_point(frame_id);
CREATE INDEX idx_laser_point_timestamp ON tbl_laser_lidar_point(timestamp);

CREATE TABLE tbl_laser_lidar_fusion_config (
    id                   INT AUTO_INCREMENT PRIMARY KEY,
    scan_id              INT          NULL,
    name                 VARCHAR(100) NOT NULL DEFAULT 'default',
    yaw_deg              DOUBLE       NOT NULL DEFAULT -222.0,
    pitch_deg            DOUBLE       NOT NULL DEFAULT 0.0,
    roll_deg             DOUBLE       NOT NULL DEFAULT 0.0,
    trans_x              DOUBLE       NOT NULL DEFAULT -0.03,
    trans_y              DOUBLE       NOT NULL DEFAULT 0.88,
    trans_z              DOUBLE       NOT NULL DEFAULT -0.18,
    camera_fx            DOUBLE       NOT NULL DEFAULT 2041.23,
    camera_fy            DOUBLE       NOT NULL DEFAULT 2038.77,
    camera_cx            DOUBLE       NOT NULL DEFAULT 997.69,
    camera_cy            DOUBLE       NOT NULL DEFAULT 544.68,
    dist_k1              DOUBLE       NOT NULL DEFAULT -0.529,
    dist_k2              DOUBLE       NOT NULL DEFAULT 0.375,
    dist_p1              DOUBLE       NOT NULL DEFAULT 0.0,
    dist_p2              DOUBLE       NOT NULL DEFAULT 0.0,
    dist_k3              DOUBLE       NOT NULL DEFAULT 0.0,
    point_size           INT          NOT NULL DEFAULT 2,
    min_intensity        INT          NOT NULL DEFAULT 10,
    min_distance         DOUBLE       NOT NULL DEFAULT 0.2,
    max_distance         DOUBLE       NOT NULL DEFAULT 500.0,
    filter_ground        TINYINT(1)   NOT NULL DEFAULT 0,
    ground_z_threshold   DOUBLE       NOT NULL DEFAULT -2.5,
    created_at           DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_fusion_config_scan FOREIGN KEY (scan_id) REFERENCES tbl_laser_lidar_scan(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
