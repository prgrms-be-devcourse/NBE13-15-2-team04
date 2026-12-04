package com.team04.playlist.global.config;

import com.team04.playlist.like.service.RankingService;
import org.springframework.boot.cache.autoconfigure.RedisCacheManagerBuilderCustomizer;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.serializer.GenericJacksonJsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext.SerializationPair;
import tools.jackson.databind.jsontype.BasicPolymorphicTypeValidator;
import tools.jackson.databind.jsontype.PolymorphicTypeValidator;

import java.time.Duration;

/**
 * Redis 캐시 공통 설정.
 * 주의
 * - Page(PageImpl)와 JPA 엔티티는 캐시하지 않는다. DTO(record 등)로 바꿔서 캐시한다.
 * - 목록은 List를 그대로 반환·캐시하지 말고 응답 DTO로 감싼다. (예: RankingResponse(List<...> items))
 *   최상위 불변 리스트(List.of, stream().toList())는 타입 정보 없이 저장되어 꺼낼 때 실패한다.
 */
@Configuration
@EnableCaching
public class RedisConfig {

    static final Duration DEFAULT_TTL = Duration.ofMinutes(10);
    // 좋아요 랭킹은 바뀌는 모습이 보이도록 짧게 둔다. 좋아요가 몇 번 눌리든 DB 계산은 30초에 최대 한 번이다.
    static final Duration RANKING_TTL = Duration.ofSeconds(30);

    @Bean
    public RedisCacheConfiguration redisCacheConfiguration() {
        return RedisCacheConfiguration.defaultCacheConfig()
                .entryTtl(DEFAULT_TTL)
                // null 결과는 캐시하지 않는다.
                .disableCachingNullValues()
                .serializeValuesWith(SerializationPair.fromSerializer(cacheValueSerializer()));
    }

    // 캐시 이름별로 TTL을 따로 정한다. 여기 없는 캐시는 위 기본 설정(DEFAULT_TTL)을 쓴다.
    @Bean
    public RedisCacheManagerBuilderCustomizer cacheTtlCustomizer(RedisCacheConfiguration redisCacheConfiguration) {
        return builder -> builder
                .withCacheConfiguration(RankingService.CACHE_NAME, redisCacheConfiguration.entryTtl(RANKING_TTL));
    }

    // JSON에 클래스 정보(@class)를 함께 저장해 꺼낼 때 원래 타입으로 복원한다.
    // 아무 클래스나 복원하면 역직렬화 공격에 노출되므로 허용할 패키지를 제한한다.
    static GenericJacksonJsonRedisSerializer cacheValueSerializer() {
        PolymorphicTypeValidator validator = BasicPolymorphicTypeValidator.builder()
                .allowIfSubType("com.team04.playlist.")
                .allowIfSubType("java.util.")
                .allowIfSubType("java.time.")
                .allowIfSubType("java.lang.")
                .build();

        return GenericJacksonJsonRedisSerializer.builder()
                .enableDefaultTyping(validator)
                .build();
    }
}
