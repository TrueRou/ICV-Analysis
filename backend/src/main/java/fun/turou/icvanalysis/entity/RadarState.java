package fun.turou.icvanalysis.entity;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import com.mybatisflex.core.activerecord.Model;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = false)
@Table("radar_state")
public class RadarState extends Model<RadarState> {

    @Id(keyType = KeyType.Generator, value = "pkUuid")
    private String id;

    private String sessionId;

    private LocalDateTime timestamp;

    private Integer sensorId;

    private Integer maxDistanceCfg;

    private Integer radarPowerCfg;

    private Integer outputTypeCfg;

    private Integer sortIndex;

    private Integer ctrlRelayCfg;

    private Integer sendQualityCfg;

    private Integer sendExtInfoCfg;

    private Integer motionRxState;

    private Integer rcsThreshold;

    private Integer nvmReadStatus;

    private Integer nvmWriteStatus;

    private Integer voltageError;

    private Integer temporaryError;

    private Integer temperatureError;

    private Integer interference;

    private Integer persistentError;

    private LocalDateTime createdAt;
}
