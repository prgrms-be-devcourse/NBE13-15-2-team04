package com.team04.playlist.playlist.service;

import com.team04.playlist.collaboration.service.CollaboratorReaderService;
import com.team04.playlist.global.exception.BusinessException;
import com.team04.playlist.global.exception.ErrorCode;
import com.team04.playlist.global.response.PageResponse;
import com.team04.playlist.playlist.dto.PlaylistCreateRequest;
import com.team04.playlist.playlist.dto.PlaylistResponse;
import com.team04.playlist.playlist.dto.PlaylistSort;
import com.team04.playlist.playlist.dto.PlaylistSummaryResponse;
import com.team04.playlist.playlist.dto.PlaylistUpdateRequest;
import com.team04.playlist.playlist.entity.Playlist;
import com.team04.playlist.playlist.repository.PlaylistRepository;
import com.team04.playlist.user.service.UserService;
import com.team04.playlist.user.entity.User;
import jakarta.persistence.EntityManager;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class PlaylistService {

    private static final int MAX_PAGE_SIZE = 50;

    private final PlaylistRepository playlistRepository;
    private final PlaylistAccessChecker accessChecker;
    private final UserService userService;
    private final EntityManager entityManager;
    private final CollaboratorReaderService collaboratorReaderService;

    public PlaylistResponse create(Long userId, PlaylistCreateRequest request) {
        // 로그인 확인, 아니면 -> 401
        if (userId == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        // 유저가 있는지 확인, 없으면 -> 404 USER_NOT_FOUND
        userService.getUserSummary(userId);
        // 유저 엔티티 받아서 할당
        User owner = entityManager.getReference(User.class, userId);
        Playlist playlist = Playlist.create(owner, request.title(), request.description(), request.isPublicOrDefault());
        return PlaylistResponse.from(playlistRepository.save(playlist));
    }

    public PlaylistResponse update(Long playlistId, Long userId, PlaylistUpdateRequest request) {
        // 권한 검사기, PlaylistAccessChecker
        Playlist playlist = accessChecker.getOwned(playlistId, userId);
        playlist.update(
                orElse(request.title(), playlist.getTitle()),
                orElse(request.description(), playlist.getDescription()),
                orElse(request.isPublic(), playlist.isPublic()));
        return PlaylistResponse.from(playlist);
    }

    public void delete(Long playlistId, Long userId) {
        Playlist playlist = accessChecker.getOwned(playlistId, userId);
        playlist.softDelete();
    }

    // 플리 목록
    @Transactional(readOnly = true)
    public PageResponse<PlaylistSummaryResponse> getPublicPlaylists(PlaylistSort sort, int page, int size) {
        PageRequest pageRequest = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE), sort.toSort());
        return PageResponse.from(playlistRepository.findByIsPublicTrueAndDeletedAtIsNull(pageRequest)
                        .map(PlaylistSummaryResponse::from));
    }

    // 랭킹용 좋아요 Top 100. 공개·삭제 안 된 것만, 좋아요 많은 순 → 최신 순 → id 순 (공개 목록 likes 정렬과 같음)
    // 한 번에 조회해야 중간에 순위가 바뀌어도 빠지거나 겹치는 항목이 없다
    @Transactional(readOnly = true)
    public List<PlaylistSummaryResponse> getTop100LikedPublicPlaylists() {
        return playlistRepository.findTop100ByIsPublicTrueAndDeletedAtIsNull(PlaylistSort.LIKES.toSort()).stream()
                .map(PlaylistSummaryResponse::from)
                .toList();
    }

    // 보관함용 목록, 받은 id 중 나에게 보이는 것(공개, 내가 작업권한을 가진 비공개)만 id 순으로
    @Transactional(readOnly = true)
    public PageResponse<PlaylistSummaryResponse> getVisiblePlaylistsByIds(Long userId, List<Long> playlistIds, int page, int size) {
        PageRequest pageRequest = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE), Sort.by(Sort.Direction.ASC, "id"));
        if (playlistIds == null || playlistIds.isEmpty()) {
            return PageResponse.from(Page.empty(pageRequest));
        }

        List<Long> collaboratingIds = userId == null
                ? List.of()
                : collaboratorReaderService.getCollaboratingPlaylistIds(userId, playlistIds);
        return PageResponse.from(playlistRepository.findVisibleByIds(playlistIds, userId, collaboratingIds, pageRequest)
                .map(PlaylistSummaryResponse::from));
    }

    // 내가 만든 목록. 비공개 포함, 삭제된 것 제외, id 순
    @Transactional(readOnly = true)
    public PageResponse<PlaylistSummaryResponse> getOwnedPlaylists(Long ownerId, int page, int size) {
        PageRequest pageRequest = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE),
                Sort.by(Sort.Direction.ASC, "id"));
        return PageResponse.from(playlistRepository.findByOwnerIdAndDeletedAtIsNull(ownerId, pageRequest)
                .map(PlaylistSummaryResponse::from));
    }

    private static <T> T orElse(T value, T current) {
        return value != null ? value : current;
    }
}