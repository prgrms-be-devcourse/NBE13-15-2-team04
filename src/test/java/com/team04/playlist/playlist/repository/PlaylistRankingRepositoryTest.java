package com.team04.playlist.playlist.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.team04.playlist.playlist.dto.PlaylistSort;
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

//랭킹용 findTop100ByIsPublicTrueAndDeletedAtIsNull 검증
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class PlaylistRankingRepositoryTest {

    @Autowired
    private PlaylistRepository playlistRepository;

    @Autowired
    private TestEntityManager em;

    private User owner;

    @BeforeEach
    void setUp() {
        owner = em.persist(User.builder().provider(Provider.KAKAO).providerId("1").nickname("owner").build());
    }

    @Test
    @DisplayName("공개·삭제 안 된 것만, 좋아요 많은 순으로")
    void publicAndNotDeletedOrderByLikes() {
        Long low = persist("적음", true, 1, false);
        Long high = persist("많음", true, 5, false);
        persist("비공개", false, 9, false);
        persist("삭제", true, 9, true);

        List<Playlist> result = top100();

        assertThat(result).extracting(Playlist::getId).containsExactly(high, low);
        //EntityGraph 로 owner 를 함께 가져와 닉네임을 바로 꺼낼 수 있다
        assertThat(result.getFirst().getOwner().getNickname()).isEqualTo("owner");
    }

    @Test
    @DisplayName("좋아요 수가 같으면 최신(id 큰) 순")
    void tieBreak() {
        Long first = persist("먼저", true, 3, false);
        Long second = persist("나중", true, 3, false);

        assertThat(top100()).extracting(Playlist::getId).containsExactly(second, first);
    }

    @Test
    @DisplayName("101개가 있어도 100개만")
    void limit100() {
        for (int i = 0; i < 101; i++) {
            persist("p" + i, true, i, false);
        }

        List<Playlist> result = top100();

        assertThat(result).hasSize(100);
        assertThat(result.getFirst().getLikeCount()).isEqualTo(100);
        assertThat(result.getLast().getLikeCount()).isEqualTo(1);
    }

    private List<Playlist> top100() {
        em.flush();
        em.clear();
        return playlistRepository.findTop100ByIsPublicTrueAndDeletedAtIsNull(PlaylistSort.LIKES.toSort());
    }

    //like_count 는 updatable=false 라 엔티티로 못 바꾸므로 네이티브 UPDATE 로 넣는다
    private Long persist(String title, boolean isPublic, int likeCount, boolean deleted) {
        Playlist playlist = Playlist.create(owner, title, null, isPublic);
        if (deleted) {
            playlist.softDelete();
        }
        Long id = em.persistAndFlush(playlist).getId();
        em.getEntityManager()
                .createNativeQuery("UPDATE playlist SET like_count = :count WHERE id = :id")
                .setParameter("count", likeCount)
                .setParameter("id", id)
                .executeUpdate();
        return id;
    }
}
