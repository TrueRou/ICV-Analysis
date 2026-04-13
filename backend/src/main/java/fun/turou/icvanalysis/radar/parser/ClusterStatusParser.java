package fun.turou.icvanalysis.radar.parser;

import fun.turou.icvanalysis.radar.CanBitUtil;
import fun.turou.icvanalysis.radar.model.ClusterStatusData;

/**
 * Parser for Cluster_0_Status message (0x600).
 * <p>
 * Contains cluster list header: number of near/far clusters, measurement counter.
 */
public class ClusterStatusParser {

    public ClusterStatusData parse(byte[] data) {
        return ClusterStatusData.builder()
                .nofClustersNear(CanBitUtil.extractUnsigned(data, 0, 8))
                .nofClustersFar(CanBitUtil.extractUnsigned(data, 8, 8))
                .measCounter(CanBitUtil.extractUnsigned(data, 24, 16))
                .interfaceVersion(CanBitUtil.extractUnsigned(data, 36, 4))
                .build();
    }
}
