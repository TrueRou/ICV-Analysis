package fun.turou.icvanalysis.entity;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import java.time.LocalDateTime;
import com.mybatisflex.core.activerecord.Model;

import java.io.Serial;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

/**
 *  实体类。
 *
 * @author turou
 * @since 2026-04-23
 */
@Accessors(chain = true)
@Data(staticConstructor = "create")
@EqualsAndHashCode(callSuper = true)
@Table("tbl_mm_wave_scan")
public class MmWaveScan extends Model<MmWaveScan> {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键ID
     */
    @Id(keyType = KeyType.Auto)
    private Integer id;

    /**
     * 导入文件名
     */
    private String fileName;

    /**
     * 传感器编号
     */
    private Integer sensorId;

    /**
     * 解析的CAN帧总数
     */
    private Integer totalFrames;

    /**
     * 入库的目标对象数
     */
    private Integer objectsStored;

    /**
     * 处理状态（processing/processed）
     */
    private String status;

    /**
     * 创建时间
     */
    private LocalDateTime createdAt;

}
