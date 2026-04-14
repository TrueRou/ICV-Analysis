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
 * 激光雷达导入批次实体。
 */
@Accessors(chain = true)
@Data(staticConstructor = "create")
@EqualsAndHashCode(callSuper = true)
@Table("tbl_laser_lidar_scan")
public class LaserLidarScan extends Model<LaserLidarScan> {

    @Serial
    private static final long serialVersionUID = 1L;

    @Id(keyType = KeyType.Auto)
    private Integer id;

    private String captureFile;

    private Integer motorRpm;

    private String echoMode;

    private Double horizontalCorrectionA1Deg;

    private Double horizontalCorrectionA2Deg;

    private Double horizontalCorrectionA3Deg;

    private Double horizontalCorrectionA4Deg;

    private Integer importedPackets;

    private Integer importedPoints;

    private Integer importedFrames;

    private Integer observedDifopPackets;

    private LocalDateTime startedAt;

    private LocalDateTime endedAt;

    private LocalDateTime createdAt;
}
