package fun.turou.icvanalysis.entity.table;

import com.mybatisflex.core.query.QueryColumn;
import com.mybatisflex.core.table.TableDef;

import java.io.Serial;

/**
 * 数据会话表定义层。
 *
 * @author turou
 * @since 2026-04-13
 */
public class DataSessionTableDef extends TableDef {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     *
     */
    public static final DataSessionTableDef DATA_SESSION = new DataSessionTableDef();


    public final QueryColumn ID = new QueryColumn(this, "id");


    public final QueryColumn NAME = new QueryColumn(this, "name");


    public final QueryColumn SENSOR_TYPE = new QueryColumn(this, "sensor_type");


    public final QueryColumn SENSOR_ID = new QueryColumn(this, "sensor_id");


    public final QueryColumn START_TIME = new QueryColumn(this, "start_time");


    public final QueryColumn END_TIME = new QueryColumn(this, "end_time");


    public final QueryColumn DESCRIPTION = new QueryColumn(this, "description");


    public final QueryColumn SOURCE_TYPE = new QueryColumn(this, "source_type");


    public final QueryColumn CREATED_AT = new QueryColumn(this, "created_at");


    public final QueryColumn UPDATED_AT = new QueryColumn(this, "updated_at");

    /**
     * 所有字段。
     */
    public final QueryColumn ALL_COLUMNS = new QueryColumn(this, "*");

    /**
     * 默认字段，不包含逻辑删除或者 large 等字段。
     */
    public final QueryColumn[] DEFAULT_COLUMNS = new QueryColumn[]{ID, NAME, SENSOR_TYPE, SENSOR_ID, START_TIME, END_TIME, DESCRIPTION, SOURCE_TYPE, CREATED_AT, UPDATED_AT};

    public DataSessionTableDef() {
        super("", "data_session");
    }

    private DataSessionTableDef(String schema, String name, String alisa) {
        super(schema, name, alisa);
    }

    public DataSessionTableDef as(String alias) {
        String key = getNameWithSchema() + "." + alias;
        return getCache(key, k -> new DataSessionTableDef("", "data_session", alias));
    }

}
