package com.team04.playlist.like.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

//랭킹 Top 100 응답
@Schema(description = "좋아요 랭킹 Top 100")
public record RankingResponse(

        @Schema(description = "좋아요 많은 순 플레이리스트 (0번이 1위)")
        List<RankingPlaylistResponse> items
) {

    public static RankingResponse from(List<RankingPlaylistResponse> items) {
        return new RankingResponse(items);
    }
}
