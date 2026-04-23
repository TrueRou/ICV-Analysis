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
 * @author turou
 * @since 2026-04-23
 */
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

    private Integer frameInterval;

    private Long fileMtime;

}
