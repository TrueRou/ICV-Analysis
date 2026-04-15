package fun.turou.icvanalysis.entity.table;

import com.mybatisflex.core.query.QueryColumn;
import com.mybatisflex.core.table.TableDef;

import java.io.Serial;

/**
 *  表定义层。
 *
 * @author aaa
 * @since 2026-04-14
 */
public class ExportTaskTableDef extends TableDef {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 
     */
    public static final ExportTaskTableDef EXPORT_TASK = new ExportTaskTableDef();

    
    public final QueryColumn ID = new QueryColumn(this, "id");

    
    public final QueryColumn STATUS = new QueryColumn(this, "status");

    
    public final QueryColumn USER_ID = new QueryColumn(this, "user_id");

    
    public final QueryColumn END_TIME = new QueryColumn(this, "end_time");

    
    public final QueryColumn DATA_TYPE = new QueryColumn(this, "data_type");

    
    public final QueryColumn FILE_NAME = new QueryColumn(this, "file_name");

    
    public final QueryColumn FILE_PATH = new QueryColumn(this, "file_path");

    
    public final QueryColumn TASK_NAME = new QueryColumn(this, "task_name");

    
    public final QueryColumn CREATED_AT = new QueryColumn(this, "created_at");

    
    public final QueryColumn START_TIME = new QueryColumn(this, "start_time");

    
    public final QueryColumn UPDATED_AT = new QueryColumn(this, "updated_at");

    
    public final QueryColumn FINISHED_AT = new QueryColumn(this, "finished_at");

    
    public final QueryColumn TIME_COLUMN = new QueryColumn(this, "time_column");

    
    public final QueryColumn SOURCE_TABLE = new QueryColumn(this, "source_table");

    
    public final QueryColumn ERROR_MESSAGE = new QueryColumn(this, "error_message");

    
    public final QueryColumn REQUESTED_FIELDS = new QueryColumn(this, "requested_fields");

    /**
     * 所有字段。
     */
    public final QueryColumn ALL_COLUMNS = new QueryColumn(this, "*");

    /**
     * 默认字段，不包含逻辑删除或者 large 等字段。
     */
    public final QueryColumn[] DEFAULT_COLUMNS = new QueryColumn[]{ID, USER_ID, DATA_TYPE, TASK_NAME, STATUS, SOURCE_TABLE, TIME_COLUMN, REQUESTED_FIELDS, START_TIME, END_TIME, FILE_NAME, FILE_PATH, ERROR_MESSAGE, CREATED_AT, UPDATED_AT, FINISHED_AT};

    public ExportTaskTableDef() {
        super("", "tbl_export_task");
    }

    private ExportTaskTableDef(String schema, String name, String alisa) {
        super(schema, name, alisa);
    }

    public ExportTaskTableDef as(String alias) {
        String key = getNameWithSchema() + "." + alias;
        return getCache(key, k -> new ExportTaskTableDef("", "tbl_export_task", alias));
    }

}
