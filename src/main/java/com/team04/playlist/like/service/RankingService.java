package com.team04.playlist.like.service;

import com.team04.playlist.like.dto.RankingPlaylistResponse;
import com.team04.playlist.like.dto.RankingResponse;
import com.team04.playlist.playlist.service.PlaylistService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class RankingService {

    public static final String CACHE_NAME = "ranking";
    //SpEL 문자열이라 작은따옴표까지 포함. 캐시 지우기(@CacheEvict)에서도 같은 상수를 쓴다
    public static final String CACHE_KEY = "'top100'";

    private final PlaylistService playlistService;

    //좋아요 Top 100 (공개·삭제 안 된 것만, 좋아요 많은 순 → 최신 순 → id 순)
    //Redis 에 30초(RedisConfig 의 랭킹 TTL) 저장. 그 사이 요청은 DB 를 거치지 않는다
    @Cacheable(cacheNames = CACHE_NAME, key = CACHE_KEY)
    public RankingResponse getTop100() {
        List<RankingPlaylistResponse> items = playlistService.getTop100LikedPublicPlaylists().stream()
                .map(playlist -> RankingPlaylistResponse.of(
                        playlist.playlistId(),
                        playlist.title(),
                        playlist.ownerNickname(),
                        playlist.likeCount()))
                .toList();
        return RankingResponse.from(items);
    }
}
