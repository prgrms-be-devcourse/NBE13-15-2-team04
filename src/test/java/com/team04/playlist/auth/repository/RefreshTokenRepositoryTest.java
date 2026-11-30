package com.team04.playlist.auth.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.time.Duration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

/**
 * Redis 서버 없이 키 형식과 만료시간을 검증한다.
 */
class RefreshTokenRepositoryTest {

    private static final long REFRESH_SECONDS = 1209600;

    private final StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
    @SuppressWarnings("unchecked")
    private final ValueOperations<String, String> values = mock(ValueOperations.class);
    private final RefreshTokenRepository repository = new RefreshTokenRepository(redisTemplate, REFRESH_SECONDS);

    @Test
    @DisplayName("refresh:{userId} 키에 리프레시 토큰 유효기간만큼 만료시간을 걸어 저장한다")
    void save() {
        given(redisTemplate.opsForValue()).willReturn(values);

        repository.save(7L, "token");

        verify(values).set("refresh:7", "token", Duration.ofSeconds(REFRESH_SECONDS));
    }

    @Test
    @DisplayName("저장된 토큰이 있으면 반환하고, 없으면 빈 값을 반환한다")
    void find() {
        given(redisTemplate.opsForValue()).willReturn(values);
        given(values.get("refresh:7")).willReturn("token");

        assertThat(repository.findByUserId(7L)).contains("token");
        assertThat(repository.findByUserId(8L)).isEmpty();
    }

    @Test
    @DisplayName("회원 id로 저장된 토큰을 삭제한다")
    void delete() {
        repository.deleteByUserId(7L);

        verify(redisTemplate).delete("refresh:7");
    }
}
