package fun.turou.icvanalysis.entity.table;

import com.mybatisflex.core.query.QueryColumn;
import com.mybatisflex.core.table.TableDef;

import java.io.Serial;

public class LaserLidarPointTableDef extends TableDef {

    @Serial
    private static final long serialVersionUID = 1L;

    public static final LaserLidarPointTableDef LASER_LIDAR_POINT = new LaserLidarPointTableDef();

    public final QueryColumn ID = new QueryColumn(this, "id");
    public final QueryColumn SCAN_ID = new QueryColumn(this, "scan_id");
    public final QueryColumn FRAME_ID = new QueryColumn(this, "frame_id");
    public final QueryColumn TIMESTAMP = new QueryColumn(this, "timestamp");
    public final QueryColumn X = new QueryColumn(this, "x");
    public final QueryColumn Y = new QueryColumn(this, "y");
    public final QueryColumn Z = new QueryColumn(this, "z");
    public final QueryColumn INTENSITY = new QueryColumn(this, "intensity");

    public final QueryColumn ALL_COLUMNS = new QueryColumn(this, "*");

    public final QueryColumn[] DEFAULT_COLUMNS = new QueryColumn[] {
            ID, SCAN_ID, FRAME_ID, TIMESTAMP, X, Y, Z, INTENSITY
    };

    public LaserLidarPointTableDef() {
        super("", "tbl_laser_lidar_point");
    }

    private LaserLidarPointTableDef(String schema, String name, String alias) {
        super(schema, name, alias);
    }

    public LaserLidarPointTableDef as(String alias) {
        String key = getNameWithSchema() + "." + alias;
        return getCache(key, k -> new LaserLidarPointTableDef("", "tbl_laser_lidar_point", alias));
    }
}
