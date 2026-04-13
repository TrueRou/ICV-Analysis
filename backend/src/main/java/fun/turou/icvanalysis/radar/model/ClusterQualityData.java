package fun.turou.icvanalysis.radar.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ClusterQualityData {
    private int clusterId;
    private int distLongRms;
    private int distLatRms;
    private int vrelLongRms;
    private int vrelLatRms;
    private int pdh0;
    private int ambigState;
    private int invalidState;
}
