package com.team04.playlist.library.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.team04.playlist.library.entity.Library;
import com.team04.playlist.playlist.entity.Playlist;
import com.team04.playlist.user.entity.Provider;
import com.team04.playlist.user.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class LibraryPlaylistRepositoryTest {

    @Autowired
    private LibraryRepository libraryRepository;

    @Autowired
    private LibraryPlaylistRepository libraryPlaylistRepository;

    @Autowired
    private TestEntityManager em;

    private Long userId;
    private Long otherUserId;
    private Long libraryId;
    private Long otherLibraryId;
    private Long playlistId;
    private Long otherPlaylistId;

    @BeforeEach
    void setUp() {
        User user = em.persist(User.builder().provider(Provider.KAKAO).providerId("1").nickname("me").build());
        User other = em.persist(User.builder().provider(Provider.KAKAO).providerId("2").nickname("other").build());
        Library library = em.persist(Library.createDefault(user.getId()));
        Library otherLibrary = em.persist(Library.createDefault(other.getId()));
        Playlist playlist = em.persist(Playlist.create(user, "제목1", null, true));
        Playlist otherPlaylist = em.persist(Playlist.create(user, "제목2", null, true));
        em.flush();

        userId = user.getId();
        otherUserId = other.getId();
        libraryId = library.getId();
        otherLibraryId = otherLibrary.getId();
        playlistId = playlist.getId();
        otherPlaylistId = otherPlaylist.getId();
    }

    @Test
    @DisplayName("insertIgnore: 처음이면 1, 같은 조합을 다시 넣으면 예외 없이 0")
    void insertIgnore() {
        int first = libraryPlaylistRepository.insertIgnore(libraryId, playlistId);
        int second = libraryPlaylistRepository.insertIgnore(libraryId, playlistId);

        assertThat(first).isEqualTo(1);
        assertThat(second).isZero();
        assertThat(libraryPlaylistRepository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("delete: 있으면 1, 다시 지우면 0 (다른 보관함 것은 그대로)")
    void delete() {
        libraryPlaylistRepository.insertIgnore(libraryId, playlistId);
        libraryPlaylistRepository.insertIgnore(otherLibraryId, playlistId);

        long first = libraryPlaylistRepository.deleteByLibraryIdAndPlaylistId(libraryId, playlistId);
        long second = libraryPlaylistRepository.deleteByLibraryIdAndPlaylistId(libraryId, playlistId);

        assertThat(first).isEqualTo(1);
        assertThat(second).isZero();
        assertThat(libraryPlaylistRepository.existsByLibraryIdAndPlaylistId(otherLibraryId, playlistId)).isTrue();
    }

    @Test
    @DisplayName("findPlaylistIdsByLibraryId: 해당 보관함에 담긴 id 만 돌려준다")
    void findPlaylistIds() {
        libraryPlaylistRepository.insertIgnore(libraryId, playlistId);
        libraryPlaylistRepository.insertIgnore(libraryId, otherPlaylistId);
        libraryPlaylistRepository.insertIgnore(otherLibraryId, playlistId);

        assertThat(libraryPlaylistRepository.findPlaylistIdsByLibraryId(libraryId))
                .containsExactlyInAnyOrder(playlistId, otherPlaylistId);
        assertThat(libraryPlaylistRepository.findPlaylistIdsByLibraryId(otherLibraryId))
                .containsExactly(playlistId);
    }

    @Test
    @DisplayName("findPlaylistIdsByLibraryId: 비어 있으면 빈 목록")
    void findPlaylistIdsEmpty() {
        assertThat(libraryPlaylistRepository.findPlaylistIdsByLibraryId(libraryId)).isEmpty();
    }

    @Test
    @DisplayName("findAllByUserId: 내 보관함만 페이지로 돌려준다")
    void findAllByUserId() {
        Page<Library> page = libraryRepository.findAllByUserId(userId, PageRequest.of(0, 20));

        assertThat(page.getContent()).extracting(Library::getId).containsExactly(libraryId);
        assertThat(page.getTotalElements()).isEqualTo(1);
    }

    @Test
    @DisplayName("existsByUserIdAndIsDefaultTrue: 기본 보관함이 있을 때만 true")
    void existsDefault() {
        User newUser = em.persist(User.builder().provider(Provider.KAKAO).providerId("3").nickname("new").build());

        assertThat(libraryRepository.existsByUserIdAndIsDefaultTrue(userId)).isTrue();
        assertThat(libraryRepository.existsByUserIdAndIsDefaultTrue(otherUserId)).isTrue();
        assertThat(libraryRepository.existsByUserIdAndIsDefaultTrue(newUser.getId())).isFalse();
    }
}
