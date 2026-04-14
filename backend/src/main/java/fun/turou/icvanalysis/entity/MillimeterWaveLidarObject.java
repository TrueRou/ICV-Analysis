package fun.turou.icvanalysis.entity;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import com.mybatisflex.core.activerecord.Model;
import com.mybatisflex.core.keygen.KeyGenerators;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 毫米波激光雷达目标实体.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = false)
@Table("tbl_mm_wave_object")
public class MillimeterWaveLidarObject extends Model<MillimeterWaveLidarObject> {

    @Id(keyType = KeyType.Generator, value = KeyGenerators.uuid)
    private String id;

    private String sessionId;

    private LocalDateTime timestamp;

    private LocalDateTime createdAt;

    //Object_0_Status状态 (0x60A)
    private Integer measCounter;

    private Integer nofObjects;

    private Integer interfaceVersion;

    // Object_1_General一般 (0x60B)
    private Integer objectId;

    private Double distLong;

    private Double distLat;

    private Double vrelLong;

    private Double vrelLat;

    private Double rcs;

    private Integer dynProp;

    // Object_2_Quality质量 (0x60C)
    // private Integer objectId;（Object_1_General中已定义）
    private Integer distLongRms;

    private Integer distLatRms;

    private Integer vrelLongRms;

    private Integer vrelLatRms;

    private Integer arelLongRms;

    private Integer arelLatRms;

    private Integer orientationRms;

    private Integer probOfExist;

    private Integer measState;

    // Object_3_ExtendedInfo (0x60D)
    // private Integer objectId;（Object_1_General中已定义）
    private Double arelLong;

    private Double arelLat;

    private Double orientationAngle;

    private Double objectLength;

    private Double objectWidth;

    private Integer objectClass;

    // Object_4_WarningInfo (0x60E)
    // private Integer objectId;（Object_1_General中已定义）
    private Integer collisionWarning;

}
