package fun.turou.icvanalysis.payload;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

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

    /** 数据源表名，为空时根据 dataType 自动推断 */
    private String sourceTable;

    /** 时间列名，为空时根据 dataType 自动推断 */
    private String timeColumn;

    /** 需要导出的字段列表 */
    @NotEmpty(message = "导出字段不能为空")
    private List<String> fields;

    /** 导出数据的起始时间 */
    @NotNull(message = "开始时间不能为空")
    private LocalDateTime startTime;

    /** 导出数据的结束时间 */
    @NotNull(message = "结束时间不能为空")
    private LocalDateTime endTime;

    /** 分批查询大小，默认 1000 */
    private Integer batchSize = 1000;
}