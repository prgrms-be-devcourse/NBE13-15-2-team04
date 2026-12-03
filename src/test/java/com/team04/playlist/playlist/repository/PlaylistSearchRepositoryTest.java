package com.team04.playlist.playlist.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.team04.playlist.playlist.entity.Playlist;
import com.team04.playlist.user.entity.Provider;
import com.team04.playlist.user.entity.User;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

// 제목 검색 쿼리 검증 (searchPublicByTitle). 검색 패턴은 서비스가 만들어 넘기는 모양 그대로 넣는다
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class PlaylistSearchRepositoryTest {

    private static final PageRequest FIRST_PAGE = PageRequest.of(0, 20, Sort.by(Sort.Direction.ASC, "id"));

    @Autowired private PlaylistRepository playlistRepository;
    @Autowired private TestEntityManager em;

    private User owner;

    @BeforeEach
    void setUp() {
        owner = em.persist(User.builder().provider(Provider.KAKAO).providerId("owner").nickname("owner").build());
    }

    @Test
    @DisplayName("제목 중간에 들어 있어도 찾고, 영문 대소문자는 가리지 않는다")
    void containsIgnoreCase() {
        Long morning = persist("월요일 출근길", true, false);
        Long kpop = persist("K-POP 출근 BGM", true, false);
        persist("퇴근길", true, false);

        assertThat(search("%출근%")).containsExactly(morning, kpop);
        assertThat(search("%bgm%")).containsExactly(kpop);
    }

    @Test
    @DisplayName("비공개와 삭제된 플레이리스트는 제목이 맞아도 빠진다")
    void onlyPublicAndNotDeleted() {
        Long shown = persist("출근 공개", true, false);
        persist("출근 비공개", false, false);
        persist("출근 삭제", true, true);

        Page<Playlist> page = playlistRepository.searchPublicByTitle("%출근%", FIRST_PAGE);

        assertThat(ids(page.getContent())).containsExactly(shown);
        assertThat(page.getTotalElements()).isEqualTo(1);
    }

    @Test
    @DisplayName("!를 붙인 %·_는 글자 그대로: '100%'는 '1000'을, 'a_b'는 'axb'를 찾지 않는다")
    void escapedWildcards() {
        Long percent = persist("집중 100% 플리", true, false);
        persist("1000곡 모음", true, false);
        Long underscore = persist("a_b 믹스", true, false);
        persist("axb 믹스", true, false);

        assertThat(search("%100!%%")).containsExactly(percent);
        assertThat(search("%a!_b%")).containsExactly(underscore);
    }

    private List<Long> search(String pattern) {
        return ids(playlistRepository.searchPublicByTitle(pattern, FIRST_PAGE).getContent());
    }

    private Long persist(String title, boolean isPublic, boolean deleted) {
        Playlist playlist = Playlist.create(owner, title, null, isPublic);
        if (deleted) {
            playlist.softDelete();
        }
        return em.persistAndFlush(playlist).getId();
    }

    private static List<Long> ids(List<Playlist> playlists) {
        return playlists.stream().map(Playlist::getId).toList();
    }
}
