package com.team04.playlist.track.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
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
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

class TrackServiceTest {

    private static final Long PLAYLIST_ID = 10L;
    private static final Long USER_ID = 1L;
    private static final Long EXTERNAL_ID = 1234567890L;

    private final ItunesClient itunesClient = mock(ItunesClient.class);
    private final TrackRepository trackRepository = mock(TrackRepository.class);
    private final PlaylistTrackRepository playlistTrackRepository = mock(PlaylistTrackRepository.class);
    private final PlaylistAccessChecker playlistAccessChecker = mock(PlaylistAccessChecker.class);
    // 트랜잭션 매니저는 가짜로 두고, 트랜잭션 안의 코드만 그대로 실행한다
    private final TransactionTemplate transactionTemplate = new TransactionTemplate(mock(PlatformTransactionManager.class));
    private final TrackService trackService = new TrackService(
            itunesClient, trackRepository, playlistTrackRepository, playlistAccessChecker,
            new TrackPositionGenerator(), transactionTemplate);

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
    @DisplayName("추가: 정렬 키 충돌이 계속되면 3번 시도 후 409 CONCURRENT_MODIFICATION")
    void addConflictAfterRetries() {
        givenSavedTrack();
        given(playlistTrackRepository.existsByPlaylistIdAndTrackId(PLAYLIST_ID, 15L)).willReturn(false);
        given(playlistTrackRepository.findTopByPlaylistIdOrderByPositionDesc(PLAYLIST_ID)).willReturn(Optional.empty());
        given(playlistTrackRepository.saveAndFlush(any(PlaylistTrack.class)))
                .willThrow(new DataIntegrityViolationException("duplicate position"));

        assertError(() -> trackService.addTrack(PLAYLIST_ID, USER_ID, EXTERNAL_ID), ErrorCode.CONCURRENT_MODIFICATION);
        verify(playlistTrackRepository, times(3)).saveAndFlush(any(PlaylistTrack.class));
    }

    @Test
    @DisplayName("추가: 정렬 키 충돌 후 재시도에서 성공하면 정상 추가")
    void addSucceedsOnRetry() {
        givenSavedTrack();
        given(playlistTrackRepository.existsByPlaylistIdAndTrackId(PLAYLIST_ID, 15L)).willReturn(false);
        given(playlistTrackRepository.findTopByPlaylistIdOrderByPositionDesc(PLAYLIST_ID)).willReturn(Optional.empty());
        given(playlistTrackRepository.saveAndFlush(any(PlaylistTrack.class)))
                .willThrow(new DataIntegrityViolationException("duplicate position"))
                .willAnswer(inv -> inv.getArgument(0));
        given(playlistTrackRepository.countByPlaylistId(PLAYLIST_ID)).willReturn(2L);

        TrackAddResponse response = trackService.addTrack(PLAYLIST_ID, USER_ID, EXTERNAL_ID);

        assertThat(response.order()).isEqualTo(2);
        verify(playlistTrackRepository, times(2)).saveAndFlush(any(PlaylistTrack.class));
    }

    @Test
    @DisplayName("추가: 같은 곡이 동시에 먼저 담겨 충돌하면 재시도 없이 409 TRACK_ALREADY_IN_PLAYLIST")
    void addSameTrackConcurrently() {
        givenSavedTrack();
        // 처음 확인할 때는 없었는데, 저장 직전에 다른 사람이 먼저 담은 상황
        given(playlistTrackRepository.existsByPlaylistIdAndTrackId(PLAYLIST_ID, 15L)).willReturn(false, true);
        given(playlistTrackRepository.findTopByPlaylistIdOrderByPositionDesc(PLAYLIST_ID)).willReturn(Optional.empty());
        given(playlistTrackRepository.saveAndFlush(any(PlaylistTrack.class)))
                .willThrow(new DataIntegrityViolationException("duplicate track"));

        assertError(() -> trackService.addTrack(PLAYLIST_ID, USER_ID, EXTERNAL_ID), ErrorCode.TRACK_ALREADY_IN_PLAYLIST);
        verify(playlistTrackRepository, times(1)).saveAndFlush(any(PlaylistTrack.class));
    }

    @Test
    @DisplayName("추가: 같은 새 곡을 다른 사람이 먼저 저장했으면 그 곡을 다시 조회해 사용")
    void addNewTrackSavedConcurrently() {
        Track savedByOther = withId(Track.create(EXTERNAL_ID, "밤편지", "아이유", "Palette", "img", "preview", 253000), 15L);
        given(trackRepository.findByExternalId(EXTERNAL_ID)).willReturn(Optional.empty(), Optional.of(savedByOther));
        given(itunesClient.lookup(EXTERNAL_ID)).willReturn(Optional.of(
                new ItunesTrack(EXTERNAL_ID, "밤편지", "아이유", "Palette", "img", "preview", 253000)));
        given(trackRepository.save(any(Track.class))).willThrow(new DataIntegrityViolationException("duplicate external_id"));
        givenEmptyPlaylist();

        TrackAddResponse response = trackService.addTrack(PLAYLIST_ID, USER_ID, EXTERNAL_ID);

        assertThat(response.trackId()).isEqualTo(15L);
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
