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
@Table("tbl_laser_lidar_fusion_config")
public class LaserLidarFusionConfig extends Model<LaserLidarFusionConfig> {

    @Serial
    private static final long serialVersionUID = 1L;

    @Id(keyType = KeyType.Auto)
    private Integer id;

    private Integer scanId;

    private String name;

    private Double yawDeg;

    private Double pitchDeg;

    private Double rollDeg;

    private Double transX;

    private Double transY;

    private Double transZ;

    private Double cameraFx;

    private Double cameraFy;

    private Double cameraCx;

    private Double cameraCy;

    private Double distK1;

    private Double distK2;

    private Double distP1;

    private Double distP2;

    private Double distK3;

    private Integer pointSize;

    private Integer minIntensity;

    private Double minDistance;

    private Double maxDistance;

    private Boolean filterGround;

    private Double groundZThreshold;

    private LocalDateTime createdAt;
}
