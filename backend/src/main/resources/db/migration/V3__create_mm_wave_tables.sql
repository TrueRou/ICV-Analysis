-- 毫米波雷达扫描记录表
CREATE TABLE IF NOT EXISTS `tbl_mm_wave_scan` (
    `id` INT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `file_name` VARCHAR(255) COMMENT '导入文件名',
    `sensor_id` INT COMMENT '传感器编号',
    `total_frames` INT COMMENT '解析的CAN帧总数',
    `objects_stored` INT COMMENT '入库的目标对象数',
    `status` VARCHAR(20) COMMENT '处理状态（processing/processed）',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    INDEX `idx_file_name` (`file_name`),
    INDEX `idx_created_at` (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='毫米波雷达扫描记录表';

-- 毫米波雷达目标对象表
CREATE TABLE IF NOT EXISTS `tbl_mm_wave_object` (
    `id` INT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `scan_id` INT NOT NULL COMMENT '所属扫描记录ID',
    `timestamp` DATETIME(6) COMMENT '时间戳',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',

    -- Object_0_Status (0x60A)
    `meas_counter` INT COMMENT '测量周期计数器',
    `nof_objects` INT COMMENT '当前周期目标数量',
    `interface_version` INT COMMENT '接口版本',

    -- Object_1_General (0x60B)
    `object_id` INT COMMENT '雷达分配的目标ID',
    `dist_long` DOUBLE COMMENT '纵向距离(m)，res=0.2，offset=-500',
    `dist_lat` DOUBLE COMMENT '横向距离(m)，res=0.2，offset=-204.6',
    `vrel_long` DOUBLE COMMENT '纵向相对速度(m/s)，res=0.25，offset=-128',
    `vrel_lat` DOUBLE COMMENT '横向相对速度(m/s)，res=0.25，offset=-64',
    `rcs` DOUBLE COMMENT '雷达截面积(dBm²)，res=0.5，offset=-64',
    `dyn_prop` INT COMMENT '动态属性（运动/静止等）',

    -- Object_2_Quality (0x60C)
    `dist_long_rms` INT COMMENT '纵向距离RMS',
    `dist_lat_rms` INT COMMENT '横向距离RMS',
    `vrel_long_rms` INT COMMENT '纵向速度RMS',
    `vrel_lat_rms` INT COMMENT '横向速度RMS',
    `arel_long_rms` INT COMMENT '纵向加速度RMS',
    `arel_lat_rms` INT COMMENT '横向加速度RMS',
    `orientation_rms` INT COMMENT '方向角RMS',
    `prob_of_exist` INT COMMENT '存在概率',
    `meas_state` INT COMMENT '测量状态',

    -- Object_3_Extended (0x60D)
    `arel_long` DOUBLE COMMENT '纵向加速度(m/s²)，res=0.01，offset=-10',
    `arel_lat` DOUBLE COMMENT '横向加速度(m/s²)，res=0.01，offset=-2.5',
    `orientation_angle` DOUBLE COMMENT '方向角(°)，res=0.4，offset=-180',
    `object_length` DOUBLE COMMENT '目标长度(m)，res=0.2',
    `object_width` DOUBLE COMMENT '目标宽度(m)，res=0.2',
    `object_class` INT COMMENT '目标分类',

    -- Object_4_Warning (0x60E)
    `collision_warning` INT COMMENT '碰撞预警',

    PRIMARY KEY (`id`),
    INDEX `idx_scan_id` (`scan_id`),
    INDEX `idx_timestamp` (`timestamp`),
    INDEX `idx_meas_counter` (`meas_counter`),
    INDEX `idx_created_at` (`created_at`),
    CONSTRAINT `fk_mm_wave_object_scan` FOREIGN KEY (`scan_id`) REFERENCES `tbl_mm_wave_scan` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='毫米波雷达目标对象表';
