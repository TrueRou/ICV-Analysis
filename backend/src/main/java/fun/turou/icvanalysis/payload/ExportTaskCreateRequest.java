package fun.turou.icvanalysis.payload;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 创建导出任务请求
 */
@Data
public class ExportTaskCreateRequest {
    /** 任务名称 */
    @NotBlank(message = "任务名称不能为空")
    private String taskName;

    /** 数据类型（gnss / lidar / mmwave） */
    @NotBlank(message = "数据类型不能为空")
    private String dataType;

    /** 数据集（gnss.data / lidar.scan / lidar.frame / lidar.point / mmwave.scan / mmwave.object） */
    private String dataset;

    /** 导出模式（summary / detail） */
    private String mode;

    /** 数据源表名，为空时根据 dataType 自动推断 */
    private String sourceTable;

    /** 时间列名，为空时根据 dataType 自动推断 */
    private String timeColumn;

    /** 需要导出的字段列表 */
    @NotEmpty(message = "导出字段不能为空")
    private List<String> fields;

    /** 导出数据的起始时间 */
    private LocalDateTime startTime;

    /** 导出数据的结束时间 */
    private LocalDateTime endTime;

    /** 结构化筛选条件，来自页面当前筛选 */
    private Map<String, Object> filters;

    /** 分批查询大小，默认 1000 */
    private Integer batchSize = 1000;
}