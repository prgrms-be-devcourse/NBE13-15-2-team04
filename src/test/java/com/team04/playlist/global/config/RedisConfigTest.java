package com.team04.playlist.global.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import com.team04.playlist.like.service.RankingService;
import java.nio.ByteBuffer;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.cache.RedisCacheManager.RedisCacheManagerBuilder;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.RedisSerializationContext.SerializationPair;
import org.springframework.data.redis.serializer.SerializationException;

/**
 * 캐시 값이 JSON으로 저장됐다가 원래 타입 그대로 복원되는지 검증한다.
 * Redis 서버 없이 직렬화·역직렬화만 확인한다.
 */
class RedisConfigTest {

    private final RedisCacheConfiguration config = new RedisConfig().redisCacheConfiguration();
    private final SerializationPair<Object> values = config.getValueSerializationPair();

    record SampleTrack(Long id, String title) {
    }

    record SamplePlaylist(Long id, String title, List<SampleTrack> tracks, LocalDateTime createdAt) {
    }

    // Serializable을 구현하지 않은 일반 클래스
    static class PlainDto {
        private Long id;
        private String name;

        PlainDto() {
        }

        PlainDto(Long id, String name) {
            this.id = id;
            this.name = name;
        }

        public Long getId() {
            return id;
        }

        public String getName() {
            return name;
        }
    }

    @Test
    @DisplayName("record DTO는 Map이 아니라 원래 record 타입으로 복원된다")
    void recordRoundTrip() {
        SamplePlaylist original = new SamplePlaylist(
                1L, "출근길", List.of(new SampleTrack(10L, "곡1"), new SampleTrack(11L, "곡2")),
                LocalDateTime.of(2026, 11, 30, 9, 0, 0));

        Object restored = roundTrip(original);

        assertThat(restored).isInstanceOf(SamplePlaylist.class).isEqualTo(original);
        assertThat(((SamplePlaylist) restored).tracks().getFirst()).isInstanceOf(SampleTrack.class);
    }

    record SampleRanking(List<SampleTrack> items) {
    }

    @Test
    @DisplayName("목록은 DTO로 감싸면 stream().toList() 결과도 원소 타입까지 복원된다")
    void wrappedListRoundTrip() {
        SampleRanking original = new SampleRanking(
                List.of(1L, 2L).stream().map(id -> new SampleTrack(id, "곡" + id)).toList());

        Object restored = roundTrip(original);

        assertThat(restored).isEqualTo(original);
        assertThat(((SampleRanking) restored).items().getFirst()).isInstanceOf(SampleTrack.class);
    }

    @Test
    @DisplayName("최상위 ArrayList는 그대로 캐시해도 복원된다")
    void topLevelArrayListRoundTrip() {
        List<SampleTrack> original = new ArrayList<>(List.of(new SampleTrack(1L, "곡1")));

        Object restored = roundTrip(original);

        assertThat(restored).isInstanceOf(ArrayList.class).isEqualTo(original);
    }

    @Test
    @DisplayName("최상위 불변 리스트(List.of, toList())는 타입 정보가 빠져 복원에 실패한다 → DTO로 감싸서 캐시할 것")
    void topLevelImmutableListFails() {
        List<SampleTrack> immutable = List.of(new SampleTrack(1L, "곡1"));

        assertThatThrownBy(() -> roundTrip(immutable)).isInstanceOf(SerializationException.class);
    }

    @Test
    @DisplayName("Serializable을 구현하지 않은 클래스도 캐시할 수 있다")
    void plainClassRoundTrip() {
        Object restored = roundTrip(new PlainDto(7L, "홍길동"));

        assertThat(restored).isInstanceOf(PlainDto.class);
        assertThat(((PlainDto) restored).getId()).isEqualTo(7L);
        assertThat(((PlainDto) restored).getName()).isEqualTo("홍길동");
    }

    @Test
    @DisplayName("값은 사람이 읽을 수 있는 JSON으로 저장된다")
    void storedAsJson() {
        String json = new String(toBytes(values.write(new SampleTrack(10L, "곡1"))));

        assertThat(json).contains("\"title\"", "곡1");
    }

    @Test
    @DisplayName("기본 TTL은 10분이고 null 값은 캐시하지 않는다")
    void ttlAndNullPolicy() {
        assertThat(config.getTtlFunction().getTimeToLive(null, null)).isEqualTo(RedisConfig.DEFAULT_TTL);
        assertThat(config.getAllowCacheNullValues()).isFalse();
    }

    @Test
    @DisplayName("랭킹 캐시만 TTL 30초이고, 직렬화·null 정책은 기본 설정을 그대로 쓴다")
    void rankingTtl() {
        RedisCacheManagerBuilder builder = RedisCacheManager.builder(mock(RedisConnectionFactory.class));
        new RedisConfig().cacheTtlCustomizer(config).customize(builder);

        RedisCacheConfiguration ranking = builder.getCacheConfigurationFor(RankingService.CACHE_NAME).orElseThrow();
        assertThat(ranking.getTtlFunction().getTimeToLive(null, null)).isEqualTo(RedisConfig.RANKING_TTL);
        assertThat(ranking.getAllowCacheNullValues()).isFalse();
        assertThat(ranking.getValueSerializationPair()).isSameAs(config.getValueSerializationPair());
        // 이름을 따로 정하지 않은 캐시는 기본 TTL(10분)을 쓴다.
        assertThat(builder.getCacheConfigurationFor("other")).isEmpty();
    }

    private Object roundTrip(Object value) {
        return values.read(ByteBuffer.wrap(toBytes(values.write(value))));
    }

    private static byte[] toBytes(ByteBuffer buffer) {
        byte[] bytes = new byte[buffer.remaining()];
        buffer.get(bytes);
        return bytes;
    }
}
