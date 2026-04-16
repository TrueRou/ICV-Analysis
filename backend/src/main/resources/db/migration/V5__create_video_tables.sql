-- V5__create_video_tables.sql

CREATE TABLE `tbl_video_file_record` (
    `id` BIGINT AUTO_INCREMENT PRIMARY KEY,
    `original_name` VARCHAR(255) NOT NULL,
    `stored_name` VARCHAR(255) NOT NULL,
    `file_path` VARCHAR(500) NOT NULL,
    `file_size` BIGINT NOT NULL,
    `file_type` VARCHAR(100),
    `description` VARCHAR(500),
    `duration` VARCHAR(20),
    `resolution` VARCHAR(50),
    `upload_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX `idx_upload_time` (`upload_time`),
    INDEX `idx_file_type` (`file_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `tbl_video_frame_record` (
    `id` BIGINT AUTO_INCREMENT PRIMARY KEY,
    `camera_id` VARCHAR(64) NOT NULL,
    `frame_number` BIGINT NOT NULL,
    `timestamp` BIGINT NOT NULL,
    `datetime` DATETIME NOT NULL,
    `image_format` VARCHAR(10) NOT NULL,
    `width` INT NOT NULL,
    `height` INT NOT NULL,
    `image_path` VARCHAR(512) NOT NULL,
    `source_topic` VARCHAR(256) NOT NULL,
    `image_size` BIGINT,
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `remark` VARCHAR(512),
    INDEX `idx_camera_timestamp` (`camera_id`, `timestamp`),
    INDEX `idx_timestamp` (`timestamp`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `tbl_video_process_record` (
    `id` BIGINT AUTO_INCREMENT PRIMARY KEY,
    `video_file_id` BIGINT NOT NULL,
    `original_name` VARCHAR(255) NOT NULL,
    `stored_name` VARCHAR(255) NOT NULL,
    `video_path` VARCHAR(500) NOT NULL,
    `frame_count` INT,
    `extracted_count` INT,
    `fps` DOUBLE,
    `duration_seconds` DOUBLE,
    `video_width` INT,
    `video_height` INT,
    `codec_name` VARCHAR(50),
    `bitrate` BIGINT,
    `output_directory` VARCHAR(500),
    `compression_quality` INT,
    `target_width` INT,
    `target_height` INT,
    `status` VARCHAR(20) NOT NULL,
    `error_message` VARCHAR(1000),
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    `completed_at` DATETIME,
    INDEX `idx_video_file_id` (`video_file_id`),
    INDEX `idx_process_status` (`status`),
    INDEX `idx_created_at` (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
