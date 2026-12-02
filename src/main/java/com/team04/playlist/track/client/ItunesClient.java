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
import java.util.List;
import java.util.Optional;

// iTunes Search API 호출
@Slf4j
@Component
public class ItunesClient {

    private static final String BASE_URL = "https://itunes.apple.com";
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(3);
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(5);
    // 검색할 스토어 국가. iTunes 검색은 US 스토어가 결과가 가장 풍부해서 우선 US로 둔다 (한국어 검색 개선은 추후 패치)
    // 검색과 단건 조회(lookup)는 같은 국가여야 검색 결과의 곡을 다시 찾을 수 있다
    private static final String COUNTRY = "US";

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

    // 검색어로 곡 검색 (한국 스토어 기준)
    public List<ItunesTrack> search(String keyword, int limit) {
        try {
            // iTunes는 JSON을 text/javascript 타입으로 내려줘서 문자열로 받은 뒤 직접 변환
            String body = restClient.get()
                    .uri(uriBuilder -> uriBuilder.path("/search")
                            .queryParam("term", keyword)
                            .queryParam("media", "music")
                            .queryParam("entity", "song")
                            .queryParam("country", COUNTRY)
                            .queryParam("limit", limit)
                            .build())
                    .retrieve()
                    .body(String.class);

            ItunesSearchResponse response = jsonMapper.readValue(body, ItunesSearchResponse.class);
            if (response == null || response.results() == null) {
                return List.of();
            }
            return response.results();
        } catch (RestClientException | JacksonException e) {
            log.warn("iTunes 검색 실패: keyword={}, message={}", keyword, e.getMessage());
            throw new BusinessException(ErrorCode.EXTERNAL_API_ERROR);
        }
    }

    // iTunes trackId로 곡 1개 조회 (곡 추가 시 DB에 없는 곡일 때 사용)
    public Optional<ItunesTrack> lookup(Long externalId) {
        try {
            String body = restClient.get()
                    .uri(uriBuilder -> uriBuilder.path("/lookup")
                            .queryParam("id", externalId)
                            .queryParam("entity", "song")
                            .queryParam("country", COUNTRY)
                            .build())
                    .retrieve()
                    .body(String.class);

            ItunesSearchResponse response = jsonMapper.readValue(body, ItunesSearchResponse.class);
            if (response == null || response.results() == null) {
                return Optional.empty();
            }
            return response.results().stream()
                    .filter(track -> externalId.equals(track.trackId()))
                    .filter(ItunesTrack::hasRequiredFields)
                    .findFirst();
        } catch (RestClientException | JacksonException e) {
            log.warn("iTunes 조회 실패: externalId={}, message={}", externalId, e.getMessage());
            throw new BusinessException(ErrorCode.EXTERNAL_API_ERROR);
        }
    }
}
