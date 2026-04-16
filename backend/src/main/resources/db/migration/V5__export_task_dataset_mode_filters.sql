ALTER TABLE `tbl_export_task`
    ADD COLUMN `dataset` VARCHAR(64) NULL COMMENT '导出数据集标识，如 gnss.data / lidar.scan / mmwave.object' AFTER `data_type`,
    ADD COLUMN `export_mode` VARCHAR(16) NULL COMMENT '导出模式：summary / detail' AFTER `dataset`,
    ADD COLUMN `filters_json` TEXT NULL COMMENT '结构化筛选条件 JSON' AFTER `requested_fields`;

UPDATE `tbl_export_task`
SET `dataset` = CASE `data_type`
    WHEN 'gnss' THEN 'gnss.data'
    WHEN 'lidar' THEN 'lidar.scan'
    WHEN 'mmwave' THEN 'mmwave.object'
    ELSE NULL
END
WHERE `dataset` IS NULL;

UPDATE `tbl_export_task`
SET `export_mode` = 'summary'
WHERE `export_mode` IS NULL OR `export_mode` = '';

UPDATE `tbl_export_task`
SET `filters_json` = '{}'
WHERE `filters_json` IS NULL OR TRIM(`filters_json`) = '';
