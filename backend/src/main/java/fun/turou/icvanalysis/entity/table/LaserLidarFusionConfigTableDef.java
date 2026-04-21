package fun.turou.icvanalysis.entity.table;

import com.mybatisflex.core.query.QueryColumn;
import com.mybatisflex.core.table.TableDef;

import java.io.Serial;

public class LaserLidarFusionConfigTableDef extends TableDef {

    @Serial
    private static final long serialVersionUID = 1L;

    public static final LaserLidarFusionConfigTableDef LASER_LIDAR_FUSION_CONFIG = new LaserLidarFusionConfigTableDef();

    public final QueryColumn ID = new QueryColumn(this, "id");
    public final QueryColumn SCAN_ID = new QueryColumn(this, "scan_id");
    public final QueryColumn NAME = new QueryColumn(this, "name");

    public final QueryColumn ALL_COLUMNS = new QueryColumn(this, "*");

    public LaserLidarFusionConfigTableDef() {
        super("", "tbl_laser_lidar_fusion_config");
    }

    private LaserLidarFusionConfigTableDef(String schema, String name, String alias) {
        super(schema, name, alias);
    }

    public LaserLidarFusionConfigTableDef as(String alias) {
        String key = getNameWithSchema() + "." + alias;
        return getCache(key, k -> new LaserLidarFusionConfigTableDef("", "tbl_laser_lidar_fusion_config", alias));
    }
}
