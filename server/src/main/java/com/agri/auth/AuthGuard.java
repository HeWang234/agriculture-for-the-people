package com.agri.auth;

import com.agri.config.AgriProperties;
import org.springframework.stereotype.Component;

import javax.servlet.http.HttpServletRequest;

/**
 * 鉴权判定：决定当前请求能否执行写操作。
 *
 * <p>两种模式（与原 Node 版完全一致）：
 * <ul>
 *   <li><b>session</b>：已配置 {@code ADMIN_USER} + 密码，写接口要求有效会话</li>
 *   <li><b>loopback</b>：未配置账号，退化为「仅本机回环地址可写」，便于本地开发</li>
 * </ul>
 *
 * <p>loopback 模式等同无认证，绝不可用于公网。
 */
@Component
public class AuthGuard {

    private final AgriProperties properties;
    private final SessionStore sessionStore;

    public AuthGuard(AgriProperties properties, SessionStore sessionStore) {
        this.properties = properties;
        this.sessionStore = sessionStore;
    }

    /** 当前鉴权模式。 */
    public String mode() {
        return properties.getAdmin().isConfigured() ? "session" : "loopback";
    }

    public boolean isSessionMode() {
        return "session".equals(mode());
    }

    /** 当前请求是否有写权限。 */
    public boolean canWrite(HttpServletRequest request) {
        if (!isSessionMode()) {
            return isLoopback(request);
        }
        return sessionStore.sessionFrom(request) != null;
    }

    /** 当前会话用户名；无会话返回 null。 */
    public String currentUser(HttpServletRequest request) {
        SessionStore.Session session = sessionStore.sessionFrom(request);
        return session == null ? null : session.getUser();
    }

    /**
     * 是否来自本机回环地址。
     *
     * <p>覆盖 IPv4、IPv6 与 IPv4-mapped IPv6 三种写法，
     * 与原 Node 版 {@code isLoopback} 的判断集合一致。
     */
    public static boolean isLoopback(HttpServletRequest request) {
        String ip = request.getRemoteAddr();
        if (ip == null) {
            return false;
        }
        return "127.0.0.1".equals(ip)
                || "::1".equals(ip)
                || "::ffff:127.0.0.1".equals(ip)
                || "0:0:0:0:0:0:0:1".equals(ip);
    }

    /** 校验账号密码。 */
    public boolean verifyLogin(String username, String password) {
        AgriProperties.Admin admin = properties.getAdmin();
        if (!admin.isConfigured()) {
            return false;
        }
        if (username == null || password == null) {
            return false;
        }
        boolean userOk = PasswordHasher.safeEqual(username, admin.getUser());
        boolean passOk;
        if (!admin.getPasswordHash().isEmpty()) {
            passOk = PasswordHasher.verify(password, admin.getPasswordHash());
        } else {
            passOk = PasswordHasher.safeEqual(password, admin.getPassword());
        }
        return userOk && passOk;
    }
}
