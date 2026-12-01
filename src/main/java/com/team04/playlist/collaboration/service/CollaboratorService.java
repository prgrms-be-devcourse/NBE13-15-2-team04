package com.team04.playlist.collaboration.service;

import com.team04.playlist.collaboration.dto.CollaboratorResponse;
import com.team04.playlist.collaboration.repository.CollaboratorRepository;
import com.team04.playlist.global.exception.BusinessException;
import com.team04.playlist.global.exception.ErrorCode;
import com.team04.playlist.playlist.entity.Playlist;
import com.team04.playlist.playlist.service.PlaylistAccessChecker;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CollaboratorService {

    private final PlaylistAccessChecker accessChecker;
    private final CollaboratorRepository collaboratorRepository;

    // Collaborator 목록. 플레이리스트를 볼 수 있으면 누구나 (비공개면 OWNER·COLLABORATOR만)
    public List<CollaboratorResponse> getCollaborators(Long playlistId, Long userId) {
        accessChecker.getViewable(playlistId, userId);
        return collaboratorRepository.findAllByPlaylistIdOrderByIdAsc(playlistId).stream()
                .map(CollaboratorResponse::from)
                .toList();
    }

    // 강등(OWNER가 작업 권한을 뺌) 또는 나가기(작업자 본인)
    @Transactional
    public void removeCollaborator(Long playlistId, Long targetUserId, Long userId) {
        if (userId == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        Playlist playlist = accessChecker.getViewable(playlistId, userId);

        // Owner도 아니고 본인도 아니면 403
        if (!playlist.isOwnedBy(userId) && !userId.equals(targetUserId)) {
            throw new BusinessException(ErrorCode.NOT_PLAYLIST_OWNER);
        }
        // 대상이 Collaborator가 아니면 404
        if (collaboratorRepository.deleteByPlaylistIdAndUserId(playlistId, targetUserId) == 0) {
            throw new BusinessException(ErrorCode.COLLABORATOR_NOT_FOUND);
        }
    }
}