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

    private Integer measCounter;

    private Integer objectId;

    private Integer nofObjects;

    private Integer interfaceVersion;

    // General info (0x60B)
    private Double distLong;

    private Double distLat;

    private Double vrelLong;

    private Double vrelLat;

    private Double rcs;

    private Integer dynProp;

    // Quality info (0x60C)
    private Integer distLongRms;

    private Integer distLatRms;

    private Integer vrelLongRms;

    private Integer vrelLatRms;

    private Integer arelLongRms;

    private Integer arelLatRms;

    private Integer orientationRms;

    private Integer probOfExist;

    private Integer measState;

    // Extended info (0x60D)
    private Double arelLong;

    private Double arelLat;

    private Double orientationAngle;

    private Double objectLength;

    private Double objectWidth;

    private Integer objectClass;

    // Warning info (0x60E)
    private Integer collisionWarning;

    private LocalDateTime createdAt;
}
