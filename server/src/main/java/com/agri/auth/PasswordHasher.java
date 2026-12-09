package com.agri.auth;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * 密码哈希：PBKDF2-HMAC-SHA256。
 *
 * <p>原 Node 版用 scrypt，但 JDK 8 标准库不含 scrypt（{@code com.sun.crypto.provider} 未暴露），
 * 引入 Bouncy Castle 会增加依赖。PBKDF2 是 JDK 8 原生支持的同类方案，
 * 迭代次数 120000 符合 OWASP 对 PBKDF2-HMAC-SHA256 的建议下限。
 *
 * <p>存储格式：{@code pbkdf2$<迭代次数>$<base64 salt>$<base64 hash>}，
 * 迭代次数随哈希一起保存，便于以后提高强度而不破坏旧哈希。
 */
public final class PasswordHasher {

    private static final String ALGORITHM = "PBKDF2WithHmacSHA256";
    private static final String PREFIX = "pbkdf2";
    private static final int DEFAULT_ITERATIONS = 120000;
    private static final int SALT_BYTES = 16;
    private static final int KEY_BITS = 256;

    private static final SecureRandom RANDOM = new SecureRandom();

    private PasswordHasher() {
    }

    /** 生成哈希，格式 {@code pbkdf2$iterations$salt$hash}。 */
    public static String hash(String password) {
        byte[] salt = new byte[SALT_BYTES];
        RANDOM.nextBytes(salt);
        byte[] derived = derive(password, salt, DEFAULT_ITERATIONS, KEY_BITS);
        return PREFIX + "$" + DEFAULT_ITERATIONS + "$"
                + Base64.getEncoder().encodeToString(salt) + "$"
                + Base64.getEncoder().encodeToString(derived);
    }

    /**
     * 校验明文密码与已存哈希是否匹配。
     *
     * <p>比较用 {@link MessageDigest#isEqual}（定长比较，避免时序侧信道）。
     */
    public static boolean verify(String password, String stored) {
        if (password == null || stored == null) {
            return false;
        }
        String[] parts = stored.split("\\$");
        if (parts.length != 4 || !PREFIX.equals(parts[0])) {
            return false;
        }
        int iterations;
        byte[] salt;
        byte[] expected;
        try {
            iterations = Integer.parseInt(parts[1]);
            salt = Base64.getDecoder().decode(parts[2]);
            expected = Base64.getDecoder().decode(parts[3]);
        } catch (IllegalArgumentException e) {
            return false;
        }
        if (iterations <= 0 || salt.length == 0 || expected.length == 0) {
            return false;
        }
        byte[] derived = derive(password, salt, iterations, expected.length * 8);
        if (derived.length != expected.length) {
            return false;
        }
        return MessageDigest.isEqual(derived, expected);
    }

    /**
     * 两个字符串的定长比较：先各自做 SHA-256 再比较，
     * 避免因长度不同而提前返回（与原 Node 版 {@code safeEqual} 行为一致）。
     */
    public static boolean safeEqual(String a, String b) {
        if (a == null || b == null) {
            return false;
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] ha = digest.digest(a.getBytes(StandardCharsets.UTF_8));
            digest.reset();
            byte[] hb = digest.digest(b.getBytes(StandardCharsets.UTF_8));
            return MessageDigest.isEqual(ha, hb);
        } catch (Exception e) {
            return false;
        }
    }

    private static byte[] derive(String password, byte[] salt, int iterations, int keyBits) {
        try {
            PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, iterations, keyBits);
            SecretKeyFactory factory = SecretKeyFactory.getInstance(ALGORITHM);
            return factory.generateSecret(spec).getEncoded();
        } catch (Exception e) {
            throw new IllegalStateException("密码哈希计算失败：" + e.getMessage(), e);
        }
    }
}
