package com.agri.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 命令行入口：供 CI 与本地脚本调用，不启动 Web 容器。
 *
 * <p>支持：
 * <ul>
 *   <li>{@code --validate}：只做数据校验，失败时退出码 1</li>
 *   <li>{@code --build}：校验并生成 {@code dist/}</li>
 * </ul>
 *
 * <p>用法：{@code java -jar agri-backend.jar --validate --agri.web=false}
 * 或设置 {@code spring.main.web-application-type=none}。
 *
 * <p>注意：数据库必须可连接（默认 H2 文件库即本地 {@code data/agri-db.mv.db}）。
 */
@Component
@Order(100)
public class BuildCommand implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(BuildCommand.class);

    private final DataAssembler assembler;
    private final DataValidator validator;
    private final BuildService buildService;

    public BuildCommand(DataAssembler assembler, DataValidator validator, BuildService buildService) {
        this.assembler = assembler;
        this.validator = validator;
        this.buildService = buildService;
    }

    @Override
    public void run(ApplicationArguments args) {
        boolean validate = hasFlag(args, "validate");
        boolean build = hasFlag(args, "build");
        if (!validate && !build) {
            return;
        }

        List<String> errors = validator.validate(assembler.load());
        if (!errors.isEmpty()) {
            System.err.println("数据校验未通过：");
            for (String error : errors) {
                System.err.println(" - " + error);
            }
            System.exit(1);
            return;
        }
        System.out.println("数据校验通过。");

        if (!build) {
            System.exit(0);
            return;
        }

        String dist = buildService.build();
        if (dist == null) {
            System.exit(1);
            return;
        }
        System.out.println("已生成：" + dist);
        System.exit(0);
    }

    private static boolean hasFlag(ApplicationArguments args, String name) {
        if (args.containsOption(name)) {
            return true;
        }
        for (String raw : args.getSourceArgs()) {
            if (raw != null && ("--" + name).equals(raw)) {
                return true;
            }
        }
        return false;
    }
}
