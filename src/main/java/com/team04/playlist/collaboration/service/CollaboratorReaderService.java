package com.team04.playlist.collaboration.service;

import com.team04.playlist.collaboration.repository.CollaboratorRepository;
import java.util.Collection;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// 편집 권한을 갖고 있는지만 읽음
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CollaboratorReaderService {

    private final CollaboratorRepository collaboratorRepository;

    public boolean isCollaborator(Long playlistId, Long userId) {
        return collaboratorRepository.existsByPlaylistIdAndUserId(playlistId, userId);
    }

    public List<Long> getCollaboratingPlaylistIds(Long userId, Collection<Long> playlistIds) {
        return collaboratorRepository.findPlaylistIdsByUserIdAndPlaylistIdIn(userId, playlistIds);
    }

    // 내가 편집자로 참여 중인 플레이리스트 id 전체
    public List<Long> getCollaboratingPlaylistIds(Long userId) {
        return collaboratorRepository.findPlaylistIdsByUserId(userId);
    }
}
