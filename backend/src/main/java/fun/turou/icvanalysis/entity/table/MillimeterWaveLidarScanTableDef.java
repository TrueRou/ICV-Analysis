package fun.turou.icvanalysis.entity.table;

import com.mybatisflex.core.query.QueryColumn;
import com.mybatisflex.core.table.TableDef;

import java.io.Serial;

/**
 * 毫米波雷达扫描记录表定义层。
 *
 * @author turou
 * @since 2026-04-15
 */
public class MillimeterWaveLidarScanTableDef extends TableDef {

    @Serial
    private static final long serialVersionUID = 1L;

    public static final MillimeterWaveLidarScanTableDef MM_WAVE_SCAN = new MillimeterWaveLidarScanTableDef();

    public final QueryColumn ID = new QueryColumn(this, "id");
    public final QueryColumn FILE_NAME = new QueryColumn(this, "file_name");
    public final QueryColumn SENSOR_ID = new QueryColumn(this, "sensor_id");
    public final QueryColumn TOTAL_FRAMES = new QueryColumn(this, "total_frames");
    public final QueryColumn OBJECTS_STORED = new QueryColumn(this, "objects_stored");
    public final QueryColumn STATUS = new QueryColumn(this, "status");
    public final QueryColumn CREATED_AT = new QueryColumn(this, "created_at");

    public final QueryColumn ALL_COLUMNS = new QueryColumn(this, "*");

    public final QueryColumn[] DEFAULT_COLUMNS = new QueryColumn[]{
            ID, FILE_NAME, SENSOR_ID, TOTAL_FRAMES,
            OBJECTS_STORED, STATUS, CREATED_AT};

    public MillimeterWaveLidarScanTableDef() {
        super("", "tbl_mm_wave_scan");
    }

    private MillimeterWaveLidarScanTableDef(String schema, String name, String alias) {
        super(schema, name, alias);
    }

    public MillimeterWaveLidarScanTableDef as(String alias) {
        String key = getNameWithSchema() + "." + alias;
        return getCache(key, k -> new MillimeterWaveLidarScanTableDef("", "tbl_mm_wave_scan", alias));
    }
}
