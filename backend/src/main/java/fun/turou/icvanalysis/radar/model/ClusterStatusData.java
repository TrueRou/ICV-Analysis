package fun.turou.icvanalysis.radar.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ClusterStatusData {
    private int nofClustersNear;
    private int nofClustersFar;
    private int measCounter;
    private int interfaceVersion;
}
