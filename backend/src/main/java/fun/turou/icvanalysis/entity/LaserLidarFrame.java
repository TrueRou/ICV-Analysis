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
 * 激光雷达帧实体。
 */
@Accessors(chain = true)
@Data(staticConstructor = "create")
@EqualsAndHashCode(callSuper = true)
@Table("tbl_laser_lidar_frame")
public class LaserLidarFrame extends Model<LaserLidarFrame> {

    @Serial
    private static final long serialVersionUID = 1L;

    @Id(keyType = KeyType.Auto)
    private Integer id;

    private Integer scanId;

    private Integer frameIndex;

    private Integer packetIndex;

    private Integer pointCount;

    private LocalDateTime packetUtcTime;

    private LocalDateTime pcapTimestamp;

    private Double azimuthStartDeg;

    private Double azimuthEndDeg;

    private LocalDateTime createdAt;
}
