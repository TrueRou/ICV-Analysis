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
@Table("tbl_laser_lidar_point")
public class LaserLidarPoint extends Model<LaserLidarPoint> {

    @Serial
    private static final long serialVersionUID = 1L;

    @Id(keyType = KeyType.Auto)
    private Integer id;

    private Integer scanId;

    private Integer frameId;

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

    private LocalDateTime firingTimeUtc;

    private Double channelFiringOffsetUs;

    private Integer rawDistance;

    private Double distanceMeters;

    private Integer intensity;

    private Double relativeAzimuthDeg;

    private Double horizontalCorrectionDeg;

    private Double correctedAzimuthDeg;

    private Double verticalAngleDeg;

    private Double xMeters;

    private Double yMeters;

    private Double zMeters;

    private LocalDateTime createdAt;
}
