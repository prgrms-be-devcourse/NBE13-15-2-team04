package com.team04.playlist.like.service;

import com.team04.playlist.global.exception.BusinessException;
import com.team04.playlist.global.exception.ErrorCode;
import com.team04.playlist.like.dto.LikeResponse;
import com.team04.playlist.like.repository.PlaylistLikeRepository;
import com.team04.playlist.playlist.entity.Playlist;
import com.team04.playlist.playlist.service.PlaylistAccessChecker;
import com.team04.playlist.playlist.service.PlaylistLikeCounter;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;


@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LikeService {

    private final PlaylistLikeRepository playlistLikeRepository;
    private final PlaylistAccessChecker playlistAccessChecker;
    private final PlaylistLikeCounter playlistLikeCounter;

    //좋아요 등록: 401 → 404 → 403 → 등록
    //플레이리스트 행을 먼저 잠가(X 락) 같은 플레이리스트의 좋아요·취소를 차례로 처리한다.
    //잠그지 않으면 INSERT 의 FK 검사(S 락)와 like_count UPDATE(X 락)가 엇갈려 MySQL 에서 데드락이 난다.
    @Transactional
    public LikeResponse like(Long userId, Long playlistId) {
        requireLogin(userId);
        Playlist playlist = playlistAccessChecker.getViewableWithLock(playlistId, userId);

        int inserted = playlistLikeRepository.insertIgnore(userId, playlistId);
        if (inserted == 1) {
            int likeCount = playlistLikeCounter.increaseLikeCount(playlistId);
            return LikeResponse.of(playlistId, true, likeCount);
        }

        //이미 좋아요 상태
        return LikeResponse.of(playlistId, true, playlist.getLikeCount());
    }

    //좋아요 취소: 401 → 404 → 취소. 비공개로 바뀐 플레이리스트도 취소는 가능해야 하므로 공개 여부는 보지 않는다.
    //삭제된 플레이리스트는 사용자에게 보이지 않으므로 404. 좋아요와 같은 이유로 플레이리스트 행을 먼저 잠근다.
    @Transactional
    public void unlike(Long userId, Long playlistId) {
        requireLogin(userId);
        playlistAccessChecker.getActiveWithLock(playlistId);

        int deleted = playlistLikeRepository.deleteByUserIdAndPlaylistId(userId, playlistId);
        if (deleted == 1) {
            //실제로 지워졌을 때만 -1
            playlistLikeCounter.decreaseLikeCount(playlistId);
        }
    }

    //플레이리스트 상세 조회용
    public boolean isLiked(Long userId, Long playlistId) {
        if (userId == null) {
            return false;
        }
        return playlistLikeRepository.existsByUserIdAndPlaylistId(userId, playlistId);
    }

    private void requireLogin(Long userId) {
        if (userId == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
    }
}
