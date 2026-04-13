package fun.turou.icvanalysis.entity;

import com.mybatisflex.annotation.Column;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.Table;
import java.sql.Timestamp;
import com.mybatisflex.core.activerecord.Model;

import java.io.Serial;
import java.util.UUID;

import fun.turou.icvanalysis.internal.strategy.converter.UuidTypeHandler;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

/**
 * 实体类。
 *
 * @author turou
 * @since 2025-10-26
 */
@Accessors(chain = true)
@Data(staticConstructor = "create")
@EqualsAndHashCode(callSuper = true)
@Table("tbl_user")
public class User extends Model<User> {

    @Serial
    private static final long serialVersionUID = 1L;

    @Id
    @Column(typeHandler = UuidTypeHandler.class)
    private UUID id;

    /**
     * 用户名
     */
    private String username;

    /**
     * 用户密码
     */
    private String password;

    /**
     * 用户邮箱
     */
    private String email;

    private Timestamp createdAt;

    private Timestamp updatedAt;

}
