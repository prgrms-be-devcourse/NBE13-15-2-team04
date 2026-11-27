package com.team04.playlist.track.service;

import com.team04.playlist.global.exception.BusinessException;
import com.team04.playlist.global.exception.ErrorCode;
import com.team04.playlist.track.client.ItunesClient;
import com.team04.playlist.track.client.ItunesTrack;
import com.team04.playlist.track.dto.TrackSearchResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class TrackService {

    public static final int DEFAULT_SEARCH_LIMIT = 20;
    public static final int MAX_SEARCH_LIMIT = 50;
    public static final int MAX_KEYWORD_LENGTH = 50;

    private final ItunesClient itunesClient;

    // 검색어로 iTunes 곡 검색, 필수 정보가 없는 곡은 제외
    public List<TrackSearchResponse> search(String keyword, Integer limit) {
        String trimmed = validateKeyword(keyword);
        int size = resolveLimit(limit);

        return itunesClient.search(trimmed, size).stream()
                .filter(ItunesTrack::hasRequiredFields)
                .map(TrackSearchResponse::from)
                .toList();
    }

    private String validateKeyword(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "검색어를 입력해 주세요.");
        }
        String trimmed = keyword.trim();
        if (trimmed.length() > MAX_KEYWORD_LENGTH) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "검색어는 50자 이하로 입력해 주세요.");
        }
        return trimmed;
    }

    private int resolveLimit(Integer limit) {
        if (limit == null) {
            return DEFAULT_SEARCH_LIMIT;
        }
        if (limit < 1 || limit > MAX_SEARCH_LIMIT) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "limit은 1~50 사이로 입력해 주세요.");
        }
        return limit;
    }
}
