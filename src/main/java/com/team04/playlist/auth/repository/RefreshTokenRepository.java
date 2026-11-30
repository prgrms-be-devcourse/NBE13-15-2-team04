package com.team04.playlist.auth.repository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Repository;

import java.time.Duration;
import java.util.Optional;

/**
 * 리프레시 토큰 저장소 (Redis).
 * 사용자당 하나만 저장하며 키는 refresh:{userId}, 만료시간은 리프레시 토큰 유효기간과 같다.
 * 새로 저장하면 이전 토큰은 덮어써져 더 이상 유효하지 않다.
 */
@Repository
public class RefreshTokenRepository {

    private static final String KEY_PREFIX = "refresh:";

    private final StringRedisTemplate redisTemplate;
    private final Duration ttl;

    public RefreshTokenRepository(
            StringRedisTemplate redisTemplate,
            @Value("${playlist.jwt.refresh-seconds}") long refreshSeconds) {
        this.redisTemplate = redisTemplate;
        this.ttl = Duration.ofSeconds(refreshSeconds);
    }

    public void save(Long userId, String refreshToken) {
        redisTemplate.opsForValue().set(key(userId), refreshToken, ttl);
    }

    public Optional<String> findByUserId(Long userId) {
        return Optional.ofNullable(redisTemplate.opsForValue().get(key(userId)));
    }

    public void deleteByUserId(Long userId) {
        redisTemplate.delete(key(userId));
    }

    static String key(Long userId) {
        return KEY_PREFIX + userId;
    }
}
