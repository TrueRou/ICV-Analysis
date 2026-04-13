package fun.turou.icvanalysis.entity;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import com.mybatisflex.core.activerecord.Model;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = false)
@Table("radar_cluster")
public class RadarCluster extends Model<RadarCluster> {

    @Id(keyType = KeyType.Generator, value = "pkUuid")
    private String id;

    private String sessionId;

    private LocalDateTime timestamp;

    private Integer measCounter;

    private Integer clusterId;

    private Integer nofClustersNear;

    private Integer nofClustersFar;

    private Double distLong;

    private Double distLat;

    private Double vrelLong;

    private Double vrelLat;

    private Double rcs;

    private Integer dynProp;

    // Quality info (0x702)
    private Integer distLongRms;

    private Integer distLatRms;

    private Integer vrelLongRms;

    private Integer vrelLatRms;

    private Integer pdh0;

    private Integer ambigState;

    private Integer invalidState;

    private LocalDateTime createdAt;
}
