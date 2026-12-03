package com.team04.playlist.track.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.team04.playlist.global.exception.BusinessException;
import com.team04.playlist.global.exception.ErrorCode;
import com.team04.playlist.playlist.service.PlaylistAccessChecker;
import com.team04.playlist.track.client.ItunesClient;
import com.team04.playlist.track.client.ItunesTrack;
import com.team04.playlist.track.dto.PlaylistTrackResponse;
import com.team04.playlist.track.dto.TrackSearchResponse;
import com.team04.playlist.track.entity.PlaylistTrack;
import com.team04.playlist.track.entity.Track;
import com.team04.playlist.track.repository.PlaylistTrackRepository;
import com.team04.playlist.track.repository.TrackRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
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
            itunesClient, trackRepository, playlistTrackRepository, playlistAccessChecker, transactionTemplate);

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
    @DisplayName("검색: KR 스토어에 있는 곡은 한글 정보로, 없는 곡은 US 정보 그대로 (순서 유지)")
    void searchUsesKoreanTitles() {
        given(itunesClient.search("IU", 20)).willReturn(List.of(
                new ItunesTrack(1L, "Through the Night", "IU", "Palette", "img", "preview", 253000),
                new ItunesTrack(2L, "Celebrity", "IU", "IU 5th Album", "img", "preview", 195000),
                new ItunesTrack(3L, "Shake It Off", "Taylor Swift", "1989", "img", "preview", 219000)
        ));
        given(itunesClient.lookupKorean(List.of(1L, 2L, 3L))).willReturn(Map.of(
                1L, new ItunesTrack(1L, "밤편지", "아이유", "Palette", "img", "preview", 253000),
                2L, new ItunesTrack(2L, "셀러브리티", "아이유", "IU 5th Album 'LILAC'", "img", "preview", 195000)
        ));

        List<TrackSearchResponse> result = trackService.search("IU", null);

        assertThat(result).extracting(TrackSearchResponse::title).containsExactly("밤편지", "셀러브리티", "Shake It Off");
        assertThat(result).extracting(TrackSearchResponse::artist).containsExactly("아이유", "아이유", "Taylor Swift");
    }

    @Test
    @DisplayName("검색: 한글 정보 조회는 저장 가능한 곡 id만 모아 한 번에 요청")
    void searchLooksUpKoreanOnceWithValidIds() {
        given(itunesClient.search("test", 20)).willReturn(List.of(
                new ItunesTrack(1L, "정상 곡", "가수", null, null, null, null),
                new ItunesTrack(2L, null, "가수", null, null, null, null),
                new ItunesTrack(3L, "정상 곡2", "가수", null, null, null, null)
        ));

        trackService.search("test", null);

        verify(itunesClient).lookupKorean(List.of(1L, 3L));
    }

    // ===== 곡 추가 =====

    @Test
    @DisplayName("추가: DB에 없는 곡은 iTunes에서 조회해 저장하고 첫 순번 1로 추가")
    void addNewTrack() {
        given(trackRepository.findByExternalId(EXTERNAL_ID)).willReturn(Optional.empty());
        given(itunesClient.lookup(EXTERNAL_ID)).willReturn(Optional.of(
                new ItunesTrack(EXTERNAL_ID, "밤편지", "아이유", "Palette", "img", "preview", 253000)));
        given(trackRepository.save(any(Track.class))).willAnswer(inv -> withId(inv.getArgument(0), 15L));
        givenPlaylistWithLastPosition(0);

        PlaylistTrackResponse response = trackService.addTrack(PLAYLIST_ID, USER_ID, EXTERNAL_ID);

        assertThat(response.trackId()).isEqualTo(15L);
        assertThat(response.order()).isEqualTo(1);
        assertThat(response.title()).isEqualTo("밤편지");
        assertThat(response.addedBy()).isEqualTo(USER_ID);
        assertThat(savedPlaylistTrack().getPosition()).isEqualTo(1);
    }

    @Test
    @DisplayName("추가: 이미 저장된 곡은 iTunes를 다시 부르지 않고 재사용")
    void addExistingTrack() {
        givenSavedTrack();
        givenPlaylistWithLastPosition(0);

        trackService.addTrack(PLAYLIST_ID, USER_ID, EXTERNAL_ID);

        verify(itunesClient, never()).lookup(any());
        verify(trackRepository, never()).save(any());
    }

    @Test
    @DisplayName("추가: 마지막 순번 + 1로 추가 (곡 5개 → 6번)")
    void addAfterLastTrack() {
        givenSavedTrack();
        givenPlaylistWithLastPosition(5);

        PlaylistTrackResponse response = trackService.addTrack(PLAYLIST_ID, USER_ID, EXTERNAL_ID);

        assertThat(savedPlaylistTrack().getPosition()).isEqualTo(6);
        assertThat(response.order()).isEqualTo(6);
    }

    @Test
    @DisplayName("추가: 마지막 순번을 읽기 전에 플레이리스트를 잠근다 (동시 추가 순번 겹침 방지)")
    void addLocksPlaylistBeforeReadingLastPosition() {
        givenSavedTrack();
        givenPlaylistWithLastPosition(5);

        trackService.addTrack(PLAYLIST_ID, USER_ID, EXTERNAL_ID);

        InOrder inOrder = inOrder(playlistAccessChecker, playlistTrackRepository);
        inOrder.verify(playlistAccessChecker).getEditableWithLock(PLAYLIST_ID, USER_ID);
        inOrder.verify(playlistTrackRepository).findMaxPosition(PLAYLIST_ID);
        inOrder.verify(playlistTrackRepository).saveAndFlush(any(PlaylistTrack.class));
    }

    @Test
    @DisplayName("추가: 이미 담긴 곡 → 409 TRACK_ALREADY_IN_PLAYLIST")
    void addDuplicateTrack() {
        givenSavedTrack();
        given(playlistTrackRepository.existsByPlaylistIdAndTrackId(PLAYLIST_ID, 15L)).willReturn(true);

        assertError(() -> trackService.addTrack(PLAYLIST_ID, USER_ID, EXTERNAL_ID), ErrorCode.TRACK_ALREADY_IN_PLAYLIST);
        verify(playlistTrackRepository, never()).saveAndFlush(any());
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
    @DisplayName("추가: 같은 곡이 동시에 먼저 담겨 유니크 제약에 걸리면 → 409 TRACK_ALREADY_IN_PLAYLIST")
    void addSameTrackConcurrently() {
        givenSavedTrack();
        // 처음 확인할 때는 없었는데, 저장 직전에 다른 사람이 먼저 담은 상황
        given(playlistTrackRepository.existsByPlaylistIdAndTrackId(PLAYLIST_ID, 15L)).willReturn(false, true);
        given(playlistTrackRepository.findMaxPosition(PLAYLIST_ID)).willReturn(0);
        given(playlistTrackRepository.saveAndFlush(any(PlaylistTrack.class)))
                .willThrow(new DataIntegrityViolationException("duplicate track"));

        assertError(() -> trackService.addTrack(PLAYLIST_ID, USER_ID, EXTERNAL_ID), ErrorCode.TRACK_ALREADY_IN_PLAYLIST);
    }

    @Test
    @DisplayName("추가: 같은 새 곡을 다른 사람이 먼저 저장했으면 그 곡을 다시 조회해 사용")
    void addNewTrackSavedConcurrently() {
        Track savedByOther = withId(Track.create(EXTERNAL_ID, "밤편지", "아이유", "Palette", "img", "preview", 253000), 15L);
        given(trackRepository.findByExternalId(EXTERNAL_ID)).willReturn(Optional.empty(), Optional.of(savedByOther));
        given(itunesClient.lookup(EXTERNAL_ID)).willReturn(Optional.of(
                new ItunesTrack(EXTERNAL_ID, "밤편지", "아이유", "Palette", "img", "preview", 253000)));
        given(trackRepository.save(any(Track.class))).willThrow(new DataIntegrityViolationException("duplicate external_id"));
        givenPlaylistWithLastPosition(0);

        PlaylistTrackResponse response = trackService.addTrack(PLAYLIST_ID, USER_ID, EXTERNAL_ID);

        assertThat(response.trackId()).isEqualTo(15L);
    }

    // ===== 곡 제거 =====

    @Test
    @DisplayName("제거: 곡을 지우고 그 뒤 곡들의 순번을 한 칸씩 당긴다")
    void removeTrack() {
        Track track = withId(Track.create(EXTERNAL_ID, "밤편지", "아이유", "Palette", "img", "preview", 253000), 15L);
        PlaylistTrack target = PlaylistTrack.create(PLAYLIST_ID, track, 3, USER_ID);
        given(playlistTrackRepository.findByPlaylistIdAndTrackId(PLAYLIST_ID, 15L)).willReturn(Optional.of(target));

        trackService.removeTrack(PLAYLIST_ID, USER_ID, 15L);

        InOrder inOrder = inOrder(playlistAccessChecker, playlistTrackRepository);
        inOrder.verify(playlistAccessChecker).getEditableWithLock(PLAYLIST_ID, USER_ID);
        inOrder.verify(playlistTrackRepository).delete(target);
        inOrder.verify(playlistTrackRepository).flush();
        inOrder.verify(playlistTrackRepository).shiftPositionsAfter(PLAYLIST_ID, 3);
    }

    @Test
    @DisplayName("제거: 플레이리스트에 담기지 않은 곡 → 404 TRACK_NOT_IN_PLAYLIST")
    void removeTrackNotInPlaylist() {
        given(playlistTrackRepository.findByPlaylistIdAndTrackId(PLAYLIST_ID, 15L)).willReturn(Optional.empty());

        assertError(() -> trackService.removeTrack(PLAYLIST_ID, USER_ID, 15L), ErrorCode.TRACK_NOT_IN_PLAYLIST);
        verify(playlistTrackRepository, never()).shiftPositionsAfter(any(), anyInt());
    }

    @Test
    @DisplayName("제거: 편집 권한이 없으면 권한 검사기의 에러를 그대로 전달하고 아무것도 지우지 않음")
    void removeTrackWithoutPermission() {
        given(playlistAccessChecker.getEditableWithLock(PLAYLIST_ID, USER_ID))
                .willThrow(new BusinessException(ErrorCode.NOT_PLAYLIST_EDITOR));

        assertError(() -> trackService.removeTrack(PLAYLIST_ID, USER_ID, 15L), ErrorCode.NOT_PLAYLIST_EDITOR);
        verify(playlistTrackRepository, never()).delete(any());
    }

    // ===== 곡 순서 변경 =====

    @Test
    @DisplayName("순서 변경: 뒤로 이동 (1번 → 3번) 하면 사이 곡들이 한 칸씩 앞으로 당겨진다")
    void moveTrackBackward() {
        List<PlaylistTrack> tracks = givenPlaylistTracks(1, 2, 3, 4);

        List<PlaylistTrackResponse> result = trackService.moveTrack(PLAYLIST_ID, USER_ID, 1L, 3);

        assertThat(result).extracting(PlaylistTrackResponse::trackId).containsExactly(2L, 3L, 1L, 4L);
        assertThat(result).extracting(PlaylistTrackResponse::order).containsExactly(1, 2, 3, 4);
        assertThat(tracks).extracting(PlaylistTrack::getPosition).containsExactly(3, 1, 2, 4);
        verify(playlistAccessChecker).getEditableWithLock(PLAYLIST_ID, USER_ID);
    }

    @Test
    @DisplayName("순서 변경: 앞으로 이동 (4번 → 1번) 하면 사이 곡들이 한 칸씩 뒤로 밀린다")
    void moveTrackForward() {
        List<PlaylistTrack> tracks = givenPlaylistTracks(1, 2, 3, 4);

        List<PlaylistTrackResponse> result = trackService.moveTrack(PLAYLIST_ID, USER_ID, 4L, 1);

        assertThat(result).extracting(PlaylistTrackResponse::trackId).containsExactly(4L, 1L, 2L, 3L);
        assertThat(tracks).extracting(PlaylistTrack::getPosition).containsExactly(2, 3, 4, 1);
    }

    @Test
    @DisplayName("순서 변경: 동시 추가로 겹친 순번(1, 2, 2)도 1, 2, 3으로 다시 매겨진다")
    void moveTrackNormalizesDuplicatedPositions() {
        List<PlaylistTrack> tracks = givenPlaylistTracks(1, 2, 2);

        trackService.moveTrack(PLAYLIST_ID, USER_ID, 3L, 3);

        assertThat(tracks).extracting(PlaylistTrack::getPosition).containsExactly(1, 2, 3);
    }

    @Test
    @DisplayName("순서 변경: 목표 순번이 0이거나 곡 수보다 크면 400 INVALID_POSITION")
    void moveTrackOutOfRange() {
        givenPlaylistTracks(1, 2, 3);

        assertError(() -> trackService.moveTrack(PLAYLIST_ID, USER_ID, 1L, 0), ErrorCode.INVALID_POSITION);
        assertError(() -> trackService.moveTrack(PLAYLIST_ID, USER_ID, 1L, 4), ErrorCode.INVALID_POSITION);
    }

    @Test
    @DisplayName("순서 변경: 플레이리스트에 담기지 않은 곡 → 404 TRACK_NOT_IN_PLAYLIST")
    void moveTrackNotInPlaylist() {
        givenPlaylistTracks(1, 2, 3);

        assertError(() -> trackService.moveTrack(PLAYLIST_ID, USER_ID, 99L, 1), ErrorCode.TRACK_NOT_IN_PLAYLIST);
    }

    @Test
    @DisplayName("순서 변경: 편집 권한이 없으면 권한 검사기의 에러를 그대로 전달하고 목록을 조회하지 않음")
    void moveTrackWithoutPermission() {
        given(playlistAccessChecker.getEditableWithLock(PLAYLIST_ID, USER_ID))
                .willThrow(new BusinessException(ErrorCode.NOT_PLAYLIST_EDITOR));

        assertError(() -> trackService.moveTrack(PLAYLIST_ID, USER_ID, 1L, 2), ErrorCode.NOT_PLAYLIST_EDITOR);
        verify(playlistTrackRepository, never()).findAllByPlaylistIdOrderByPositionAscIdAsc(any());
    }

    // ===== 곡 목록 조회 =====

    @Test
    @DisplayName("목록: 정렬된 순서대로 1부터 순번을 매겨 돌려준다")
    void getPlaylistTracks() {
        Track first = withId(Track.create(1L, "곡1", "가수", null, null, null, null), 1L);
        Track second = withId(Track.create(2L, "곡2", "가수", null, null, null, null), 2L);
        Track third = withId(Track.create(3L, "곡3", "가수", null, null, null, null), 3L);
        // 동시에 추가되어 순번이 겹친 경우(2, 2)도 화면에는 1, 2, 3으로 보여야 한다
        given(playlistTrackRepository.findAllByPlaylistIdOrderByPositionAscIdAsc(PLAYLIST_ID)).willReturn(List.of(
                PlaylistTrack.create(PLAYLIST_ID, first, 1, USER_ID),
                PlaylistTrack.create(PLAYLIST_ID, second, 2, USER_ID),
                PlaylistTrack.create(PLAYLIST_ID, third, 2, USER_ID)
        ));

        List<PlaylistTrackResponse> result = trackService.getPlaylistTracks(PLAYLIST_ID);

        assertThat(result).extracting(PlaylistTrackResponse::title).containsExactly("곡1", "곡2", "곡3");
        assertThat(result).extracting(PlaylistTrackResponse::order).containsExactly(1, 2, 3);
    }

    @Test
    @DisplayName("목록: 곡이 없으면 빈 목록")
    void getPlaylistTracksEmpty() {
        given(playlistTrackRepository.findAllByPlaylistIdOrderByPositionAscIdAsc(PLAYLIST_ID)).willReturn(List.of());

        assertThat(trackService.getPlaylistTracks(PLAYLIST_ID)).isEmpty();
    }

    // ===== 도우미 =====

    // 곡 id가 1, 2, 3 ... 이고 순번이 주어진 값인 곡 목록을 저장소가 돌려주도록 설정
    private List<PlaylistTrack> givenPlaylistTracks(int... positions) {
        List<PlaylistTrack> tracks = new ArrayList<>();
        for (int i = 0; i < positions.length; i++) {
            long id = i + 1;
            Track track = withId(Track.create(id, "곡" + id, "가수", null, null, null, null), id);
            tracks.add(PlaylistTrack.create(PLAYLIST_ID, track, positions[i], USER_ID));
        }
        given(playlistTrackRepository.findAllByPlaylistIdOrderByPositionAscIdAsc(PLAYLIST_ID)).willReturn(tracks);
        return tracks;
    }

    private Track givenSavedTrack() {
        Track track = withId(Track.create(EXTERNAL_ID, "밤편지", "아이유", "Palette", "img", "preview", 253000), 15L);
        given(trackRepository.findByExternalId(EXTERNAL_ID)).willReturn(Optional.of(track));
        return track;
    }

    private void givenPlaylistWithLastPosition(int lastPosition) {
        given(playlistTrackRepository.existsByPlaylistIdAndTrackId(any(), any())).willReturn(false);
        given(playlistTrackRepository.findMaxPosition(PLAYLIST_ID)).willReturn(lastPosition);
        given(playlistTrackRepository.saveAndFlush(any(PlaylistTrack.class))).willAnswer(inv -> inv.getArgument(0));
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
