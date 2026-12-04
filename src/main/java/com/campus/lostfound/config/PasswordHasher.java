package com.campus.lostfound.config;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * 密码摘要工具：SHA-256 加盐迭代。
 *
 * <p>生产环境建议替换为 BCrypt / Argon2，此处零依赖实现便于开箱运行。</p>
 */
public final class PasswordHasher {

    private static final String SALT = "campus-lost-found@2026";
    private static final int ITERATIONS = 10_000;

    private PasswordHasher() {
    }

    public static String hash(String rawPassword) {
        byte[] data = (SALT + rawPassword).getBytes(StandardCharsets.UTF_8);
        MessageDigest digest = sha256();
        for (int i = 0; i < ITERATIONS; i++) {
            digest.reset();
            data = digest.digest(data);
        }
        return HexFormat.of().formatHex(data);
    }

    public static boolean matches(String rawPassword, String hashed) {
        return hashed != null && hashed.equals(hash(rawPassword));
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 不可用", e);
        }
    }
}
