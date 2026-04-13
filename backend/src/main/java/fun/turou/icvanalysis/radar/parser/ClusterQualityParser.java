package fun.turou.icvanalysis.radar.parser;

import fun.turou.icvanalysis.radar.CanBitUtil;
import fun.turou.icvanalysis.radar.model.ClusterQualityData;

/**
 * Parser for Cluster_2_Quality message (0x702).
 * <p>
 * Contains quality info: RMS values, false alarm probability, ambiguity and validity states.
 * Bit layout per ARS408 technical documentation Table 38.
 */
public class ClusterQualityParser {

    /**
     * RMS lookup table for Cluster_DistLong_rms, Cluster_DistLat_rms,
     * Cluster_VrelLong_rms, Cluster_VrelLat_rms (Table 40).
     */
    public static final double[] RMS_LOOKUP = {
            0.005, 0.006, 0.008, 0.011, 0.014, 0.018, 0.023, 0.029,
            0.038, 0.049, 0.063, 0.081, 0.105, 0.135, 0.174, 0.224,
            0.288, 0.371, 0.478, 0.616, 0.794, 1.023, 1.317, 1.697,
            2.187, 2.817, 3.630, 4.676, 6.025, 7.762, 10.000,
            Double.NaN // 0x1F = invalid
    };

    public ClusterQualityData parse(byte[] data) {
        return ClusterQualityData.builder()
                .clusterId(CanBitUtil.extractUnsigned(data, 0, 8))
                .distLongRms(CanBitUtil.extractUnsigned(data, 11, 5))
                .vrelLongRms(CanBitUtil.extractUnsigned(data, 17, 5))
                .distLatRms(CanBitUtil.extractUnsigned(data, 22, 5))
                .pdh0(CanBitUtil.extractUnsigned(data, 24, 3))
                .vrelLatRms(CanBitUtil.extractUnsigned(data, 28, 5))
                .ambigState(CanBitUtil.extractUnsigned(data, 32, 3))
                .invalidState(CanBitUtil.extractUnsigned(data, 35, 5))
                .build();
    }

    /**
     * Resolve RMS index to actual physical value.
     */
    public static double resolveRms(int index) {
        if (index < 0 || index >= RMS_LOOKUP.length) {
            return Double.NaN;
        }
        return RMS_LOOKUP[index];
    }
}
