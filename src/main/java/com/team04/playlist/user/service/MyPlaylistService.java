package com.team04.playlist.user.service;

import com.team04.playlist.collaboration.service.CollaboratorReaderService;
import com.team04.playlist.global.response.PageResponse;
import com.team04.playlist.playlist.dto.PlaylistSummaryResponse;
import com.team04.playlist.playlist.service.PlaylistService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 내 목록(내가 만든·참여 중인 플레이리스트)을 조립하는 상위 서비스.
 * 여러 도메인(playlist, collaboration)을 엮는 규칙은 여기서만 다루고, 각 도메인의 서비스만 호출한다.
 * PlaylistService가 UserService를 참조하므로 UserService는 PlaylistService를 참조하지 않는다.
 * (의존 방향: MyPlaylistService → playlist, collaboration → user)
 *
 * TODO: 내 목록에는 비공개 플레이리스트도 섞여 있어 화면에서 구분할 수 있도록
 *       PlaylistSummaryResponse에 공개 여부(isPublic)가 필요하다. (playlist 담당자가 추가 예정)
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MyPlaylistService {

    private final PlaylistService playlistService;
    private final CollaboratorReaderService collaboratorReaderService;

    // 내가 만든 플레이리스트 (비공개 포함)
    public PageResponse<PlaylistSummaryResponse> getMyPlaylists(Long userId, int page, int size) {
        return playlistService.getOwnedPlaylists(userId, page, size);
    }

    // 내가 편집자로 참여 중인 플레이리스트 (비공개 포함, 삭제된 것 제외)
    // 참여 중인 id를 collaboration에서 가져와, playlist가 나에게 보이는 것만 골라 페이징한다.
    public PageResponse<PlaylistSummaryResponse> getMyCollaborations(Long userId, int page, int size) {
        List<Long> playlistIds = collaboratorReaderService.getCollaboratingPlaylistIds(userId);
        return playlistService.getVisiblePlaylistsByIds(userId, playlistIds, page, size);
    }
}
