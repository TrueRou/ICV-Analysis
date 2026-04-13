package fun.turou.icvanalysis.radar.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RadarStateData {
    private int sensorId;
    private int maxDistanceCfg;
    private int radarPowerCfg;
    private int outputTypeCfg;
    private int sortIndex;
    private int ctrlRelayCfg;
    private int sendQualityCfg;
    private int sendExtInfoCfg;
    private int motionRxState;
    private int rcsThreshold;
    private int nvmReadStatus;
    private int nvmWriteStatus;
    private int voltageError;
    private int temporaryError;
    private int temperatureError;
    private int interference;
    private int persistentError;
}
