package com.agri.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * Web 层配置：静态托管与 CORS。
 *
 * <p><b>静态托管</b>：由 {@code agri.static-mode} 控制，只暴露 {@code client/} 或 {@code dist/}
 * 目录下的文件。{@code data/}、{@code server/}、{@code .env}、{@code package.json} 等
 * 都不在托管目录内，因此无法通过 HTTP 访问。
 *
 * <p><b>路径穿越防护</b>：{@link SafePathResolver} 会在返回资源前校验解析后的绝对路径
 * 仍位于根目录内，编码形式（如 {@code /%2e%2e%2f}）也一并拦截。
 *
 * <p><b>CORS</b>：未配置 {@code agri.cors.allow-origin} 时不注册任何跨域映射，
 * 浏览器会按同源策略拦截；配置后只放行白名单来源，并允许携带 Cookie。
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final AgriProperties properties;

    public WebConfig(AgriProperties properties) {
        this.properties = properties;
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        AgriProperties.StaticMode mode = properties.getStaticMode();
        if (mode == AgriProperties.StaticMode.NONE) {
            return;
        }

        Path root = Paths.get(System.getProperty("agri.root", ".")).toAbsolutePath().normalize();
        Path dir = mode == AgriProperties.StaticMode.DIST ? root.resolve("dist") : root.resolve("client");
        if (!Files.isDirectory(dir)) {
            System.err.println("[agri] 静态目录不存在，已跳过托管：" + dir);
            return;
        }

        String location = dir.toUri().toString();
        if (!location.endsWith("/")) {
            location = location + "/";
        }
        registry.addResourceHandler("/**")
                .addResourceLocations(location)
                .setCachePeriod(0)
                .resourceChain(true)
                .addResolver(new SafePathResolver(dir));
    }

    /*
     * 说明：编码后的路径穿越（如 /%2e%2e%2fdata%2fsite.json）由 Tomcat 在连接器层直接
     * 拒绝为 400，请求不会进入 Spring 过滤器链，因此这里无法拦截。
     * 响应格式的统一交由 TomcatErrorConfig 的 JsonErrorReportValve 处理。
     */

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        String[] origins = properties.getCors().origins();
        if (origins.length == 0) {
            /* 未配置白名单：不做任何跨域放行，浏览器将拦截跨站请求 */
            return;
        }
        registry.addMapping("/api/**")
                .allowedOrigins(origins)
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("Content-Type")
                .allowCredentials(true)
                .maxAge(3600);
    }

    /**
     * 只允许返回根目录内的真实文件。
     *
     * <p>Spring 自带的 {@code PathResourceResolver} 已能处理常规穿越，
     * 这里额外做两件事：
     * <ol>
     *   <li>校验 {@code resolve} 后的绝对路径仍以根目录为前缀（防御编码穿越）</li>
     *   <li>拒绝目录（只返回文件），避免目录列表泄露</li>
     * </ol>
     */
    static final class SafePathResolver extends PathResourceResolver {

        private final Path root;

        SafePathResolver(Path root) {
            this.root = root.toAbsolutePath().normalize();
        }

        @Override
        protected Resource getResource(String resourcePath, Resource location) throws IOException {
            Resource resource = super.getResource(resourcePath, location);
            if (resource == null || !resource.exists()) {
                return null;
            }
            if (!(resource instanceof FileSystemResource)) {
                return resource;
            }
            Path resolved = ((FileSystemResource) resource).getFile().toPath().toAbsolutePath().normalize();
            if (!resolved.startsWith(root)) {
                return null;
            }
            if (Files.isDirectory(resolved)) {
                return null;
            }
            String fileName = resolved.getFileName() == null ? "" : resolved.getFileName().toString();
            if (DENIED_NAMES.contains(fileName)) {
                return null;
            }
            return resource;
        }

        /** 即使被误放入托管目录也不对外提供。 */
        private static final Set<String> DENIED_NAMES = new HashSet<String>(Arrays.asList(
                ".env", ".env.local", ".env.production", "package.json", "pom.xml",
                "application.yml", "application-mysql.yml", "agri-db.mv.db", "agri-db.trace.db"));
    }
}
