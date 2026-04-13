package fun.turou.icvanalysis.payload.radar;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RadarClusterResponse {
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
    private String dynPropDesc;
    private Integer pdh0;
    private Integer ambigState;
    private String ambigStateDesc;
    private Integer invalidState;
}
