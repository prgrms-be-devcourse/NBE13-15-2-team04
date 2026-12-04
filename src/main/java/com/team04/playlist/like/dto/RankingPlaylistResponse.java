package com.team04.playlist.like.dto;

import io.swagger.v3.oas.annotations.media.Schema;

//좋아요 랭킹 Top 100 의 항목 하나. 순위는 목록 순서(0번이 1위)로 표현한다.
@Schema(description = "랭킹 플레이리스트")
public record RankingPlaylistResponse(

        @Schema(description = "플레이리스트 ID (상세 이동용)", example = "10")
        Long playlistId,

        @Schema(description = "플레이리스트 제목", example = "코딩할 때")
        String title,

        @Schema(description = "만든 사람 닉네임", example = "user1")
        String ownerNickname,

        @Schema(description = "좋아요 수 (랭킹 캐시 시점 기준, 최대 30초 늦을 수 있음)", example = "42")
        int likeCount
) {

    //값은 플레이리스트 도메인에서 받아 오므로 엔티티 대신 값으로 받는다 (매개변수 여러 개 → of)
    public static RankingPlaylistResponse of(Long playlistId, String title, String ownerNickname, int likeCount) {
        return new RankingPlaylistResponse(playlistId, title, ownerNickname, likeCount);
    }
}
