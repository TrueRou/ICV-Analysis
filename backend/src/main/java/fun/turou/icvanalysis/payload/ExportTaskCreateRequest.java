package fun.turou.icvanalysis.payload;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class ExportTaskCreateRequest {
    @NotBlank(message = "任务名称不能为空")
    private String taskName;

    @NotBlank(message = "数据类型不能为空")
    private String dataType;

    private String sourceTable;

    private String timeColumn;

    @NotEmpty(message = "导出字段不能为空")
    private List<String> fields;

    @NotNull(message = "开始时间不能为空")
    private LocalDateTime startTime;

    @NotNull(message = "结束时间不能为空")
    private LocalDateTime endTime;

    private Integer batchSize = 1000;
}