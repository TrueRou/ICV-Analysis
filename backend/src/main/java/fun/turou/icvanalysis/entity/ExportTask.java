package fun.turou.icvanalysis.entity;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import java.time.LocalDateTime;
import com.mybatisflex.core.activerecord.Model;

import java.io.Serial;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

/**
 *  实体类。
 *
 * @author aaa
 * @since 2026-04-14
 */
@Accessors(chain = true)
@Data(staticConstructor = "create")
@EqualsAndHashCode(callSuper = true)
@Table("tbl_export_task")
public class ExportTask extends Model<ExportTask> {

    @Serial
    private static final long serialVersionUID = 1L;

    @Id(keyType = KeyType.Auto)
    private Integer id;

    private Integer userId;

    private String dataType;

    private String dataset;

    private String exportMode;

    private String taskName;

    private String status;

    private String sourceTable;

    private String timeColumn;

    private String requestedFields;

    private String filtersJson;

    private LocalDateTime startTime;

    private LocalDateTime endTime;

    private String fileName;

    private String filePath;

    private String errorMessage;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    private LocalDateTime finishedAt;

}
