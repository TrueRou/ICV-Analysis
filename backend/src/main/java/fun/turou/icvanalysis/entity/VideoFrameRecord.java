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
@Table("tbl_video_frame_record")
public class VideoFrameRecord extends Model<VideoFrameRecord> {
    @Serial
    private static final long serialVersionUID = 1L;

    @Id(keyType = KeyType.Auto)
    private Long id;
    private String cameraId;
    private Long frameNumber;
    private Long timestamp;
    private LocalDateTime datetime;
    private String imageFormat;
    private Integer width;
    private Integer height;
    private String imagePath;
    private String sourceTopic;
    private Long imageSize;
    private LocalDateTime createdAt;
    private String remark;
}
