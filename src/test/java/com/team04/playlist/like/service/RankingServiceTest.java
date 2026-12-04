package com.team04.playlist.like.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

import com.team04.playlist.like.dto.RankingPlaylistResponse;
import com.team04.playlist.like.dto.RankingResponse;
import com.team04.playlist.playlist.dto.PlaylistSummaryResponse;
import com.team04.playlist.playlist.service.PlaylistService;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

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

    private static PlaylistSummaryResponse summary(Long id, String title, String nickname, int likeCount) {
        return new PlaylistSummaryResponse(id, 1L, nickname, title, true, likeCount, LocalDateTime.now());
    }
}
