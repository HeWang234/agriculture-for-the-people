package com.agri;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * 农业为了人民 —— Spring Boot 后端入口。
 *
 * <p>本应用只提供 JSON API（{@code /api/**}）；静态前台是否托管由 {@code agri.static-mode} 决定，
 * 生产环境建议交给 Nginx。
 *
 * <p>启动时会先定位项目根目录（包含 {@code data/} 与 {@code client/} 的那一层），
 * 可用 {@code -Dagri.root=<路径>} 显式指定。根目录下的 {@code .env} 由
 * {@link com.agri.config.AgriEnvironmentPostProcessor} 加载。
 */
@SpringBootApplication
@ConfigurationPropertiesScan("com.agri.config")
public class AgriApplication {

    public static void main(String[] args) {
        System.setProperty("agri.root", resolveProjectRoot().toString());

        SpringApplication application = new SpringApplication(AgriApplication.class);
        if (isCliMode(args)) {
            /* 命令行模式（--validate / --build / --hash-password）不需要监听端口，
             * 避免 CI 中因端口占用或无 Web 环境而失败。 */
            application.setWebApplicationType(WebApplicationType.NONE);
        }
        application.run(args);
    }

    /** 判断是否为纯命令行模式。 */
    private static boolean isCliMode(String[] args) {
        if (args == null) {
            return false;
        }
        for (String arg : args) {
            if (arg == null) {
                continue;
            }
            if ("--validate".equals(arg) || "--build".equals(arg)
                    || "--hash-password".equals(arg) || arg.startsWith("--hash-password=")) {
                return true;
            }
        }
        return false;
    }

    /**
     * 项目根目录必须同时包含 {@code data/} 与 {@code client/}。
     * 从当前工作目录逐级向上查找，兼容「在 server/ 内运行」与「在仓库根目录运行」两种方式。
     */
    static Path resolveProjectRoot() {
        String explicit = System.getProperty("agri.root");
        if (explicit != null && !explicit.trim().isEmpty()) {
            return Paths.get(explicit.trim()).toAbsolutePath().normalize();
        }
        Path current = Paths.get("").toAbsolutePath().normalize();
        for (int depth = 0; depth < 5 && current != null; depth++) {
            if (isProjectRoot(current)) {
                return current;
            }
            current = current.getParent();
        }
        throw new IllegalStateException(
                "无法定位项目根目录：需要包含 data/ 与 client/ 的目录。"
                        + "请在仓库根目录或 server/ 目录启动，或使用 -Dagri.root=<路径> 指定。");
    }

    private static boolean isProjectRoot(Path candidate) {
        return Files.isDirectory(candidate.resolve("data"))
                && Files.isDirectory(candidate.resolve("client"));
    }
}
