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

/**
 * 激光雷达点云明细实体。
 */
@Accessors(chain = true)
@Data(staticConstructor = "create")
@EqualsAndHashCode(callSuper = true)
@Table("tbl_lidar_point")
public class LidarPoint extends Model<LidarPoint> {

    @Serial
    private static final long serialVersionUID = 1L;

    @Id(keyType = KeyType.Auto)
    private Integer id;

    private String captureFile;

    private String sourceIp;

    private String destinationIp;

    private Integer packetIndex;

    private Integer blockIndex;

    private Integer channelIndex;

    private Integer returnIndex;

    private String echoMode;

    private Long deviceTimestampUs;

    private LocalDateTime packetUtcTime;

    private LocalDateTime pcapTimestamp;

    private Integer rawDistance;

    private Double distanceMeters;

    private Integer intensity;

    private Double relativeAzimuthDeg;

    private Double correctedAzimuthDeg;

    private Double verticalAngleDeg;

    private Double xMeters;

    private Double yMeters;

    private Double zMeters;

    private LocalDateTime createdAt;
}
