package com.team04.playlist.track.client;

import com.team04.playlist.global.exception.BusinessException;
import com.team04.playlist.global.exception.ErrorCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

// iTunes Search API 호출
// - 검색은 US 스토어: KR 스토어는 곡 검색 결과가 0개라 검색에 쓸 수 없다
// - 곡 정보는 KR 스토어 조회(lookup)를 우선: 같은 곡 id로 조회하면 한글 제목·가수명을 준다 (밤편지 ← Through the Night)
@Slf4j
@Component
public class ItunesClient {

    private static final String BASE_URL = "https://itunes.apple.com";
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(3);
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(5);
    private static final String SEARCH_COUNTRY = "US";
    private static final String KOREAN_COUNTRY = "KR";

    private final RestClient restClient;
    private final JsonMapper jsonMapper;

    public ItunesClient() {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(CONNECT_TIMEOUT);
        requestFactory.setReadTimeout(READ_TIMEOUT);

        this.restClient = RestClient.builder()
                .baseUrl(BASE_URL)
                .requestFactory(requestFactory)
                .build();
        this.jsonMapper = JsonMapper.builder().build();
    }

    // 검색어로 곡 검색 (US 스토어). 실패하면 502
    public List<ItunesTrack> search(String keyword, int limit) {
        try {
            // iTunes는 JSON을 text/javascript 타입으로 내려줘서 문자열로 받은 뒤 직접 변환
            String body = restClient.get()
                    .uri(uriBuilder -> uriBuilder.path("/search")
                            .queryParam("term", keyword)
                            .queryParam("media", "music")
                            .queryParam("entity", "song")
                            .queryParam("country", SEARCH_COUNTRY)
                            .queryParam("limit", limit)
                            .build())
                    .retrieve()
                    .body(String.class);
            return parse(body);
        } catch (RestClientException | JacksonException e) {
            log.warn("iTunes 검색 실패: keyword={}, message={}", keyword, e.getMessage());
            throw new BusinessException(ErrorCode.EXTERNAL_API_ERROR);
        }
    }

    // 곡 id 여러 개를 KR 스토어에서 한 번에 조회 → 한글 정보 (id → 곡)
    // 한글 정보는 "있으면 좋은 것"이라 실패해도 예외를 내지 않고 빈 결과를 준다 (호출한 쪽은 US 정보를 그대로 사용)
    public Map<Long, ItunesTrack> lookupKorean(Collection<Long> externalIds) {
        if (externalIds.isEmpty()) {
            return Map.of();
        }
        try {
            String ids = externalIds.stream().map(String::valueOf).collect(Collectors.joining(","));
            return requestLookup(ids, KOREAN_COUNTRY).stream()
                    .filter(ItunesTrack::hasRequiredFields)
                    .filter(track -> externalIds.contains(track.trackId()))
                    .collect(Collectors.toMap(ItunesTrack::trackId, Function.identity(), (first, second) -> first));
        } catch (RestClientException | JacksonException e) {
            log.warn("iTunes 한글 정보 조회 실패, US 정보 사용: ids={}, message={}", externalIds, e.getMessage());
            return Map.of();
        }
    }

    // iTunes trackId로 곡 1개 조회 (곡 추가 시 DB에 없는 곡일 때 사용)
    // KR 스토어(한글 정보)를 먼저 보고, 없으면 검색과 같은 US 스토어에서 조회한다. US 조회가 실패하면 502
    public Optional<ItunesTrack> lookup(Long externalId) {
        ItunesTrack korean = lookupKorean(List.of(externalId)).get(externalId);
        if (korean != null) {
            return Optional.of(korean);
        }
        try {
            return requestLookup(String.valueOf(externalId), SEARCH_COUNTRY).stream()
                    .filter(track -> externalId.equals(track.trackId()))
                    .filter(ItunesTrack::hasRequiredFields)
                    .findFirst();
        } catch (RestClientException | JacksonException e) {
            log.warn("iTunes 조회 실패: externalId={}, message={}", externalId, e.getMessage());
            throw new BusinessException(ErrorCode.EXTERNAL_API_ERROR);
        }
    }

    // ids: 쉼표로 이은 곡 id (iTunes lookup은 여러 id를 한 번에 조회할 수 있다)
    private List<ItunesTrack> requestLookup(String ids, String country) {
        String body = restClient.get()
                .uri(uriBuilder -> uriBuilder.path("/lookup")
                        .queryParam("id", ids)
                        .queryParam("entity", "song")
                        .queryParam("country", country)
                        .build())
                .retrieve()
                .body(String.class);
        return parse(body);
    }

    private List<ItunesTrack> parse(String body) {
        ItunesSearchResponse response = jsonMapper.readValue(body, ItunesSearchResponse.class);
        if (response == null || response.results() == null) {
            return List.of();
        }
        return response.results();
    }
}
