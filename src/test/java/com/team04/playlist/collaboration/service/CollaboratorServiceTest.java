package com.team04.playlist.collaboration.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.team04.playlist.collaboration.dto.CollaboratorResponse;
import com.team04.playlist.collaboration.entity.Collaborator;
import com.team04.playlist.collaboration.repository.CollaboratorRepository;
import com.team04.playlist.global.exception.BusinessException;
import com.team04.playlist.global.exception.ErrorCode;
import com.team04.playlist.playlist.entity.Playlist;
import com.team04.playlist.playlist.service.PlaylistAccessChecker;
import com.team04.playlist.user.entity.Provider;
import com.team04.playlist.user.entity.User;
import java.util.List;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class CollaboratorServiceTest {

    private static final Long PLAYLIST_ID = 10L;
    private static final Long OWNER_ID = 1L;
    private static final Long COLLABORATOR_ID = 2L;
    private static final Long OTHER_ID = 3L;

    private final PlaylistAccessChecker accessChecker = mock(PlaylistAccessChecker.class);
    private final CollaboratorRepository collaboratorRepository = mock(CollaboratorRepository.class);
    private final CollaboratorService collaboratorService = new CollaboratorService(accessChecker, collaboratorRepository);

    private final User owner = newUser(OWNER_ID);
    private final Playlist playlist = newPlaylist();

    @Test
    @DisplayName("목록: 볼 수 있으면 공동작업자의 id·닉네임을 들어온 순서대로")
    void getCollaborators() {
        given(accessChecker.getViewable(PLAYLIST_ID, null)).willReturn(playlist);
        given(collaboratorRepository.findAllByPlaylistIdOrderByIdAsc(PLAYLIST_ID)).willReturn(List.of(
                Collaborator.create(playlist, newUser(COLLABORATOR_ID), owner),
                Collaborator.create(playlist, newUser(OTHER_ID), owner)));

        List<CollaboratorResponse> response = collaboratorService.getCollaborators(PLAYLIST_ID, null);

        assertThat(response).extracting("userId").containsExactly(COLLABORATOR_ID, OTHER_ID);
        assertThat(response).extracting("nickname").containsExactly("user2", "user3");
    }

    @Test
    @DisplayName("목록: 볼 수 없는 비공개 → 검사기 예외 그대로, 조회 안 함")
    void getCollaboratorsOfPrivatePlaylist() {
        given(accessChecker.getViewable(PLAYLIST_ID, OTHER_ID)).willThrow(new BusinessException(ErrorCode.PRIVATE_PLAYLIST));

        assertError(() -> collaboratorService.getCollaborators(PLAYLIST_ID, OTHER_ID), ErrorCode.PRIVATE_PLAYLIST);
        verify(collaboratorRepository, never()).findAllByPlaylistIdOrderByIdAsc(anyLong());
    }

    @Test
    @DisplayName("강등: OWNER가 공동작업자를 뺌")
    void removeByOwner() {
        given(accessChecker.getViewable(PLAYLIST_ID, OWNER_ID)).willReturn(playlist);
        given(collaboratorRepository.deleteByPlaylistIdAndUserId(PLAYLIST_ID, COLLABORATOR_ID)).willReturn(1);

        collaboratorService.removeCollaborator(PLAYLIST_ID, COLLABORATOR_ID, OWNER_ID);

        verify(collaboratorRepository).deleteByPlaylistIdAndUserId(PLAYLIST_ID, COLLABORATOR_ID);
    }

    @Test
    @DisplayName("나가기: 공동작업자 본인이 나감")
    void leaveByCollaborator() {
        given(accessChecker.getViewable(PLAYLIST_ID, COLLABORATOR_ID)).willReturn(playlist);
        given(collaboratorRepository.deleteByPlaylistIdAndUserId(PLAYLIST_ID, COLLABORATOR_ID)).willReturn(1);

        collaboratorService.removeCollaborator(PLAYLIST_ID, COLLABORATOR_ID, COLLABORATOR_ID);

        verify(collaboratorRepository).deleteByPlaylistIdAndUserId(PLAYLIST_ID, COLLABORATOR_ID);
    }

    @Test
    @DisplayName("강등: OWNER도 본인도 아니면 403 NOT_PLAYLIST_OWNER, 삭제 안 함")
    void removeByOther() {
        given(accessChecker.getViewable(PLAYLIST_ID, OTHER_ID)).willReturn(playlist);

        assertError(() -> collaboratorService.removeCollaborator(PLAYLIST_ID, COLLABORATOR_ID, OTHER_ID),
                ErrorCode.NOT_PLAYLIST_OWNER);
        verify(collaboratorRepository, never()).deleteByPlaylistIdAndUserId(anyLong(), anyLong());
    }

    @Test
    @DisplayName("강등: 대상이 공동작업자가 아니면 404 COLLABORATOR_NOT_FOUND")
    void removeNotCollaborator() {
        given(accessChecker.getViewable(PLAYLIST_ID, OWNER_ID)).willReturn(playlist);
        given(collaboratorRepository.deleteByPlaylistIdAndUserId(PLAYLIST_ID, OTHER_ID)).willReturn(0);

        assertError(() -> collaboratorService.removeCollaborator(PLAYLIST_ID, OTHER_ID, OWNER_ID),
                ErrorCode.COLLABORATOR_NOT_FOUND);
    }

    @Test
    @DisplayName("강등·나가기: 비로그인 → 401 UNAUTHORIZED, 검사·삭제 안 함")
    void removeWithoutLogin() {
        assertError(() -> collaboratorService.removeCollaborator(PLAYLIST_ID, COLLABORATOR_ID, null),
                ErrorCode.UNAUTHORIZED);
        verify(accessChecker, never()).getViewable(anyLong(), anyLong());
        verify(collaboratorRepository, never()).deleteByPlaylistIdAndUserId(anyLong(), anyLong());
    }


    // OWNER_ID가 만든 10번 플레이리스트. id는 DB가 채우는 값이라 테스트에서는 직접 넣는다
    private Playlist newPlaylist() {
        Playlist playlist = Playlist.create(owner, "제목", null, true);
        ReflectionTestUtils.setField(playlist, "id", PLAYLIST_ID);
        return playlist;
    }

    private static User newUser(Long id) {
        User user = User.builder().provider(Provider.KAKAO).providerId(String.valueOf(id)).nickname("user" + id).build();
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }

    private void assertError(ThrowingCallable call, ErrorCode expected) {
        assertThatThrownBy(call)
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(expected);
    }
}