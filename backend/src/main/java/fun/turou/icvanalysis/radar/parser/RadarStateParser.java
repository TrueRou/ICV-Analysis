package fun.turou.icvanalysis.radar.parser;

import fun.turou.icvanalysis.radar.CanBitUtil;
import fun.turou.icvanalysis.radar.model.RadarStateData;

/**
 * Parser for RadarState message (0x201).
 * <p>
 * Decodes radar configuration status including sensor ID, max distance,
 * power configuration, output type, error states, etc.
 */
public class RadarStateParser {

    public RadarStateData parse(byte[] data) {
        return RadarStateData.builder()
                .nvmReadStatus(CanBitUtil.extractUnsigned(data, 6, 1))
                .nvmWriteStatus(CanBitUtil.extractUnsigned(data, 7, 1))
                .voltageError(CanBitUtil.extractUnsigned(data, 17, 1))
                .temporaryError(CanBitUtil.extractUnsigned(data, 18, 1))
                .temperatureError(CanBitUtil.extractUnsigned(data, 19, 1))
                .interference(CanBitUtil.extractUnsigned(data, 20, 1))
                .persistentError(CanBitUtil.extractUnsigned(data, 21, 1))
                .maxDistanceCfg(CanBitUtil.extractUnsigned(data, 22, 10) * 2) // resolution: 2m
                .sensorId(CanBitUtil.extractUnsigned(data, 32, 3))
                .sortIndex(CanBitUtil.extractUnsigned(data, 36, 3))
                .radarPowerCfg(CanBitUtil.extractUnsigned(data, 39, 3))
                .ctrlRelayCfg(CanBitUtil.extractUnsigned(data, 41, 1))
                .outputTypeCfg(CanBitUtil.extractUnsigned(data, 42, 2))
                .sendQualityCfg(CanBitUtil.extractUnsigned(data, 44, 1))
                .sendExtInfoCfg(CanBitUtil.extractUnsigned(data, 45, 1))
                .motionRxState(CanBitUtil.extractUnsigned(data, 46, 2))
                .rcsThreshold(CanBitUtil.extractUnsigned(data, 58, 3))
                .build();
    }
}
