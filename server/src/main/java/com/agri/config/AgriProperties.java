package com.agri.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 运行时配置，前缀 {@code agri}。
 *
 * <p>所有项都可用环境变量覆盖（Spring Boot 的宽松绑定），例如 {@code agri.static.mode}
 * 对应环境变量 {@code AGRI_STATIC_MODE}。为保持与原 Node 版部署习惯一致，
 * {@link com.agri.config.EnvAliasEnvironmentPostProcessor} 会把 {@code SERVE_STATIC}、
 * {@code ADMIN_USER} 等旧变量名映射到这里的属性。
 */
@ConfigurationProperties(prefix = "agri")
public class AgriProperties {

    /** 静态托管模式：client / dist / none。 */
    private StaticMode staticMode = StaticMode.CLIENT;

    /** 管理后台账号；留空则退化为「仅本机回环地址可写」。 */
    private Admin admin = new Admin();

    /** 会话与 Cookie。 */
    private Session session = new Session();

    /** 跨域白名单。 */
    private Cors cors = new Cors();

    /** 登录限流。 */
    private RateLimit rateLimit = new RateLimit();

    /** 请求体上限（字节）。 */
    private long maxBodyBytes = 1024L * 1024L;

    public StaticMode getStaticMode() {
        return staticMode;
    }

    public void setStaticMode(StaticMode staticMode) {
        this.staticMode = staticMode;
    }

    public Admin getAdmin() {
        return admin;
    }

    public void setAdmin(Admin admin) {
        this.admin = admin;
    }

    public Session getSession() {
        return session;
    }

    public void setSession(Session session) {
        this.session = session;
    }

    public Cors getCors() {
        return cors;
    }

    public void setCors(Cors cors) {
        this.cors = cors;
    }

    public RateLimit getRateLimit() {
        return rateLimit;
    }

    public void setRateLimit(RateLimit rateLimit) {
        this.rateLimit = rateLimit;
    }

    public long getMaxBodyBytes() {
        return maxBodyBytes;
    }

    public void setMaxBodyBytes(long maxBodyBytes) {
        this.maxBodyBytes = maxBodyBytes;
    }

    public enum StaticMode {
        /** 托管 client/ 源码目录（开发默认）。 */
        CLIENT,
        /** 托管 dist/ 构建快照。 */
        DIST,
        /** 只提供 API，不托管任何静态文件（生产推荐，由 Nginx 负责）。 */
        NONE;

        public static StaticMode parse(String raw) {
            if (raw == null) {
                return CLIENT;
            }
            String value = raw.trim().toLowerCase();
            if (value.isEmpty() || "client".equals(value)) {
                return CLIENT;
            }
            if ("dist".equals(value)) {
                return DIST;
            }
            if ("none".equals(value) || "off".equals(value) || "false".equals(value)) {
                return NONE;
            }
            return CLIENT;
        }
    }

    public static class Admin {
        private String user = "";
        private String password = "";
        /** 可选：PBKDF2 哈希，优先于 password。 */
        private String passwordHash = "";

        public String getUser() {
            return user;
        }

        public void setUser(String user) {
            this.user = user == null ? "" : user;
        }

        public String getPassword() {
            return password;
        }

        public void setPassword(String password) {
            this.password = password == null ? "" : password;
        }

        public String getPasswordHash() {
            return passwordHash;
        }

        public void setPasswordHash(String passwordHash) {
            this.passwordHash = passwordHash == null ? "" : passwordHash;
        }

        /** 是否已配置账号（决定鉴权模式）。 */
        public boolean isConfigured() {
            return !user.isEmpty() && (!password.isEmpty() || !passwordHash.isEmpty());
        }
    }

    public static class Session {
        private int ttlHours = 12;
        /** Lax / Strict / None。 */
        private String cookieSameSite = "Lax";
        private boolean cookieSecure = false;
        private String cookieName = "agri_sid";

        public int getTtlHours() {
            return ttlHours;
        }

        public void setTtlHours(int ttlHours) {
            this.ttlHours = ttlHours > 0 ? ttlHours : 12;
        }

        public String getCookieSameSite() {
            return cookieSameSite;
        }

        public void setCookieSameSite(String cookieSameSite) {
            this.cookieSameSite = cookieSameSite;
        }

        public boolean isCookieSecure() {
            return cookieSecure;
        }

        public void setCookieSecure(boolean cookieSecure) {
            this.cookieSecure = cookieSecure;
        }

        public String getCookieName() {
            return cookieName;
        }

        public void setCookieName(String cookieName) {
            this.cookieName = cookieName;
        }

        public long ttlSeconds() {
            return (long) ttlHours * 3600L;
        }
    }

    public static class Cors {
        /** 允许的来源，逗号分隔；留空表示只允许同源。 */
        private String allowOrigin = "";

        public String getAllowOrigin() {
            return allowOrigin;
        }

        public void setAllowOrigin(String allowOrigin) {
            this.allowOrigin = allowOrigin == null ? "" : allowOrigin;
        }

        public String[] origins() {
            if (allowOrigin.trim().isEmpty()) {
                return new String[0];
            }
            String[] parts = allowOrigin.split(",");
            int count = 0;
            String[] temp = new String[parts.length];
            for (String part : parts) {
                String trimmed = part.trim();
                if (!trimmed.isEmpty()) {
                    temp[count++] = trimmed;
                }
            }
            String[] result = new String[count];
            System.arraycopy(temp, 0, result, 0, count);
            return result;
        }
    }

    public static class RateLimit {
        private int maxFails = 8;
        private int windowMinutes = 15;

        public int getMaxFails() {
            return maxFails;
        }

        public void setMaxFails(int maxFails) {
            this.maxFails = maxFails > 0 ? maxFails : 8;
        }

        public int getWindowMinutes() {
            return windowMinutes;
        }

        public void setWindowMinutes(int windowMinutes) {
            this.windowMinutes = windowMinutes > 0 ? windowMinutes : 15;
        }
    }
}
