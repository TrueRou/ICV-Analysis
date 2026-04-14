-- GNSS数据表 - 存储$GPCHC协议解析后的数据
-- 对应数据说明中的26个字段

CREATE TABLE IF NOT EXISTS `tbl_gnss_data` (
    `id` INT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `timestamp` DATETIME(6) NOT NULL COMMENT '时间戳',
    `header` VARCHAR(20) NOT NULL COMMENT '报文头 - $GPCHC',
    `gps_week` INT COMMENT 'GPS周 - 自1980-1-6至当前的星期数',
    `gps_time` DECIMAL(12, 3) COMMENT 'GPS时间 - 自本周日00:00:00至当前的秒数',
    `heading` DECIMAL(8, 2) COMMENT '航向角 - 0至359.99度，北偏东顺时针为正',
    `pitch` DECIMAL(8, 2) COMMENT '俯仰角 - (-90至90度)，车头上扬为正',
    `roll` DECIMAL(8, 2) COMMENT '横滚角 - (-180至180度)，车身右侧为正',
    `gyro_x` DECIMAL(10, 4) COMMENT '陀螺X轴',
    `gyro_y` DECIMAL(10, 4) COMMENT '陀螺Y轴',
    `gyro_z` DECIMAL(10, 4) COMMENT '陀螺Z轴',
    `acc_x` DECIMAL(12, 6) COMMENT '加速度X轴',
    `acc_y` DECIMAL(12, 6) COMMENT '加速度Y轴',
    `acc_z` DECIMAL(12, 6) COMMENT '加速度Z轴',
    `latitude` DECIMAL(12, 8) COMMENT '纬度 - (-90°至90°)',
    `longitude` DECIMAL(13, 8) COMMENT '经度 - (-180°至180°)',
    `altitude` DECIMAL(10, 2) COMMENT '高度 - 单位：米',
    `ve` DECIMAL(10, 4) COMMENT '东向速度 - 单位：米/秒',
    `vn` DECIMAL(10, 4) COMMENT '北向速度 - 单位：米/秒',
    `vu` DECIMAL(10, 4) COMMENT '天向速度 - 单位：米/秒',
    `v` DECIMAL(10, 4) COMMENT '车辆速度',
    `nsv1` INT COMMENT '主天线卫星数',
    `nsv2` INT COMMENT '副天线卫星数',
    `status` INT COMMENT '系统/卫星状态',
    `age` INT COMMENT '差分延时',
    `warning` INT COMMENT '预留/警告',
    `cs` VARCHAR(10) COMMENT '校验',
    `crlf` VARCHAR(10) COMMENT '固定包尾',
    `raw_data` TEXT COMMENT '原始数据行',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    INDEX `idx_timestamp` (`timestamp`),
    INDEX `idx_gps_time` (`gps_week`, `gps_time`),
    INDEX `idx_location` (`latitude`, `longitude`),
    INDEX `idx_created_at` (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='GNSS数据表 - $GPCHC协议';

-- 添加唯一索引，防止重复数据（基于时间戳、GPS周和GPS时间）
ALTER TABLE `tbl_gnss_data` ADD UNIQUE INDEX `uk_timestamp_gps` (`timestamp`, `gps_week`, `gps_time`);
