package fun.turou.icvanalysis.entity;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import com.mybatisflex.core.activerecord.Model;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

import java.io.Serial;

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

    private Integer packetIndex;

    private Integer blockIndex;

    private Integer channelIndex;

    private Integer returnIndex;

    private Long deviceTimestampUs;

    private Double channelFiringOffsetUs;

    private Long realTimestampUs;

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
}
