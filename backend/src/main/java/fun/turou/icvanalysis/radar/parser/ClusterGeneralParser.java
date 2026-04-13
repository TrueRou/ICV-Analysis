package fun.turou.icvanalysis.radar.parser;

import fun.turou.icvanalysis.radar.CanBitUtil;
import fun.turou.icvanalysis.radar.model.ClusterGeneralData;

/**
 * Parser for Cluster_1_General message (0x701).
 * <p>
 * Contains cluster position, velocity, RCS, and dynamic property.
 * Bit layout per ARS408 technical documentation Table 36.
 */
public class ClusterGeneralParser {

    public ClusterGeneralData parse(byte[] data) {
        int clusterId = CanBitUtil.extractUnsigned(data, 0, 8);

        // Cluster_DistLong: start bit 19, length 13, resolution 0.2, offset -500
        double distLong = CanBitUtil.extractPhysical(data, 19, 13, 0.2, -500.0);

        // Cluster_DistLat: start bit 24, length 10, resolution 0.2, offset -102.3
        double distLat = CanBitUtil.extractPhysical(data, 24, 10, 0.2, -102.3);

        // Cluster_VrelLong: start bit 46, length 10, resolution 0.25, offset -128.0
        double vrelLong = CanBitUtil.extractPhysical(data, 46, 10, 0.25, -128.0);

        // Cluster_DynProp: start bit 48, length 3
        int dynProp = CanBitUtil.extractUnsigned(data, 48, 3);

        // Cluster_VrelLat: start bit 53, length 9, resolution 0.25, offset -64.0
        double vrelLat = CanBitUtil.extractPhysical(data, 53, 9, 0.25, -64.0);

        // Cluster_RCS: start bit 56, length 8, resolution 0.5, offset -64.0
        double rcs = CanBitUtil.extractPhysical(data, 56, 8, 0.5, -64.0);

        return ClusterGeneralData.builder()
                .clusterId(clusterId)
                .distLong(distLong)
                .distLat(distLat)
                .vrelLong(vrelLong)
                .vrelLat(vrelLat)
                .rcs(rcs)
                .dynProp(dynProp)
                .build();
    }
}
