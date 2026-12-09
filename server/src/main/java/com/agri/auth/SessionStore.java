package com.agri.auth;

import com.agri.config.AgriProperties;
import org.springframework.stereotype.Component;

import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.security.SecureRandom;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 服务端会话管理（进程内存）。
 *
 * <p>与原 Node 版行为一致：
 * <ul>
 *   <li>会话 ID 为 32 字节随机数的十六进制串</li>
 *   <li>读取时滑动续期</li>
 *   <li>过期会话在创建/读取时清理</li>
 * </ul>
 *
 * <p>限制：会话存在进程内存，服务重启后全部失效；多实例部署需要改用 Redis 等外部存储。
 */
@Component
public class SessionStore {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int SESSION_ID_BYTES = 32;

    private final Map<String, Session> sessions = new ConcurrentHashMap<String, Session>();
    private final AgriProperties properties;

    public SessionStore(AgriProperties properties) {
        this.properties = properties;
    }

    /** 会话记录。 */
    public static final class Session {
        private final String user;
        private volatile long expiresAt;

        Session(String user, long expiresAt) {
            this.user = user;
            this.expiresAt = expiresAt;
        }

        public String getUser() {
            return user;
        }

        public long getExpiresAt() {
            return expiresAt;
        }
    }

    public String createSession(String user) {
        prune();
        byte[] bytes = new byte[SESSION_ID_BYTES];
        RANDOM.nextBytes(bytes);
        StringBuilder sb = new StringBuilder(SESSION_ID_BYTES * 2);
        for (byte b : bytes) {
            sb.append(Character.forDigit((b >> 4) & 0xF, 16));
            sb.append(Character.forDigit(b & 0xF, 16));
        }
        String id = sb.toString();
        sessions.put(id, new Session(String.valueOf(user), System.currentTimeMillis() + ttlMillis()));
        return id;
    }

    /** 读取会话；命中时滑动续期。过期返回 null。 */
    public Session get(String id) {
        if (id == null || id.isEmpty()) {
            return null;
        }
        Session session = sessions.get(id);
        if (session == null) {
            return null;
        }
        long now = System.currentTimeMillis();
        if (session.getExpiresAt() <= now) {
            sessions.remove(id);
            return null;
        }
        session.expiresAt = now + ttlMillis();
        return session;
    }

    public void destroy(String id) {
        if (id != null && !id.isEmpty()) {
            sessions.remove(id);
        }
    }

    public int activeCount() {
        prune();
        return sessions.size();
    }

    private void prune() {
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<String, Session>> iterator = sessions.entrySet().iterator();
        while (iterator.hasNext()) {
            if (iterator.next().getValue().getExpiresAt() <= now) {
                iterator.remove();
            }
        }
    }

    private long ttlMillis() {
        return properties.getSession().ttlSeconds() * 1000L;
    }

    /* ---------------- Cookie ---------------- */

    public String cookieName() {
        return properties.getSession().getCookieName();
    }

    public String sessionIdFrom(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return "";
        }
        String name = cookieName();
        for (Cookie cookie : cookies) {
            if (name.equals(cookie.getName())) {
                return cookie.getValue() == null ? "" : cookie.getValue();
            }
        }
        return "";
    }

    public Session sessionFrom(HttpServletRequest request) {
        return get(sessionIdFrom(request));
    }

    /**
     * 写会话 Cookie。
     *
     * <p>用 {@code Set-Cookie} 头手工拼装，因为 Servlet 3.1 的 {@link Cookie} 不支持
     * {@code SameSite} 属性（Servlet 4.0 才加入）。这里必须显式控制该属性。
     */
    public void writeCookie(HttpServletRequest request, HttpServletResponse response,
                            String value, long maxAgeSeconds) {
        response.addHeader("Set-Cookie", buildCookieHeader(request, value, maxAgeSeconds));
    }

    String buildCookieHeader(HttpServletRequest request, String value, long maxAgeSeconds) {
        String sameSite = normalizeSameSite(properties.getSession().getCookieSameSite());
        boolean secure = properties.getSession().isCookieSecure()
                || "None".equalsIgnoreCase(sameSite)
                || isHttps(request);

        StringBuilder sb = new StringBuilder();
        sb.append(cookieName()).append('=').append(value == null ? "" : value);
        sb.append("; Path=/");
        sb.append("; HttpOnly");
        sb.append("; SameSite=").append(sameSite);
        sb.append("; Max-Age=").append(maxAgeSeconds);
        if (secure) {
            sb.append("; Secure");
        }
        return sb.toString();
    }

    private static String normalizeSameSite(String raw) {
        if (raw == null) {
            return "Lax";
        }
        String value = raw.trim();
        if ("Strict".equalsIgnoreCase(value)) {
            return "Strict";
        }
        if ("None".equalsIgnoreCase(value)) {
            return "None";
        }
        return "Lax";
    }

    /** 判断当前请求是否走 HTTPS（含反向代理的 X-Forwarded-Proto）。 */
    public static boolean isHttps(HttpServletRequest request) {
        if (request.isSecure()) {
            return true;
        }
        String forwarded = request.getHeader("X-Forwarded-Proto");
        if (forwarded == null || forwarded.isEmpty()) {
            return false;
        }
        String first = forwarded.split(",")[0].trim();
        return "https".equalsIgnoreCase(first);
    }
}
