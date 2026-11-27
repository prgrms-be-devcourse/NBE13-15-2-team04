package com.team04.playlist.track.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.team04.playlist.global.exception.BusinessException;
import com.team04.playlist.global.exception.ErrorCode;
import com.team04.playlist.track.client.ItunesClient;
import com.team04.playlist.track.client.ItunesTrack;
import com.team04.playlist.track.dto.TrackSearchResponse;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TrackServiceTest {

    private final ItunesClient itunesClient = mock(ItunesClient.class);
    private final TrackService trackService = new TrackService(itunesClient);

    @Test
    @DisplayName("검색: iTunes 결과를 응답 형식으로 변환")
    void searchConvertsResult() {
        given(itunesClient.search("아이유", 20)).willReturn(List.of(
                new ItunesTrack(1L, "밤편지", "아이유", "Palette", "img", "preview", 253000)
        ));

        List<TrackSearchResponse> result = trackService.search("아이유", null);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).externalId()).isEqualTo(1L);
        assertThat(result.get(0).title()).isEqualTo("밤편지");
        assertThat(result.get(0).durationMs()).isEqualTo(253000);
    }

    @Test
    @DisplayName("검색: 제목이나 가수가 없는 곡은 제외")
    void searchFiltersInvalidTracks() {
        given(itunesClient.search("test", 20)).willReturn(List.of(
                new ItunesTrack(1L, "정상 곡", "가수", null, null, null, null),
                new ItunesTrack(2L, null, "가수", null, null, null, null),
                new ItunesTrack(null, "id 없음", "가수", null, null, null, null)
        ));

        List<TrackSearchResponse> result = trackService.search("test", null);

        assertThat(result).extracting(TrackSearchResponse::externalId).containsExactly(1L);
    }

    @Test
    @DisplayName("검색: 검색어 앞뒤 공백을 지우고 limit을 그대로 전달")
    void searchTrimsKeyword() {
        given(itunesClient.search("아이유", 5)).willReturn(List.of());

        trackService.search("  아이유  ", 5);

        verify(itunesClient).search("아이유", 5);
    }

    @Test
    @DisplayName("검색: 빈 검색어 → 400 INVALID_INPUT")
    void searchBlankKeyword() {
        assertError(() -> trackService.search("  ", null));
    }

    @Test
    @DisplayName("검색: limit 범위 밖 → 400 INVALID_INPUT")
    void searchInvalidLimit() {
        assertError(() -> trackService.search("아이유", 0));
        assertError(() -> trackService.search("아이유", 51));
    }

    private void assertError(org.assertj.core.api.ThrowableAssert.ThrowingCallable call) {
        assertThatThrownBy(call)
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.INVALID_INPUT);
    }
}
