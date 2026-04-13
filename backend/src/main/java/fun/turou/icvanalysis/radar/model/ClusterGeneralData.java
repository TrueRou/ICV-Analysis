package fun.turou.icvanalysis.radar.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ClusterGeneralData {
    private int clusterId;
    private double distLong;
    private double distLat;
    private double vrelLong;
    private double vrelLat;
    private double rcs;
    private int dynProp;
}
