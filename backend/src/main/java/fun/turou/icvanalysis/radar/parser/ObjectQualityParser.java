package fun.turou.icvanalysis.radar.parser;

import fun.turou.icvanalysis.radar.CanBitUtil;
import fun.turou.icvanalysis.radar.model.ObjectQualityData;

/**
 * Parser for Object_2_Quality message (0x60C).
 * <p>
 * Contains quality info: RMS values, probability of existence, measurement state.
 * RMS values use same lookup table as Cluster quality (Table 49).
 */
public class ObjectQualityParser {

    public ObjectQualityData parse(byte[] data) {
        return ObjectQualityData.builder()
                .objectId(CanBitUtil.extractUnsigned(data, 0, 8))
                .distLongRms(CanBitUtil.extractUnsigned(data, 11, 5))
                .vrelLongRms(CanBitUtil.extractUnsigned(data, 17, 5))
                .distLatRms(CanBitUtil.extractUnsigned(data, 22, 5))
                .vrelLatRms(CanBitUtil.extractUnsigned(data, 28, 5))
                .arelLongRms(CanBitUtil.extractUnsigned(data, 33, 5))
                .arelLatRms(CanBitUtil.extractUnsigned(data, 38, 5))
                .orientationRms(CanBitUtil.extractUnsigned(data, 43, 5))
                .probOfExist(CanBitUtil.extractUnsigned(data, 24, 3))
                .measState(CanBitUtil.extractUnsigned(data, 48, 3))
                .build();
    }
}
