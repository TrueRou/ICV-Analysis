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
public class LoginLogTableDef extends TableDef {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 
     */
    public static final LoginLogTableDef LOGIN_LOG = new LoginLogTableDef();

    
    public final QueryColumn ID = new QueryColumn(this, "id");

    /**
     * 登录用户ID
     */
    public final QueryColumn USER_ID = new QueryColumn(this, "user_id");

    /**
     * 登录用户名
     */
    public final QueryColumn USERNAME = new QueryColumn(this, "username");

    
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
     * 登录状态: SUCCESS, FAILED
     */
    public final QueryColumn LOGIN_STATUS = new QueryColumn(this, "login_status");

    /**
     * 失败原因
     */
    public final QueryColumn FAILURE_REASON = new QueryColumn(this, "failure_reason");

    /**
     * 所有字段。
     */
    public final QueryColumn ALL_COLUMNS = new QueryColumn(this, "*");

    /**
     * 默认字段，不包含逻辑删除或者 large 等字段。
     */
    public final QueryColumn[] DEFAULT_COLUMNS = new QueryColumn[]{ID, USER_ID, USERNAME, LOGIN_STATUS, FAILURE_REASON, IP_ADDRESS, USER_AGENT, CREATED_AT};

    public LoginLogTableDef() {
        super("", "tbl_login_log");
    }

    private LoginLogTableDef(String schema, String name, String alisa) {
        super(schema, name, alisa);
    }

    public LoginLogTableDef as(String alias) {
        String key = getNameWithSchema() + "." + alias;
        return getCache(key, k -> new LoginLogTableDef("", "tbl_login_log", alias));
    }

}
