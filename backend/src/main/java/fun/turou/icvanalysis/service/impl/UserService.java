package fun.turou.icvanalysis.service.impl;

import cn.hutool.core.date.DateUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.jwt.JWT;
import cn.hutool.jwt.JWTException;
import de.mkammerer.argon2.Argon2;
import de.mkammerer.argon2.Argon2Factory;
import fun.turou.icvanalysis.payload.UserCreateRequest;
import fun.turou.icvanalysis.payload.UserAuthRequest;
import fun.turou.icvanalysis.entity.User;
import fun.turou.icvanalysis.internal.exception.ICVAnalysisException;
import fun.turou.icvanalysis.mapper.UserMapper;
import fun.turou.icvanalysis.payload.UserUpdateRequest;
import fun.turou.icvanalysis.service.AuthorizationService;
import fun.turou.icvanalysis.service.IUserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

import static fun.turou.icvanalysis.entity.table.UserTableDef.USER;

@Service
@RequiredArgsConstructor
public class UserService implements IUserService {
    private final Environment environment;
    private final UserMapper userMapper;
    private final AuthorizationService authorizationService;

    Argon2 argon2 = Argon2Factory.create(Argon2Factory.Argon2Types.ARGON2id);

    @Override
    public User auth(HttpServletRequest req, HttpServletResponse resp, boolean allowAnonymous) {
        String headerAuthorization = req.getHeader("Authorization");
        JWT jwt = verifyAccessToken(StrUtil.removePrefix(headerAuthorization, "Bearer "));
        User user = User.create()
                .setId(Integer.parseInt(jwt.getPayload("sub").toString()))
                .setUsername(jwt.getPayload("username").toString())
                .setEmail(jwt.getPayload("email").toString());
        return user;
    }

    @Override
    public User create(UserCreateRequest req) {
        List<String> userPermissions = List.of("orders:read", "orders:create");
        return create(req, userPermissions);
    }

    @Override
    public User create(UserCreateRequest req, List<String> permissions) {
        if (userMapper.selectOneByCondition(USER.USERNAME.eq(req.getUsername())) != null) {
            throw ICVAnalysisException.ALREADY_EXISTS.with("用户名已被占用");
        }
        if (userMapper.selectOneByCondition(USER.EMAIL.eq(req.getEmail())) != null) {
            throw ICVAnalysisException.ALREADY_EXISTS.with("邮箱已被占用");
        }

        String hashedPassword = argon2.hash(3, 65536, 4, req.getPassword().getBytes());

        User user = User.create()
                .setUsername(req.getUsername())
                .setPassword(hashedPassword)
                .setEmail(req.getEmail());
        userMapper.insertSelective(user);
        authorizationService.assignDefaultStudentRole(user.getId());
        return user;
    }

    @Override
    public User update(User user, UserUpdateRequest req) {
        if (req.getUsername() != null && !req.getUsername().equals(user.getUsername())) {
            if (userMapper.selectOneByCondition(USER.USERNAME.eq(req.getUsername())) != null) {
                throw ICVAnalysisException.ALREADY_EXISTS.with("用户名已被占用");
            }
            user.setUsername(req.getUsername());
        }

        if (req.getEmail() != null && !req.getEmail().equals(user.getEmail())) {
            if (userMapper.selectOneByCondition(USER.EMAIL.eq(req.getEmail())) != null) {
                throw ICVAnalysisException.ALREADY_EXISTS.with("邮箱已被占用");
            }
            user.setEmail(req.getEmail());
        }

        if (req.getPassword() != null) {
            String hashedPassword = argon2.hash(3, 65536, 4, req.getPassword().getBytes());
            user.setPassword(hashedPassword);
        }

        user.setUpdatedAt(LocalDateTime.now());
        userMapper.update(user);
        return user;
    }

    @Override
    public String generateAccessToken(User user) {
        String jwtSecret = environment.getProperty("icvanalysis.jwt.secret", "jwt-secret");
        int offsetMinute = Integer.parseInt(environment.getProperty("icvanalysis.jwt.access-expiration-minutes", "60"));
        return JWT.create()
                .setKey(jwtSecret.getBytes())
                .setPayload("sub", user.getId().toString())
                .setPayload("aud", List.of("accessor"))
                .setPayload("username", user.getUsername())
                .setPayload("email", user.getEmail())
                .setIssuedAt(DateUtil.date())
                .setExpiresAt(DateUtil.offsetMinute(DateUtil.date(), offsetMinute))
                .sign();
    }

    @Override
    public String generateRefreshToken(User user) {
        String jwtSecret = environment.getProperty("icvanalysis.jwt.secret", "jwt-secret");
        int offsetDay = Integer.parseInt(environment.getProperty("icvanalysis.jwt.refresh-expiration-days", "30"));
        return JWT.create()
                .setKey(jwtSecret.getBytes())
                .setPayload("sub", user.getId().toString())
                .setPayload("aud", List.of("refresher"))
                .setIssuedAt(DateUtil.date())
                .setExpiresAt(DateUtil.offsetDay(DateUtil.date(), offsetDay))
                .sign();
    }

    @Override
    public User auth(UserAuthRequest req) {
        String username = req.getUsername();
        String password = req.getPassword();

        User user = userMapper.selectOneByCondition(USER.USERNAME.eq(username));
        if (user == null || !argon2.verify(user.getPassword(), password.getBytes())) {
            throw ICVAnalysisException.INVALID_CREDENTIALS.with("用户名或密码错误");
        }

        return user;
    }

    private JWT verifyJwtToken(String jwtToken) {
        String jwtSecret = environment.getProperty("icvanalysis.jwt.secret", "jwt-secret");
        try {
            JWT jwt = JWT.of(jwtToken).setKey(jwtSecret.getBytes());
            if (!jwt.verify())
                throw ICVAnalysisException.INVALID_CREDENTIALS;
            if (!jwt.validate(0))
                throw ICVAnalysisException.EXPIRED_CREDENTIALS;
            return jwt;
        } catch (JWTException e) {
            throw ICVAnalysisException.INVALID_CREDENTIALS.with("无效的 JWT 令牌");
        }
    }

    @Override
    public JWT verifyAccessToken(String jwtToken) {
        JWT jwt = verifyJwtToken(jwtToken);
        List<String> aud = jwt.getPayloads().getBeanList("aud", String.class);
        if (aud == null || !aud.contains("accessor")) {
            throw ICVAnalysisException.INVALID_CREDENTIALS.with("无效的 access_token");
        }
        return jwt;
    }

    @Override
    public JWT verifyRefreshToken(String jwtToken) {
        JWT jwt = verifyJwtToken(jwtToken);
        List<String> aud = jwt.getPayloads().getBeanList("aud", String.class);
        if (aud == null || !aud.contains("refresher")) {
            throw ICVAnalysisException.INVALID_CREDENTIALS.with("无效的 refresh_token");
        }
        return jwt;
    }

    @Override
    public User getUserById(int id) {
        return userMapper.selectOneById(id);
    }
}
