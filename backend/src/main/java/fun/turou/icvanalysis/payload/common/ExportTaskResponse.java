package fun.turou.icvanalysis.payload.common;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 导出任务响应
 */
@Data
public class ExportTaskResponse {
    /** 任务 ID */
    private Integer id;
    /** 创建者用户 ID */
    private Integer userId;
    /** 任务名称 */
    private String taskName;
    /** 数据类型（gnss / lidar / mmwave） */
    private String dataType;
    /** 数据集（gnss.data / lidar.scan / lidar.frame / lidar.point / mmwave.scan / mmwave.object） */
    private String dataset;
    /** 导出模式（summary / detail） */
    private String mode;
    /** 任务状态（PENDING / RUNNING / COMPLETED / FAILED） */
    private String status;
    /** 导出的字段列表 */
    private List<String> fields;
    /** 导出筛选条件 */
    private Map<String, Object> filters;
    /** 数据源表名 */
    private String sourceTable;
    /** 时间列名 */
    private String timeColumn;
    /** 数据起始时间 */
    private LocalDateTime startTime;
    /** 数据结束时间 */
    private LocalDateTime endTime;
    /** 导出文件名 */
    private String fileName;
    /** 文件下载地址 */
    private String downloadUrl;
    /** 失败时的错误信息 */
    private String errorMessage;
    /** 任务创建时间 */
    private LocalDateTime createdAt;
    /** 任务最后更新时间 */
    private LocalDateTime updatedAt;
    /** 任务完成时间 */
    private LocalDateTime finishedAt;
}