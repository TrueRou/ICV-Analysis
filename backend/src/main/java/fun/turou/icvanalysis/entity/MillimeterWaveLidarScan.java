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
 * 毫米波雷达扫描记录实体.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = false)
@Table("tbl_mm_wave_scan")
public class MillimeterWaveLidarScan extends Model<MillimeterWaveLidarScan> {

    @Id(keyType = KeyType.Generator, value = KeyGenerators.uuid)
    private String id;

    private String fileName;

    private Integer sensorId;

    private Integer totalFrames;

    private Integer objectsStored;

    private String status;

    private LocalDateTime createdAt;
}
