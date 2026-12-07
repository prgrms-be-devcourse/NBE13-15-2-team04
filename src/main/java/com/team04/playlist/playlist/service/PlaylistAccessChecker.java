package com.team04.playlist.playlist.service;

import com.team04.playlist.collaboration.service.CollaboratorReaderService;
import com.team04.playlist.global.exception.BusinessException;
import com.team04.playlist.global.exception.ErrorCode;
import com.team04.playlist.playlist.entity.Playlist;
import com.team04.playlist.playlist.entity.PlaylistRole;
import com.team04.playlist.playlist.repository.PlaylistRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;


// 검사 흐름 401 -> 404 -> 403 -> 403
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PlaylistAccessChecker {

    private final PlaylistRepository playlistRepository;
    private final CollaboratorReaderService collaboratorReaderService;

    // 조회, 비공개+비로그인 -> 401
    public Playlist getViewable(Long playlistId, Long userId) {
        Playlist playlist = findActive(playlistId);
        checkViewable(playlist, userId);
        return playlist;
    }

    // 조회 권한 + 플레이리스트 행 비관적 락 (좋아요 등록용)
    // 좋아요 INSERT 의 FK 검사(S 락)와 like_count UPDATE(X 락)가 엇갈려 생기는 데드락을 막기 위해 X 락을 먼저 잡는다
    // 잠금은 호출한 쪽 트랜잭션이 끝날 때 풀리므로, 트랜잭션 밖에서 부르면 바로 예외가 나도록 MANDATORY
    @Transactional(propagation = Propagation.MANDATORY)
    public Playlist getViewableWithLock(Long playlistId, Long userId) {
        Playlist playlist = findActiveForUpdate(playlistId);
        checkViewable(playlist, userId);
        return playlist;
    }

    // 조회 + 역할. 상세 조회처럼 역할도 필요할 때 쓴다 (역할을 한 번만 계산해서 Collaborator 확인 쿼리가 두 번 나가지 않게)
    public ViewablePlaylist getViewableWithRole(Long playlistId, Long userId) {
        Playlist playlist = findActive(playlistId);
        PlaylistRole role = resolveRole(playlist, userId);

        if (!playlist.isPublic()) {
            checkPrivateViewer(playlist, userId, role);
        }
        return new ViewablePlaylist(playlist, role);
    }

    // 수정(편집) 권한 조회, X -> 403
    public Playlist getEditable(Long playlistId, Long userId) {
        requireLogin(userId);
        Playlist playlist = findActive(playlistId);
        PlaylistRole role = resolveRole(playlist, userId);
        checkPrivateAccess(playlist, role);

        if (role == PlaylistRole.VIEWER) {
            throw new BusinessException(ErrorCode.NOT_PLAYLIST_EDITOR);
        }
        return playlist;
    }

    // 수정(편집) 권한 조회 + 플레이리스트 행 비관적 락 (트랙 추가·삭제·순서 변경용)
    // 잠금은 호출한 쪽 트랜잭션이 끝날 때 풀리므로, 트랜잭션 밖에서 부르면 바로 예외가 나도록 MANDATORY
    @Transactional(propagation = Propagation.MANDATORY)
    public Playlist getEditableWithLock(Long playlistId, Long userId) {
        requireLogin(userId);
        Playlist playlist = playlistRepository.findByIdForUpdate(playlistId)
                .orElseThrow(() -> new BusinessException(ErrorCode.PLAYLIST_NOT_FOUND));
        PlaylistRole role = resolveRole(playlist, userId);
        checkPrivateAccess(playlist, role);

        if (role == PlaylistRole.VIEWER) {
            throw new BusinessException(ErrorCode.NOT_PLAYLIST_EDITOR);
        }
        return playlist;
    }

    // 관리 권한 조회, X -> 403
    public Playlist getOwned(Long playlistId, Long userId) {
        requireLogin(userId);
        return checkOwned(findActive(playlistId), userId);
    }

    // 관리 권한 조회 + 플레이리스트 행 비관적 락 (초대 링크 생성처럼 "있나 확인 -> 없으면 저장"을 하나씩 처리해야 할 때)
    // 잠금은 호출한 쪽 트랜잭션이 끝날 때 풀리므로, 트랜잭션 밖에서 부르면 바로 예외가 나도록 MANDATORY
    @Transactional(propagation = Propagation.MANDATORY)
    public Playlist getOwnedWithLock(Long playlistId, Long userId) {
        requireLogin(userId);
        Playlist playlist = playlistRepository.findByIdForUpdate(playlistId)
                .orElseThrow(() -> new BusinessException(ErrorCode.PLAYLIST_NOT_FOUND));
        return checkOwned(playlist, userId);
    }

    // 권한 검사 없이 존재 유무만, 없을경우 -> 404
    public Playlist getActive(Long playlistId) {
        return findActive(playlistId);
    }

    // 권한 검사 없이 존재 유무만 + 행 비관적 락 (좋아요 취소용). 없거나 삭제됨 -> 404
    // 비공개로 바뀐 플레이리스트도 취소는 가능해야 하므로 공개 여부는 보지 않는다
    @Transactional(propagation = Propagation.MANDATORY)
    public Playlist getActiveWithLock(Long playlistId) {
        return findActiveForUpdate(playlistId);
    }

    // return 권한
    public PlaylistRole resolveRole(Playlist playlist, Long userId) {
        if (userId == null) {
            return PlaylistRole.VIEWER;
        }
        if (playlist.isOwnedBy(userId)) {
            return PlaylistRole.OWNER;
        }
        if (collaboratorReaderService.isCollaborator(playlist.getId(), userId)) {
            return PlaylistRole.COLLABORATOR;
        }
        return PlaylistRole.VIEWER;

    }

    // 로그인 유무 401
    private void requireLogin(Long userId) {
        if (userId == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
    }

    // 플리 존재 유무, 없을경우 -> 404
    private Playlist findActive(Long playlistId) {
        return playlistRepository.findByIdAndDeletedAtIsNull(playlistId)
                .orElseThrow(() -> new BusinessException(ErrorCode.PLAYLIST_NOT_FOUND));
    }

    // 비공개 플레이리스트 조회 확인 (getViewable, getViewableWithRole 공통). 비로그인 401 -> 작업자 아님 403
    private void checkPrivateViewer(Playlist playlist, Long userId, PlaylistRole role) {
        if (userId == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        checkPrivateAccess(playlist, role);
    }

    // 관리 권한 확인 (getOwned, getOwnedWithLock 공통). 비공개 403 -> 역할 403 순서
    private Playlist checkOwned(Playlist playlist, Long userId) {
        PlaylistRole role = resolveRole(playlist, userId);
        checkPrivateAccess(playlist, role);

        if (role != PlaylistRole.OWNER) {
            throw new BusinessException(ErrorCode.NOT_PLAYLIST_OWNER);
        }
        return playlist;
    }

    // 플리 존재 유무 + 행 잠금 (SELECT ... FOR UPDATE), 없을경우 -> 404
    private Playlist findActiveForUpdate(Long playlistId) {
        return playlistRepository.findByIdForUpdate(playlistId)
                .orElseThrow(() -> new BusinessException(ErrorCode.PLAYLIST_NOT_FOUND));
    }

    // 조회 가능 여부: 공개면 통과, 비공개면 비로그인 401 / 작업자 아님 403
    private void checkViewable(Playlist playlist, Long userId) {
        if (playlist.isPublic()) {
            return;
        }
        if (userId == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        checkPrivateAccess(playlist, resolveRole(playlist, userId));
    }

    // 비공개인데 작업자 아닐경우 -> 403
    private void checkPrivateAccess(Playlist playlist, PlaylistRole role) {
        if (!playlist.isPublic() && role == PlaylistRole.VIEWER) {
            throw new BusinessException(ErrorCode.PRIVATE_PLAYLIST);
        }
    }




}
