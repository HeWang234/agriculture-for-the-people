package com.agri.service;

import com.agri.dto.DataPayload;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * 生成可部署到 GitHub Pages 的静态产物 {@code dist/}。
 *
 * <p>完整复现原 {@code scripts/build.js} 的行为：
 * <ol>
 *   <li>全量校验数据，不通过则中止</li>
 *   <li>清空并重建 {@code dist/}</li>
 *   <li>写出 {@code data.js} 快照（{@code window.AGRI_DATA = ...}）</li>
 *   <li>把 {@code client/index.html} 中的占位符替换为 {@code <script src="data.js">}</li>
 *   <li>复制其余公开文件（{@code app.js}、{@code styles.css}、{@code config.js}）</li>
 *   <li>写 {@code .nojekyll}</li>
 * </ol>
 *
 * <p><b>dist 只放公开前台文件</b>：不含 {@code admin.html}、{@code admin.js}、
 * 服务端代码与数据文件。
 */
@Service
public class BuildService {

    private static final Logger log = LoggerFactory.getLogger(BuildService.class);

    private static final String SNAPSHOT_MARK = "<!-- AGRI_DATA_SNAPSHOT -->";
    private static final String SNAPSHOT_TAG = "<script src=\"data.js\"></script>";
    private static final List<String> PUBLIC_FILES = new ArrayList<String>();

    static {
        PUBLIC_FILES.add("index.html");
        PUBLIC_FILES.add("app.js");
        PUBLIC_FILES.add("styles.css");
        PUBLIC_FILES.add("config.js");
    }

    private final DataAssembler assembler;
    private final DataValidator validator;
    private final ObjectMapper objectMapper;

    public BuildService(DataAssembler assembler, DataValidator validator, ObjectMapper objectMapper) {
        this.assembler = assembler;
        this.validator = validator;
        this.objectMapper = objectMapper;
    }

    /**
     * 执行构建。
     *
     * @return {@code dist} 目录路径；失败返回 null
     */
    public String build() {
        Path root = Paths.get(System.getProperty("agri.root", ".")).toAbsolutePath().normalize();
        Path clientDir = root.resolve("client");
        Path distDir = root.resolve("dist");

        DataPayload data = assembler.load();
        List<String> errors = validator.validate(data);
        if (!errors.isEmpty()) {
            log.error("构建中止，数据校验未通过：");
            for (String error : errors) {
                log.error(" - {}", error);
            }
            return null;
        }

        Path indexHtml = clientDir.resolve("index.html");
        if (!Files.isRegularFile(indexHtml)) {
            log.error("构建中止：缺少 {}", indexHtml);
            return null;
        }
        String sourceHtml;
        try {
            sourceHtml = new String(Files.readAllBytes(indexHtml), StandardCharsets.UTF_8);
        } catch (IOException e) {
            log.error("构建中止：读取 index.html 失败：{}", e.getMessage());
            return null;
        }
        if (!sourceHtml.contains(SNAPSHOT_MARK)) {
            log.error("构建中止：client/index.html 缺少快照占位符 {}", SNAPSHOT_MARK);
            return null;
        }

        try {
            deleteRecursively(distDir);
            Files.createDirectories(distDir);

            Files.write(distDir.resolve("data.js"),
                    dataScript(data).getBytes(StandardCharsets.UTF_8));
            Files.write(distDir.resolve("index.html"),
                    sourceHtml.replace(SNAPSHOT_MARK, SNAPSHOT_TAG).getBytes(StandardCharsets.UTF_8));

            for (String name : PUBLIC_FILES) {
                if ("index.html".equals(name)) {
                    continue;
                }
                Path source = clientDir.resolve(name);
                if (!Files.isRegularFile(source)) {
                    log.error("构建中止：缺少公开文件 {}", source);
                    return null;
                }
                Files.copy(source, distDir.resolve(name), StandardCopyOption.REPLACE_EXISTING);
            }
            Files.write(distDir.resolve(".nojekyll"), new byte[0]);
        } catch (IOException e) {
            log.error("构建失败：{}", e.getMessage(), e);
            return null;
        }

        int withBody = 0;
        for (DataPayload.ContentDto item : data.getContent()) {
            if (item.getBody() != null && !item.getBody().trim().isEmpty()) {
                withBody++;
            }
        }
        log.info("构建完成：dist/ 共 {} 个文件，来源 {} 条，含正文内容 {} 条。",
                PUBLIC_FILES.size() + 2, data.getSources().size(), withBody);
        return distDir.toString();
    }

    /**
     * 生成 {@code data.js} 快照内容。
     *
     * <p>与原 {@code core.dataScript} 一致：把 JSON 中的 {@code <} 转义为 {@code \u003c}，
     * 避免正文里的 {@code </script>} 提前结束内联脚本。
     */
    String dataScript(DataPayload data) {
        try {
            String json = objectMapper.writeValueAsString(data);
            return "window.AGRI_DATA = " + json.replace("<", "\\u003c") + ";\n";
        } catch (Exception e) {
            throw new IllegalStateException("序列化快照失败：" + e.getMessage(), e);
        }
    }

    private static void deleteRecursively(Path dir) throws IOException {
        if (!Files.exists(dir)) {
            return;
        }
        try (Stream<Path> walk = Files.walk(dir)) {
            walk.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException e) {
                    throw new java.io.UncheckedIOException(e);
                }
            });
        } catch (java.io.UncheckedIOException e) {
            throw e.getCause();
        }
    }
}
