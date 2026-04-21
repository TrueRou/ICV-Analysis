package fun.turou.icvanalysis.entity.table;

import com.mybatisflex.core.query.QueryColumn;
import com.mybatisflex.core.table.TableDef;

import java.io.Serial;

public class LaserLidarScanTableDef extends TableDef {

    @Serial
    private static final long serialVersionUID = 1L;

    public static final LaserLidarScanTableDef LASER_LIDAR_SCAN = new LaserLidarScanTableDef();

    public final QueryColumn ID = new QueryColumn(this, "id");
    public final QueryColumn CAPTURE_FILE = new QueryColumn(this, "capture_file");
    public final QueryColumn IMPORTED_FRAMES = new QueryColumn(this, "imported_frames");
    public final QueryColumn IMPORTED_POINTS = new QueryColumn(this, "imported_points");
    public final QueryColumn DOWNSAMPLE_RATIO = new QueryColumn(this, "downsample_ratio");
    public final QueryColumn CREATED_AT = new QueryColumn(this, "created_at");

    public final QueryColumn ALL_COLUMNS = new QueryColumn(this, "*");

    public final QueryColumn[] DEFAULT_COLUMNS = new QueryColumn[] {
            ID, CAPTURE_FILE, IMPORTED_FRAMES, IMPORTED_POINTS, DOWNSAMPLE_RATIO, CREATED_AT
    };

    public LaserLidarScanTableDef() {
        super("", "tbl_laser_lidar_scan");
    }

    private LaserLidarScanTableDef(String schema, String name, String alias) {
        super(schema, name, alias);
    }

    public LaserLidarScanTableDef as(String alias) {
        String key = getNameWithSchema() + "." + alias;
        return getCache(key, k -> new LaserLidarScanTableDef("", "tbl_laser_lidar_scan", alias));
    }
}
