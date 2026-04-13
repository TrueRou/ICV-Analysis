package fun.turou.icvanalysis.entity.table;

import com.mybatisflex.core.query.QueryColumn;
import com.mybatisflex.core.table.TableDef;

import java.io.Serial;

/**
 * 雷达聚类数据表定义层。
 *
 * @author turou
 * @since 2026-04-13
 */
public class RadarClusterTableDef extends TableDef {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     *
     */
    public static final RadarClusterTableDef RADAR_CLUSTER = new RadarClusterTableDef();


    public final QueryColumn ID = new QueryColumn(this, "id");


    public final QueryColumn SESSION_ID = new QueryColumn(this, "session_id");


    public final QueryColumn TIMESTAMP = new QueryColumn(this, "timestamp");


    public final QueryColumn MEAS_COUNTER = new QueryColumn(this, "meas_counter");


    public final QueryColumn CLUSTER_ID = new QueryColumn(this, "cluster_id");


    public final QueryColumn NOF_CLUSTERS_NEAR = new QueryColumn(this, "nof_clusters_near");


    public final QueryColumn NOF_CLUSTERS_FAR = new QueryColumn(this, "nof_clusters_far");


    public final QueryColumn DIST_LONG = new QueryColumn(this, "dist_long");


    public final QueryColumn DIST_LAT = new QueryColumn(this, "dist_lat");


    public final QueryColumn VREL_LONG = new QueryColumn(this, "vrel_long");


    public final QueryColumn VREL_LAT = new QueryColumn(this, "vrel_lat");


    public final QueryColumn RCS = new QueryColumn(this, "rcs");


    public final QueryColumn DYN_PROP = new QueryColumn(this, "dyn_prop");


    public final QueryColumn DIST_LONG_RMS = new QueryColumn(this, "dist_long_rms");


    public final QueryColumn DIST_LAT_RMS = new QueryColumn(this, "dist_lat_rms");


    public final QueryColumn VREL_LONG_RMS = new QueryColumn(this, "vrel_long_rms");


    public final QueryColumn VREL_LAT_RMS = new QueryColumn(this, "vrel_lat_rms");


    public final QueryColumn PDH0 = new QueryColumn(this, "pdh0");


    public final QueryColumn AMBIG_STATE = new QueryColumn(this, "ambig_state");


    public final QueryColumn INVALID_STATE = new QueryColumn(this, "invalid_state");


    public final QueryColumn CREATED_AT = new QueryColumn(this, "created_at");

    /**
     * 所有字段。
     */
    public final QueryColumn ALL_COLUMNS = new QueryColumn(this, "*");

    /**
     * 默认字段，不包含逻辑删除或者 large 等字段。
     */
    public final QueryColumn[] DEFAULT_COLUMNS = new QueryColumn[]{ID, SESSION_ID, TIMESTAMP, MEAS_COUNTER, CLUSTER_ID, NOF_CLUSTERS_NEAR, NOF_CLUSTERS_FAR, DIST_LONG, DIST_LAT, VREL_LONG, VREL_LAT, RCS, DYN_PROP, DIST_LONG_RMS, DIST_LAT_RMS, VREL_LONG_RMS, VREL_LAT_RMS, PDH0, AMBIG_STATE, INVALID_STATE, CREATED_AT};

    public RadarClusterTableDef() {
        super("", "radar_cluster");
    }

    private RadarClusterTableDef(String schema, String name, String alisa) {
        super(schema, name, alisa);
    }

    public RadarClusterTableDef as(String alias) {
        String key = getNameWithSchema() + "." + alias;
        return getCache(key, k -> new RadarClusterTableDef("", "radar_cluster", alias));
    }

}
