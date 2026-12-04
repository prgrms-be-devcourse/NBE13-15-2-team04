package com.team04.playlist.playlist.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.team04.playlist.collaboration.entity.Collaborator;
import com.team04.playlist.collaboration.repository.CollaboratorRepository;
import com.team04.playlist.global.security.JwtProvider;
import com.team04.playlist.playlist.entity.Playlist;
import com.team04.playlist.playlist.repository.PlaylistRepository;
import com.team04.playlist.user.entity.Provider;
import com.team04.playlist.user.entity.User;
import com.team04.playlist.user.repository.UserRepository;
import jakarta.persistence.EntityManagerFactory;
import java.util.UUID;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

// 상세 조회·수정 API 한 번에 DB로 나가는 SQL 수를 센다 (Hibernate 통계)
// 이 클래스만 DB를 따로 쓰고 통계를 켠다
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:detail-query-${random.uuid};MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.jpa.properties.hibernate.generate_statistics=true"})
@AutoConfigureMockMvc
class PlaylistDetailQueryCountTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtProvider jwtProvider;
    @Autowired private EntityManagerFactory entityManagerFactory;
    @Autowired private UserRepository userRepository;
    @Autowired private PlaylistRepository playlistRepository;
    @Autowired private CollaboratorRepository collaboratorRepository;

    private Statistics statistics;
    private User owner;

    @BeforeEach
    void setUp() {
        statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        owner = newUser();
    }

    @Test
    @DisplayName("공개 상세 (비로그인): 플레이리스트+주인 1, 곡 목록 1 → SQL 2번")
    void publicDetailWithoutLogin() throws Exception {
        Playlist playlist = playlistRepository.save(Playlist.create(owner, "공개", null, true));

        long count = countQueries(get("/api/v1/playlists/{id}", playlist.getId()));

        assertThat(count).isEqualTo(2);
    }

    @Test
    @DisplayName("비공개 상세 (Collaborator): 플레이리스트+주인 1, Collaborator 확인 1, 좋아요 여부 1, 곡 목록 1 → SQL 4번")
    void privateDetailByCollaborator() throws Exception {
        Playlist playlist = playlistRepository.save(Playlist.create(owner, "비공개", null, false));
        User collaborator = newUser();
        collaboratorRepository.save(Collaborator.create(playlist, collaborator, owner));

        long count = countQueries(get("/api/v1/playlists/{id}", playlist.getId())
                .header(HttpHeaders.AUTHORIZATION, bearer(collaborator)));

        assertThat(count).isEqualTo(4);
    }

    @Test
    @DisplayName("수정 (Owner): 플레이리스트+주인 1, UPDATE 1 → SQL 2번 (응답의 주인 닉네임을 따로 조회하지 않음)")
    void updateByOwner() throws Exception {
        Playlist playlist = playlistRepository.save(Playlist.create(owner, "수정 전", null, true));

        long count = countQueries(patch("/api/v1/playlists/{id}", playlist.getId())
                .header(HttpHeaders.AUTHORIZATION, bearer(owner))
                .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"수정 후\"}"));

        assertThat(count).isEqualTo(2);
    }

    // 요청 하나를 보내는 동안 실행된 SQL 수 (응답이 200인지도 확인)
    private long countQueries(MockHttpServletRequestBuilder request) throws Exception {
        statistics.clear();
        ResultActions result = mockMvc.perform(request).andExpect(status().isOk());
        result.andExpect(jsonPath("$.ownerNickname").value(owner.getNickname()));
        return statistics.getPrepareStatementCount();
    }

    private String bearer(User user) {
        return "Bearer " + jwtProvider.createAccess(String.valueOf(user.getId()));
    }

    private User newUser() {
        return userRepository.save(User.builder()
                .provider(Provider.KAKAO).providerId(UUID.randomUUID().toString())
                .nickname("u" + UUID.randomUUID().toString().substring(0, 8)).build());
    }
}
