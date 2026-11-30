package com.team04.playlist.track.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.team04.playlist.global.exception.BusinessException;
import com.team04.playlist.global.exception.ErrorCode;
import com.team04.playlist.playlist.service.PlaylistAccessChecker;
import com.team04.playlist.track.client.ItunesClient;
import com.team04.playlist.track.client.ItunesTrack;
import com.team04.playlist.track.dto.TrackAddResponse;
import com.team04.playlist.track.dto.TrackSearchResponse;
import com.team04.playlist.track.entity.PlaylistTrack;
import com.team04.playlist.track.entity.Track;
import com.team04.playlist.track.repository.PlaylistTrackRepository;
import com.team04.playlist.track.repository.TrackRepository;
import java.util.List;
import java.util.Optional;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

class TrackServiceTest {

    private static final Long PLAYLIST_ID = 10L;
    private static final Long USER_ID = 1L;
    private static final Long EXTERNAL_ID = 1234567890L;

    private final ItunesClient itunesClient = mock(ItunesClient.class);
    private final TrackRepository trackRepository = mock(TrackRepository.class);
    private final PlaylistTrackRepository playlistTrackRepository = mock(PlaylistTrackRepository.class);
    private final PlaylistAccessChecker playlistAccessChecker = mock(PlaylistAccessChecker.class);
    private final TrackService trackService = new TrackService(
            itunesClient, trackRepository, playlistTrackRepository, playlistAccessChecker, new TrackPositionGenerator());

    // ===== 곡 검색 =====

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
        assertError(() -> trackService.search("  ", null), ErrorCode.INVALID_INPUT);
    }

    @Test
    @DisplayName("검색: limit 범위 밖 → 400 INVALID_INPUT")
    void searchInvalidLimit() {
        assertError(() -> trackService.search("아이유", 0), ErrorCode.INVALID_INPUT);
        assertError(() -> trackService.search("아이유", 51), ErrorCode.INVALID_INPUT);
    }

    // ===== 곡 추가 =====

    @Test
    @DisplayName("추가: DB에 없는 곡은 iTunes에서 조회해 저장하고 첫 정렬 키 a0으로 추가")
    void addNewTrack() {
        given(trackRepository.findByExternalId(EXTERNAL_ID)).willReturn(Optional.empty());
        given(itunesClient.lookup(EXTERNAL_ID)).willReturn(Optional.of(
                new ItunesTrack(EXTERNAL_ID, "밤편지", "아이유", "Palette", "img", "preview", 253000)));
        given(trackRepository.save(any(Track.class))).willAnswer(inv -> withId(inv.getArgument(0), 15L));
        givenEmptyPlaylist();

        TrackAddResponse response = trackService.addTrack(PLAYLIST_ID, USER_ID, EXTERNAL_ID);

        assertThat(response.trackId()).isEqualTo(15L);
        assertThat(response.order()).isEqualTo(1);
        assertThat(response.title()).isEqualTo("밤편지");
        assertThat(response.addedBy()).isEqualTo(USER_ID);
        assertThat(savedPlaylistTrack().getPosition()).isEqualTo("a0");
    }

    @Test
    @DisplayName("추가: 이미 저장된 곡은 iTunes를 다시 부르지 않고 재사용")
    void addExistingTrack() {
        givenSavedTrack();
        givenEmptyPlaylist();

        trackService.addTrack(PLAYLIST_ID, USER_ID, EXTERNAL_ID);

        verify(itunesClient, never()).lookup(any());
        verify(trackRepository, never()).save(any());
    }

    @Test
    @DisplayName("추가: 마지막 곡 정렬 키 뒤로 추가 (a3 → a4)")
    void addAfterLastTrack() {
        Track saved = givenSavedTrack();
        given(playlistTrackRepository.existsByPlaylistIdAndTrackId(PLAYLIST_ID, 15L)).willReturn(false);
        given(playlistTrackRepository.findTopByPlaylistIdOrderByPositionDesc(PLAYLIST_ID))
                .willReturn(Optional.of(PlaylistTrack.create(PLAYLIST_ID, saved, "a3", 2L)));
        given(playlistTrackRepository.saveAndFlush(any(PlaylistTrack.class))).willAnswer(inv -> inv.getArgument(0));
        given(playlistTrackRepository.countByPlaylistId(PLAYLIST_ID)).willReturn(5L);

        TrackAddResponse response = trackService.addTrack(PLAYLIST_ID, USER_ID, EXTERNAL_ID);

        assertThat(savedPlaylistTrack().getPosition()).isEqualTo("a4");
        assertThat(response.order()).isEqualTo(5);
    }

    @Test
    @DisplayName("추가: 이미 담긴 곡 → 409 TRACK_ALREADY_IN_PLAYLIST")
    void addDuplicateTrack() {
        givenSavedTrack();
        given(playlistTrackRepository.existsByPlaylistIdAndTrackId(PLAYLIST_ID, 15L)).willReturn(true);

        assertError(() -> trackService.addTrack(PLAYLIST_ID, USER_ID, EXTERNAL_ID), ErrorCode.TRACK_ALREADY_IN_PLAYLIST);
    }

    @Test
    @DisplayName("추가: iTunes에 없는 곡 → 404 TRACK_NOT_FOUND")
    void addUnknownTrack() {
        given(trackRepository.findByExternalId(EXTERNAL_ID)).willReturn(Optional.empty());
        given(itunesClient.lookup(EXTERNAL_ID)).willReturn(Optional.empty());

        assertError(() -> trackService.addTrack(PLAYLIST_ID, USER_ID, EXTERNAL_ID), ErrorCode.TRACK_NOT_FOUND);
    }

    @Test
    @DisplayName("추가: 편집 권한이 없으면 권한 검사기의 에러를 그대로 전달하고 곡을 조회하지 않음")
    void addWithoutPermission() {
        given(playlistAccessChecker.getEditable(PLAYLIST_ID, USER_ID))
                .willThrow(new BusinessException(ErrorCode.NOT_PLAYLIST_EDITOR));

        assertError(() -> trackService.addTrack(PLAYLIST_ID, USER_ID, EXTERNAL_ID), ErrorCode.NOT_PLAYLIST_EDITOR);
        verify(trackRepository, never()).findByExternalId(any());
    }

    @Test
    @DisplayName("추가: 동시에 같은 자리로 추가되어 유니크 제약에 걸리면 → 409 CONCURRENT_MODIFICATION")
    void addConflict() {
        givenSavedTrack();
        given(playlistTrackRepository.existsByPlaylistIdAndTrackId(PLAYLIST_ID, 15L)).willReturn(false);
        given(playlistTrackRepository.findTopByPlaylistIdOrderByPositionDesc(PLAYLIST_ID)).willReturn(Optional.empty());
        given(playlistTrackRepository.saveAndFlush(any(PlaylistTrack.class)))
                .willThrow(new DataIntegrityViolationException("duplicate"));

        assertError(() -> trackService.addTrack(PLAYLIST_ID, USER_ID, EXTERNAL_ID), ErrorCode.CONCURRENT_MODIFICATION);
    }

    // ===== 도우미 =====

    private Track givenSavedTrack() {
        Track track = withId(Track.create(EXTERNAL_ID, "밤편지", "아이유", "Palette", "img", "preview", 253000), 15L);
        given(trackRepository.findByExternalId(EXTERNAL_ID)).willReturn(Optional.of(track));
        return track;
    }

    private void givenEmptyPlaylist() {
        given(playlistTrackRepository.existsByPlaylistIdAndTrackId(any(), any())).willReturn(false);
        given(playlistTrackRepository.findTopByPlaylistIdOrderByPositionDesc(PLAYLIST_ID)).willReturn(Optional.empty());
        given(playlistTrackRepository.saveAndFlush(any(PlaylistTrack.class))).willAnswer(inv -> inv.getArgument(0));
        given(playlistTrackRepository.countByPlaylistId(PLAYLIST_ID)).willReturn(1L);
    }

    private PlaylistTrack savedPlaylistTrack() {
        ArgumentCaptor<PlaylistTrack> captor = ArgumentCaptor.forClass(PlaylistTrack.class);
        verify(playlistTrackRepository).saveAndFlush(captor.capture());
        return captor.getValue();
    }

    private static Track withId(Track track, Long id) {
        ReflectionTestUtils.setField(track, "id", id);
        return track;
    }

    private void assertError(ThrowingCallable call, ErrorCode errorCode) {
        assertThatThrownBy(call)
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(errorCode);
    }
}
