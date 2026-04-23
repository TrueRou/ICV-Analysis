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
public class AuditLogTableDef extends TableDef {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 
     */
    public static final AuditLogTableDef AUDIT_LOG = new AuditLogTableDef();

    
    public final QueryColumn ID = new QueryColumn(this, "id");

    /**
     * 操作类型: LOGIN, LOGOUT, CREATE, UPDATE, DELETE, ASSIGN_ROLE, etc.
     */
    public final QueryColumn ACTION = new QueryColumn(this, "action");

    /**
     * 操作用户ID
     */
    public final QueryColumn USER_ID = new QueryColumn(this, "user_id");

    /**
     * 操作详情JSON
     */
    public final QueryColumn DETAILS = new QueryColumn(this, "details");

    /**
     * 目标实体ID
     */
    public final QueryColumn TARGET_ID = new QueryColumn(this, "target_id");

    
    public final QueryColumn CREATED_AT = new QueryColumn(this, "created_at");

    /**
     * IP地址
     */
    public final QueryColumn IP_ADDRESS = new QueryColumn(this, "ip_address");

    /**
     * User-Agent
     */
    public final QueryColumn USER_AGENT = new QueryColumn(this, "user_agent");

    /**
     * 目标描述信息
     */
    public final QueryColumn TARGET_DESC = new QueryColumn(this, "target_desc");

    /**
     * 目标实体类型: USER, ROLE, PERMISSION, etc.
     */
    public final QueryColumn TARGET_TYPE = new QueryColumn(this, "target_type");

    /**
     * 所有字段。
     */
    public final QueryColumn ALL_COLUMNS = new QueryColumn(this, "*");

    /**
     * 默认字段，不包含逻辑删除或者 large 等字段。
     */
    public final QueryColumn[] DEFAULT_COLUMNS = new QueryColumn[]{ID, USER_ID, ACTION, TARGET_TYPE, TARGET_ID, TARGET_DESC, DETAILS, IP_ADDRESS, USER_AGENT, CREATED_AT};

    public AuditLogTableDef() {
        super("", "tbl_audit_log");
    }

    private AuditLogTableDef(String schema, String name, String alisa) {
        super(schema, name, alisa);
    }

    public AuditLogTableDef as(String alias) {
        String key = getNameWithSchema() + "." + alias;
        return getCache(key, k -> new AuditLogTableDef("", "tbl_audit_log", alias));
    }

}
