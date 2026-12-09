package com.agri.config;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 兼容原 Node 版的部署变量名。
 *
 * <p>原版用 {@code SERVE_STATIC}、{@code ADMIN_USER}、{@code PORT} 等扁平环境变量；
 * Spring Boot 的默认绑定要求 {@code AGRI_STATIC_MODE} 这类前缀形式。这里做一层显式映射，
 * 让已有的 {@code .env} 与 systemd 配置不必改名。
 *
 * <p>优先级：真实系统环境变量 &gt; {@code .env} 文件 &gt; application.yml 默认值。
 * 即 {@code .env} 不会覆盖已注入的环境变量（与原 Node 版行为一致）。
 *
 * <p>映射源插入在 {@code systemEnvironment} 之后，因此显式的 {@code AGRI_*} 变量仍然优先。
 */
public class AgriEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {

    private static final String SOURCE_NAME = "agriLegacyEnv";

    /** 旧变量名 -> Spring 属性名。 */
    private static final Map<String, String> ALIASES = new LinkedHashMap<String, String>();

    static {
        ALIASES.put("SERVE_STATIC", "agri.static-mode");
        ALIASES.put("ADMIN_USER", "agri.admin.user");
        ALIASES.put("ADMIN_PASSWORD", "agri.admin.password");
        ALIASES.put("ADMIN_PASSWORD_HASH", "agri.admin.password-hash");
        ALIASES.put("SESSION_TTL_HOURS", "agri.session.ttl-hours");
        ALIASES.put("COOKIE_SAMESITE", "agri.session.cookie-same-site");
        ALIASES.put("COOKIE_SECURE", "agri.session.cookie-secure");
        ALIASES.put("ALLOW_ORIGIN", "agri.cors.allow-origin");
        ALIASES.put("MAX_BODY_BYTES", "agri.max-body-bytes");
        ALIASES.put("HOST", "server.address");
        ALIASES.put("PORT", "server.port");
    }

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        Map<String, Object> dotEnv = new HashMap<String, Object>();
        Path root = resolveRoot();
        DotEnvLoader.readInto(dotEnv, root);

        Map<String, Object> mapped = new HashMap<String, Object>();
        for (Map.Entry<String, String> entry : ALIASES.entrySet()) {
            String legacyKey = entry.getKey();
            String springKey = entry.getValue();

            String fromEnv = System.getenv(legacyKey);
            if (fromEnv != null) {
                mapped.put(springKey, fromEnv);
                continue;
            }
            Object fromFile = dotEnv.get(legacyKey);
            if (fromFile != null) {
                mapped.put(springKey, fromFile);
            }
        }

        /* 数据库相关变量：直接以原名透传给 Spring 的数据源绑定 */
        for (String key : new String[]{
                "SPRING_DATASOURCE_URL", "SPRING_DATASOURCE_USERNAME", "SPRING_DATASOURCE_PASSWORD",
                "SPRING_DATASOURCE_DRIVER_CLASS_NAME", "SPRING_PROFILES_ACTIVE", "AGRI_DB_URL",
                "AGRI_DB_USERNAME", "AGRI_DB_PASSWORD"}) {
            String fromEnv = System.getenv(key);
            if (fromEnv != null) {
                mapped.put(key, fromEnv);
                continue;
            }
            Object fromFile = dotEnv.get(key);
            if (fromFile != null) {
                mapped.put(key, fromFile);
            }
        }

        if (mapped.isEmpty()) {
            return;
        }
        environment.getPropertySources().addAfter(
                org.springframework.core.env.StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME,
                new MapPropertySource(SOURCE_NAME, mapped));
    }

    private Path resolveRoot() {
        String explicit = System.getProperty("agri.root");
        if (explicit != null && !explicit.trim().isEmpty()) {
            return java.nio.file.Paths.get(explicit.trim());
        }
        Path current = java.nio.file.Paths.get("").toAbsolutePath().normalize();
        for (int depth = 0; depth < 5 && current != null; depth++) {
            if (java.nio.file.Files.isDirectory(current.resolve("data"))
                    && java.nio.file.Files.isDirectory(current.resolve("client"))) {
                return current;
            }
            current = current.getParent();
        }
        return java.nio.file.Paths.get("").toAbsolutePath().normalize();
    }

    @Override
    public int getOrder() {
        /* 早于配置数据源解析即可 */
        return Ordered.LOWEST_PRECEDENCE - 10;
    }
}
