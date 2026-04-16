package fun.turou.icvanalysis.entity;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import com.mybatisflex.core.activerecord.Model;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.time.LocalDateTime;

@Accessors(chain = true)
@Data(staticConstructor = "create")
@EqualsAndHashCode(callSuper = true)
@Table("tbl_video_process_record")
public class VideoProcessRecord extends Model<VideoProcessRecord> {
    @Serial
    private static final long serialVersionUID = 1L;

    @Id(keyType = KeyType.Auto)
    private Long id;
    private Long videoFileId;
    private String originalName;
    private String storedName;
    private String videoPath;
    private Integer frameCount;
    private Integer extractedCount;
    private Double fps;
    private Double durationSeconds;
    private Integer videoWidth;
    private Integer videoHeight;
    private String codecName;
    private Long bitrate;
    private String outputDirectory;
    private Integer compressionQuality;
    private Integer targetWidth;
    private Integer targetHeight;
    private String status;
    private String errorMessage;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime completedAt;

    public enum ProcessStatus {
        PENDING,        // 等待处理
        PROCESSING,     // 处理中
        COMPLETED,      // 完成
        FAILED,         // 失败
        CANCELLED       // 已取消
    }
}
