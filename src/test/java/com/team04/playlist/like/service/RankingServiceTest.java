package com.team04.playlist.like.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

import com.team04.playlist.global.config.RedisConfig;
import com.team04.playlist.like.dto.RankingPlaylistResponse;
import com.team04.playlist.like.dto.RankingResponse;
import com.team04.playlist.playlist.dto.PlaylistSummaryResponse;
import com.team04.playlist.playlist.service.PlaylistService;
import java.nio.ByteBuffer;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.serializer.RedisSerializationContext.SerializationPair;

@ExtendWith(MockitoExtension.class)
class RankingServiceTest {

    @Mock
    private PlaylistService playlistService;

    @InjectMocks
    private RankingService rankingService;

    @Test
    @DisplayName("Top 100 목록을 순서 그대로 랭킹 항목(id, 제목, 닉네임, 좋아요 수)으로 바꿔 감싼다")
    void top100() {
        given(playlistService.getTop100LikedPublicPlaylists()).willReturn(List.of(
                summary(10L, "1위", "user1", 42),
                summary(11L, "2위", "user2", 7)));

        RankingResponse response = rankingService.getTop100();

        assertThat(response.items()).containsExactly(
                RankingPlaylistResponse.of(10L, "1위", "user1", 42),
                RankingPlaylistResponse.of(11L, "2위", "user2", 7));
    }

    @Test
    @DisplayName("공개 플레이리스트가 없으면 빈 목록")
    void empty() {
        given(playlistService.getTop100LikedPublicPlaylists()).willReturn(List.of());

        assertThat(rankingService.getTop100().items()).isEmpty();
    }

    //실제 RedisConfig 직렬화기로 저장 → 꺼내기. Redis 서버 없이 바이트 변환만 확인한다
    private final SerializationPair<Object> redisValues =
            new RedisConfig().redisCacheConfiguration().getValueSerializationPair();

    @Test
    @DisplayName("캐시 왕복: getTop100 결과(toList() 불변 목록 포함)를 Redis 에 저장했다 꺼내도 같은 RankingResponse 로 복원된다")
    void cacheRoundTrip() {
        given(playlistService.getTop100LikedPublicPlaylists()).willReturn(List.of(
                summary(10L, "1위", "user1", 42),
                summary(11L, "2위", "user2", 7)));
        RankingResponse original = rankingService.getTop100();

        Object restored = redisRoundTrip(original);

        assertThat(restored).isInstanceOf(RankingResponse.class).isEqualTo(original);
        assertThat(((RankingResponse) restored).items().getFirst()).isInstanceOf(RankingPlaylistResponse.class);
    }

    @Test
    @DisplayName("캐시 왕복: 빈 랭킹도 null 이 아닌 빈 목록으로 복원된다")
    void cacheRoundTripEmpty() {
        given(playlistService.getTop100LikedPublicPlaylists()).willReturn(List.of());
        RankingResponse original = rankingService.getTop100();

        Object restored = redisRoundTrip(original);

        assertThat(restored).isInstanceOf(RankingResponse.class);
        assertThat(((RankingResponse) restored).items()).isNotNull().isEmpty();
    }

    @Test
    @DisplayName("캐시 왕복: 제목·닉네임의 한글·이모지·따옴표가 깨지지 않는다")
    void cacheRoundTripSpecialCharacters() {
        given(playlistService.getTop100LikedPublicPlaylists()).willReturn(List.of(
                summary(10L, "새벽 감성 🎧 \"Lo-fi\" \\ 모음", "닉네임😀", 3)));
        RankingResponse original = rankingService.getTop100();

        assertThat(redisRoundTrip(original)).isEqualTo(original);
    }

    @Test
    @DisplayName("캐시 왕복: Top 100 꽉 찬 목록도 순서 그대로 복원된다")
    void cacheRoundTripFull() {
        given(playlistService.getTop100LikedPublicPlaylists()).willReturn(IntStream.rangeClosed(1, 100)
                .mapToObj(rank -> summary((long) rank, rank + "위", "user" + rank, 101 - rank))
                .toList());
        RankingResponse original = rankingService.getTop100();

        RankingResponse restored = (RankingResponse) redisRoundTrip(original);

        assertThat(restored.items()).hasSize(100).containsExactlyElementsOf(original.items());
    }

    private Object redisRoundTrip(Object value) {
        ByteBuffer written = redisValues.write(value);
        byte[] bytes = new byte[written.remaining()];
        written.get(bytes);
        return redisValues.read(ByteBuffer.wrap(bytes));
    }

    private static PlaylistSummaryResponse summary(Long id, String title, String nickname, int likeCount) {
        return new PlaylistSummaryResponse(id, 1L, nickname, title, true, likeCount, LocalDateTime.now());
    }
}
