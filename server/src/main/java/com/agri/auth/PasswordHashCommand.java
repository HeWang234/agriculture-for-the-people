package com.agri.auth;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.io.Console;
import java.util.Arrays;

/**
 * 命令行工具：生成密码哈希。
 *
 * <p>用法：{@code java -jar agri-backend.jar --hash-password}（交互式读入，不回显）
 * 或 {@code java -jar agri-backend.jar --hash-password=<明文>}。
 *
 * <p>注意：命令行参数会出现在进程列表中，共享服务器上请用交互式方式。
 *
 * <p>显式声明 {@code @Order(200)}：与 {@code SeedService}(50)、
 * {@code BuildCommand}(100) 一样属于会 {@code System.exit} 的命令行入口，
 * 统一显式排序，避免依赖「未标注即最低优先级」的隐式行为。
 */
@Component
@Order(200)
public class PasswordHashCommand implements ApplicationRunner {

    static final String FLAG = "--hash-password";
    static final String FLAG_PREFIX = FLAG + "=";

    @Override
    public void run(ApplicationArguments args) {
        String plain = null;

        if (args.containsOption("hash-password")) {
            plain = String.join("", args.getOptionValues("hash-password"));
        } else {
            for (String raw : args.getSourceArgs()) {
                if (raw != null && raw.startsWith(FLAG_PREFIX)) {
                    plain = raw.substring(FLAG_PREFIX.length());
                    break;
                }
            }
        }

        if (plain == null) {
            return;
        }

        if (plain.isEmpty()) {
            Console console = System.console();
            if (console == null) {
                System.err.println("用法：--hash-password=<明文>（当前环境无交互终端，无法安全读入）");
                System.err.println("注意：命令行参数会出现在进程列表中，共享服务器上请在无其他用户的会话里执行。");
                System.exit(1);
                return;
            }
            char[] input = console.readPassword("请输入密码（不回显）：");
            plain = input == null ? "" : new String(input);
            Arrays.fill(input, '\0');
        }

        if (plain.isEmpty()) {
            System.err.println("密码不能为空。");
            System.exit(1);
            return;
        }

        System.out.println(PasswordHasher.hash(plain));
        System.out.println("把上面这行填入 .env 的 ADMIN_PASSWORD_HASH，然后清空 ADMIN_PASSWORD。");
        System.exit(0);
    }
}
