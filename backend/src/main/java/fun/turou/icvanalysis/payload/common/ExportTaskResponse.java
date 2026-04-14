package fun.turou.icvanalysis.payload.common;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class ExportTaskResponse {
    private Integer id;
    private Integer userId;
    private String taskName;
    private String dataType;
    private String status;
    private List<String> fields;
    private String sourceTable;
    private String timeColumn;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private String fileName;
    private String downloadUrl;
    private String errorMessage;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime finishedAt;
}