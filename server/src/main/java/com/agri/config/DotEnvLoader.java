package com.agri.config;

import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;

/**
 * 读取项目根目录的 {@code .env} 文件，把其中的键值注入 Spring Environment。
 *
 * <p>规则与原 Node 版一致：已存在的环境变量优先，{@code .env} 不覆盖它们。
 * 这样 systemd / 容器注入的环境变量始终生效，{@code .env} 只作为本地开发便利。
 *
 * <p>必须在 Spring 上下文刷新之前执行，因此由 {@link com.agri.AgriApplication} 在启动前调用。
 */
public final class DotEnvLoader {

    private static final String PROPERTY_SOURCE_NAME = "agriDotEnv";

    private DotEnvLoader() {
    }

    /**
     * 只解析 {@code .env} 文件内容到给定 Map，不触碰 Environment。
     * 供 {@link AgriEnvironmentPostProcessor} 使用（它需要在 Environment 早期阶段介入）。
     *
     * @param target  解析结果写入此 Map
     * @param rootDir 项目根目录（{@code .env} 所在目录）
     */
    public static void readInto(Map<String, Object> target, Path rootDir) {
        Path dotEnv = rootDir.resolve(".env");
        if (!Files.isRegularFile(dotEnv)) {
            return;
        }
        try (BufferedReader reader = Files.newBufferedReader(dotEnv, StandardCharsets.UTF_8)) {
            String line;
            while ((line = reader.readLine()) != null) {
                parseLine(line, target);
            }
        } catch (IOException e) {
            System.err.println("[agri] 读取 .env 失败，已忽略：" + e.getMessage());
        }
    }

    /**
     * @param environment 目标环境
     * @param rootDir     项目根目录（{@code .env} 所在目录）
     */
    public static void load(ConfigurableEnvironment environment, Path rootDir) {
        Map<String, Object> values = new HashMap<String, Object>();
        readInto(values, rootDir);
        if (values.isEmpty()) {
            return;
        }
        /* 放在最低优先级：系统环境变量与命令行参数仍然优先 */
        environment.getPropertySources().addLast(new MapPropertySource(PROPERTY_SOURCE_NAME, values));
    }

    private static void parseLine(String rawLine, Map<String, Object> target) {
        String line = rawLine.trim();
        if (line.isEmpty() || line.charAt(0) == '#') {
            return;
        }
        int eq = line.indexOf('=');
        if (eq <= 0) {
            return;
        }
        String key = line.substring(0, eq).trim();
        String value = line.substring(eq + 1).trim();
        if (key.isEmpty()) {
            return;
        }
        /* 去掉成对引号；单双引号都支持 */
        if (value.length() >= 2) {
            char first = value.charAt(0);
            char last = value.charAt(value.length() - 1);
            if ((first == '"' && last == '"') || (first == '\'' && last == '\'')) {
                value = value.substring(1, value.length() - 1);
            }
        }
        target.put(key, value);
    }

    /** 供启动流程定位项目根目录。 */
    public static Path resolveRoot() {
        String configured = System.getProperty("agri.root");
        if (configured != null && !configured.trim().isEmpty()) {
            return Paths.get(configured.trim());
        }
        return Paths.get("").toAbsolutePath().normalize();
    }
}
