package fun.turou.icvanalysis.entity.table;

import com.mybatisflex.core.query.QueryColumn;
import com.mybatisflex.core.table.TableDef;

import java.io.Serial;

/**
 *  表定义层。
 *
 * @author turou
 * @since 2026-04-23
 */
public class MmWaveScanTableDef extends TableDef {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 
     */
    public static final MmWaveScanTableDef MM_WAVE_SCAN = new MmWaveScanTableDef();

    /**
     * 主键ID
     */
    public final QueryColumn ID = new QueryColumn(this, "id");

    /**
     * 处理状态（processing/processed）
     */
    public final QueryColumn STATUS = new QueryColumn(this, "status");

    /**
     * 导入文件名
     */
    public final QueryColumn FILE_NAME = new QueryColumn(this, "file_name");

    /**
     * 传感器编号
     */
    public final QueryColumn SENSOR_ID = new QueryColumn(this, "sensor_id");

    /**
     * 创建时间
     */
    public final QueryColumn CREATED_AT = new QueryColumn(this, "created_at");

    /**
     * 解析的CAN帧总数
     */
    public final QueryColumn TOTAL_FRAMES = new QueryColumn(this, "total_frames");

    /**
     * 入库的目标对象数
     */
    public final QueryColumn OBJECTS_STORED = new QueryColumn(this, "objects_stored");

    /**
     * 所有字段。
     */
    public final QueryColumn ALL_COLUMNS = new QueryColumn(this, "*");

    /**
     * 默认字段，不包含逻辑删除或者 large 等字段。
     */
    public final QueryColumn[] DEFAULT_COLUMNS = new QueryColumn[]{ID, FILE_NAME, SENSOR_ID, TOTAL_FRAMES, OBJECTS_STORED, STATUS, CREATED_AT};

    public MmWaveScanTableDef() {
        super("", "tbl_mm_wave_scan");
    }

    private MmWaveScanTableDef(String schema, String name, String alisa) {
        super(schema, name, alisa);
    }

    public MmWaveScanTableDef as(String alias) {
        String key = getNameWithSchema() + "." + alias;
        return getCache(key, k -> new MmWaveScanTableDef("", "tbl_mm_wave_scan", alias));
    }

}
