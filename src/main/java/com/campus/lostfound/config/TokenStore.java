package com.campus.lostfound.config;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * 内存 Token 存储（演示用）。生产环境应替换为 Redis 或 JWT 无状态方案。
 */
@Component
public class TokenStore {

    private static final Duration TTL = Duration.ofHours(12);

    private record TokenInfo(Long userId, Instant expireAt) {
    }

    private final Map<String, TokenInfo> tokens = new ConcurrentHashMap<>();

    public String issue(Long userId) {
        String token = UUID.randomUUID().toString().replace("-", "");
        tokens.put(token, new TokenInfo(userId, Instant.now().plus(TTL)));
        return token;
    }

    public Optional<Long> resolve(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        TokenInfo info = tokens.get(token);
        if (info == null) {
            return Optional.empty();
        }
        if (info.expireAt().isBefore(Instant.now())) {
            tokens.remove(token);
            return Optional.empty();
        }
        return Optional.of(info.userId());
    }

    public void revoke(String token) {
        if (token != null) {
            tokens.remove(token);
        }
    }
}
