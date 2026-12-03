package com.team04.playlist.playlist.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.team04.playlist.collaboration.service.CollaboratorReaderService;
import com.team04.playlist.global.exception.BusinessException;
import com.team04.playlist.global.exception.ErrorCode;
import com.team04.playlist.like.service.LikeService;
import com.team04.playlist.playlist.dto.PlaylistCreateRequest;
import com.team04.playlist.playlist.dto.PlaylistDetailResponse;
import com.team04.playlist.playlist.dto.PlaylistResponse;
import com.team04.playlist.playlist.dto.PlaylistSort;
import com.team04.playlist.playlist.dto.PlaylistUpdateRequest;
import com.team04.playlist.playlist.entity.Playlist;
import com.team04.playlist.playlist.entity.PlaylistRole;
import com.team04.playlist.playlist.repository.PlaylistRepository;
import com.team04.playlist.track.dto.PlaylistTrackResponse;
import com.team04.playlist.track.service.TrackService;
import com.team04.playlist.user.service.UserService;
import com.team04.playlist.user.entity.Provider;
import com.team04.playlist.user.entity.User;
import jakarta.persistence.EntityManager;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.test.util.ReflectionTestUtils;


class PlaylistServiceTest {

    private static final Long PLAYLIST_ID = 10L;
    private static final Long OWNER_ID = 1L;

    private final PlaylistRepository playlistRepository = mock(PlaylistRepository.class);
    private final PlaylistAccessChecker accessChecker = mock(PlaylistAccessChecker.class);
    private final UserService userService = mock(UserService.class);
    private final EntityManager entityManager = mock(EntityManager.class);
    private final CollaboratorReaderService collaboratorReaderService = mock(CollaboratorReaderService.class);
    private final LikeService likeService = mock(LikeService.class);
    private final TrackService trackService = mock(TrackService.class);
    private final PlaylistService playlistService =
            new PlaylistService(playlistRepository, accessChecker, userService, entityManager, collaboratorReaderService,
                    likeService, trackService);

    private final User owner = newUser(OWNER_ID);

    @Test
    @DisplayName("생성: 소유자 = 요청자, isPublic 생략 시 true")
    void create() {
        given(entityManager.getReference(User.class, OWNER_ID)).willReturn(owner);
        given(playlistRepository.save(any(Playlist.class))).willAnswer(invocation -> invocation.getArgument(0));

        PlaylistResponse response = playlistService.create(OWNER_ID, new PlaylistCreateRequest("제목", null, null));

        assertThat(response.ownerId()).isEqualTo(OWNER_ID);
        assertThat(response.ownerNickname()).isEqualTo("user1");
        assertThat(response.title()).isEqualTo("제목");
        assertThat(response.isPublic()).isTrue();
        assertThat(response.likeCount()).isZero();
    }

    @Test
    @DisplayName("생성: 비로그인 → 401 UNAUTHORIZED, 저장 안 함")
    void createWithoutLogin() {
        assertThatThrownBy(() -> playlistService.create(null, new PlaylistCreateRequest("제목", null, true)))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.UNAUTHORIZED);
        verify(playlistRepository, never()).save(any());
    }

    @Test
    @DisplayName("생성: 없는 사용자 → 404 USER_NOT_FOUND, 저장 안 함")
    void createWithUnknownUser() {
        given(userService.getUserSummary(99L)).willThrow(new BusinessException(ErrorCode.USER_NOT_FOUND));

        assertThatThrownBy(() -> playlistService.create(99L, new PlaylistCreateRequest("제목", null, true)))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.USER_NOT_FOUND);
        verify(playlistRepository, never()).save(any());
    }

    @Test
    @DisplayName("수정: 보낸 값만 변경, null 값 유지")
    void updateOnlySentFields() {
        Playlist playlist = givenOwnedPlaylist("제목", "설명", false);

        PlaylistResponse response = playlistService.update(PLAYLIST_ID, OWNER_ID, new PlaylistUpdateRequest(null, null, true));

        assertThat(response.title()).isEqualTo("제목");
        assertThat(response.description()).isEqualTo("설명");
        assertThat(response.isPublic()).isTrue();
        assertThat(playlist.isPublic()).isTrue();
    }

    @Test
    @DisplayName("수정: OWNER 아님 → 403 NOT_PLAYLIST_OWNER")
    void updateByNotOwner() {
        given(accessChecker.getOwned(PLAYLIST_ID, 2L)).willThrow(new BusinessException(ErrorCode.NOT_PLAYLIST_OWNER));

        assertThatThrownBy(() -> playlistService.update(PLAYLIST_ID, 2L, new PlaylistUpdateRequest("수정된 제목", null, null)))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.NOT_PLAYLIST_OWNER);
    }

    @Test
    @DisplayName("삭제: 소프트 삭제, repository.delete 호출 안 함")
    void delete() {
        Playlist playlist = givenOwnedPlaylist("제목", null, true);

        playlistService.delete(PLAYLIST_ID, OWNER_ID);

        assertThat(playlist.isDeleted()).isTrue();
        verify(playlistRepository, never()).delete(any());
    }

    @Test
    @DisplayName("공개 목록: 좋아요순 정렬 전달, size 100 → 50")
    void getPublicPlaylists() {
        Playlist playlist = Playlist.create(owner, "제목", null, true);
        ReflectionTestUtils.setField(playlist, "id", PLAYLIST_ID);
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        given(playlistRepository.findByIsPublicTrueAndDeletedAtIsNull(pageable.capture()))
                .willAnswer(invocation -> new PageImpl<>(List.of(playlist), invocation.getArgument(0), 1));

        var response = playlistService.getPublicPlaylists(PlaylistSort.LIKES, 0, 100);

        assertThat(pageable.getValue().getPageSize()).isEqualTo(50);
        assertThat(pageable.getValue().getSort()).isEqualTo(PlaylistSort.LIKES.toSort());
        assertThat(response.content()).extracting("playlistId").containsExactly(PLAYLIST_ID);
        assertThat(response.size()).isEqualTo(50);
        assertThat(response.hasNext()).isFalse();
    }

    @Test
    @DisplayName("제목 검색: 앞뒤 공백 제거, 소문자로, %·_·!는 글자 그대로 찾게 !를 붙여 '%검색어%'로")
    void searchPublicPlaylists() {
        given(playlistRepository.searchPublicByTitle(any(), any()))
                .willAnswer(invocation -> new PageImpl<>(List.of(), invocation.getArgument(1), 0));

        playlistService.searchPublicPlaylists("  100%_Ab! ", PlaylistSort.LATEST, 0, 20);

        verify(playlistRepository).searchPublicByTitle(eq("%100!%!_ab!!%"), any(Pageable.class));
    }

    @Test
    @DisplayName("보관함용 목록: 내가 공동작업자인 id도 함께 넘김, id 오름차순, size 100 → 50, 내 비공개는 isPublic false")
    void getVisiblePlaylistsByIds() {
        Playlist playlist = Playlist.create(owner, "제목", null, false);
        ReflectionTestUtils.setField(playlist, "id", PLAYLIST_ID);
        List<Long> ids = List.of(PLAYLIST_ID, 20L);
        given(collaboratorReaderService.getCollaboratingPlaylistIds(OWNER_ID, ids)).willReturn(List.of(20L));
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        given(playlistRepository.findVisibleByIds(eq(ids), eq(OWNER_ID), eq(List.of(20L)), pageable.capture()))
                .willAnswer(invocation -> new PageImpl<>(List.of(playlist), invocation.getArgument(3), 1));

        var response = playlistService.getVisiblePlaylistsByIds(OWNER_ID, ids, 0, 100);

        assertThat(pageable.getValue().getPageSize()).isEqualTo(50);
        assertThat(pageable.getValue().getSort()).isEqualTo(Sort.by(Sort.Direction.ASC, "id"));
        assertThat(response.content()).extracting("playlistId").containsExactly(PLAYLIST_ID);
        assertThat(response.content()).extracting("isPublic").containsExactly(false);
        assertThat(response.totalElements()).isEqualTo(1);
    }

    @Test
    @DisplayName("보관함용 목록: 빈 id 목록 → 조회 없이 빈 페이지")
    void getVisiblePlaylistsByEmptyIds() {
        var response = playlistService.getVisiblePlaylistsByIds(OWNER_ID, List.of(), 0, 20);

        assertThat(response.content()).isEmpty();
        assertThat(response.totalElements()).isZero();
        assertThat(response.hasNext()).isFalse();
        verify(collaboratorReaderService, never()).getCollaboratingPlaylistIds(any(), any());
        verify(playlistRepository, never()).findVisibleByIds(any(), any(), any(), any());
    }

    @Test
    @DisplayName("보관함용 목록: 비로그인 → 공동작업자 조회 없이 공개만")
    void getVisiblePlaylistsByIdsWithoutLogin() {
        List<Long> ids = List.of(PLAYLIST_ID);
        given(playlistRepository.findVisibleByIds(any(), any(), any(), any()))
                .willAnswer(invocation -> Page.empty(invocation.getArgument(3)));

        playlistService.getVisiblePlaylistsByIds(null, ids, 0, 20);

        verify(collaboratorReaderService, never()).getCollaboratingPlaylistIds(any(), any());
        verify(playlistRepository).findVisibleByIds(eq(ids), isNull(), eq(List.of()), any());
    }

    @Test
    @DisplayName("상세: 비로그인이면 VIEWER, 좋아요 false, 곡 목록 포함")
    void getDetailWithoutLogin() {
        Playlist playlist = newPlaylist(true);
        given(accessChecker.getViewable(PLAYLIST_ID, null)).willReturn(playlist);
        given(accessChecker.resolveRole(playlist, null)).willReturn(PlaylistRole.VIEWER);
        given(trackService.getPlaylistTracks(PLAYLIST_ID)).willReturn(List.of(
                new PlaylistTrackResponse(5L, 1, 990001L, "곡 제목", "가수", "앨범", null, null, 180000, 1L, null)));

        PlaylistDetailResponse response = playlistService.getDetail(PLAYLIST_ID, null);

        assertThat(response.playlistId()).isEqualTo(PLAYLIST_ID);
        assertThat(response.ownerNickname()).isEqualTo("user1");
        assertThat(response.myRole()).isEqualTo(PlaylistRole.VIEWER);
        assertThat(response.liked()).isFalse();
        assertThat(response.tracks()).extracting("trackId").containsExactly(5L);
    }

    @Test
    @DisplayName("상세: Owner가 좋아요한 상태면 myRole OWNER, liked true")
    void getDetailByOwner() {
        Playlist playlist = newPlaylist(false);
        given(accessChecker.getViewable(PLAYLIST_ID, OWNER_ID)).willReturn(playlist);
        given(accessChecker.resolveRole(playlist, OWNER_ID)).willReturn(PlaylistRole.OWNER);
        given(likeService.isLiked(OWNER_ID, PLAYLIST_ID)).willReturn(true);
        given(trackService.getPlaylistTracks(PLAYLIST_ID)).willReturn(List.of());

        PlaylistDetailResponse response = playlistService.getDetail(PLAYLIST_ID, OWNER_ID);

        assertThat(response.myRole()).isEqualTo(PlaylistRole.OWNER);
        assertThat(response.liked()).isTrue();
        assertThat(response.isPublic()).isFalse();
    }

    @Test
    @DisplayName("상세: 볼 수 없는 비공개 → 검사기 예외 그대로, 좋아요·곡 조회 안 함")
    void getDetailOfPrivatePlaylist() {
        given(accessChecker.getViewable(PLAYLIST_ID, 3L)).willThrow(new BusinessException(ErrorCode.PRIVATE_PLAYLIST));

        assertThatThrownBy(() -> playlistService.getDetail(PLAYLIST_ID, 3L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.PRIVATE_PLAYLIST);
        verify(likeService, never()).isLiked(any(), any());
        verify(trackService, never()).getPlaylistTracks(any());
    }

    // OWNER_ID가 만든 10번 플레이리스트 (검사기 설정 없이 객체만)
    private Playlist newPlaylist(boolean isPublic) {
        Playlist playlist = Playlist.create(owner, "제목", null, isPublic);
        ReflectionTestUtils.setField(playlist, "id", PLAYLIST_ID);
        return playlist;
    }

    // OWNER_ID가 만든 10번 플레이리스트를 검사기가 통과시켜 주도록 설정한다
    private Playlist givenOwnedPlaylist(String title, String description, boolean isPublic) {
        Playlist playlist = Playlist.create(owner, title, description, isPublic);
        ReflectionTestUtils.setField(playlist, "id", PLAYLIST_ID);
        given(accessChecker.getOwned(PLAYLIST_ID, OWNER_ID)).willReturn(playlist);
        return playlist;
    }

    // id는 DB가 채우는 값이라 테스트에서는 직접 넣는다
    private static User newUser(Long id) {
        User user = User.builder().provider(Provider.KAKAO).providerId(String.valueOf(id)).nickname("user" + id).build();
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }
}