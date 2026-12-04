package com.team04.playlist.library.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.team04.playlist.library.entity.Library;
import com.team04.playlist.playlist.entity.Playlist;
import com.team04.playlist.user.entity.Provider;
import com.team04.playlist.user.entity.User;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 같은 요청이 동시에 여러 번 들어와도 보관함 데이터가 중복되지 않는지 검증한다.
 * 스레드마다 트랜잭션이 따로 커밋돼야 하므로 @SpringBootTest 를 쓰고, 만든 데이터는 @AfterEach 에서 지운다.
 */
@SpringBootTest
class LibraryServiceConcurrencyTest {

    private static final int THREADS = 10;

    @Autowired
    private LibraryService libraryService;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @PersistenceContext
    private EntityManager em;

    private Long userId;
    private Long playlistId;

    @BeforeEach
    void setUp() {
        String run = UUID.randomUUID().toString().substring(0, 8);
        transactionTemplate.executeWithoutResult(status -> {
            User user = User.builder().provider(Provider.KAKAO).providerId("lc-" + run).nickname("lc" + run).build();
            em.persist(user);
            Playlist playlist = Playlist.create(user, "담을 플리", null, true);
            em.persist(playlist);
            userId = user.getId();
            playlistId = playlist.getId();
        });
    }

    @AfterEach
    void tearDown() {
        jdbcTemplate.update("DELETE FROM library_playlist WHERE playlist_id = ?", playlistId);
        jdbcTemplate.update("DELETE FROM library WHERE user_id = ?", userId);
        jdbcTemplate.update("DELETE FROM playlist WHERE id = ?", playlistId);
        jdbcTemplate.update("DELETE FROM users WHERE id = ?", userId);
    }

    @Test
    @DisplayName("첫 로그인 요청이 동시에 10번 와도 기본 보관함은 1개만 생긴다")
    void createDefaultLibraryAtOnce() throws InterruptedException {
        List<Runnable> tasks = new ArrayList<>();
        for (int i = 0; i < THREADS; i++) {
            tasks.add(() -> libraryService.createDefaultLibrary(userId));
        }

        List<Throwable> errors = runConcurrently(tasks);

        assertThat(libraryRows()).isEqualTo(1);
        assertThat(errors).as("동시에 들어온 나머지 요청이 실패하지 않아야 한다").isEmpty();
    }

    @Test
    @DisplayName("같은 플레이리스트를 동시에 10번 담아도 1개만 담기고 모두 성공한다 (멱등)")
    void addPlaylistAtOnce() throws InterruptedException {
        Long libraryId = transactionTemplate.execute(status -> {
            Library library = Library.createDefault(userId);
            em.persist(library);
            return library.getId();
        });
        List<Runnable> tasks = new ArrayList<>();
        for (int i = 0; i < THREADS; i++) {
            tasks.add(() -> libraryService.addPlaylist(userId, libraryId, playlistId));
        }

        List<Throwable> errors = runConcurrently(tasks);

        assertThat(errors).isEmpty();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM library_playlist WHERE library_id = ? AND playlist_id = ?",
                Integer.class, libraryId, playlistId)).isEqualTo(1);
    }

    //모든 스레드가 준비된 뒤 한꺼번에 출발시키고, 끝날 때까지 기다린다. 스레드 안에서 난 예외를 모아 돌려준다
    private List<Throwable> runConcurrently(List<Runnable> tasks) throws InterruptedException {
        ExecutorService pool = Executors.newFixedThreadPool(tasks.size());
        CountDownLatch ready = new CountDownLatch(tasks.size());
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(tasks.size());
        List<Throwable> errors = new CopyOnWriteArrayList<>();

        for (Runnable task : tasks) {
            pool.submit(() -> {
                ready.countDown();
                try {
                    start.await();
                    task.run();
                } catch (Throwable e) {
                    errors.add(e);
                } finally {
                    done.countDown();
                }
            });
        }
        ready.await();
        start.countDown();
        assertThat(done.await(30, TimeUnit.SECONDS)).as("모든 요청이 30초 안에 끝나야 한다").isTrue();
        pool.shutdown();
        return errors;
    }

    private int libraryRows() {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM library WHERE user_id = ?", Integer.class, userId);
    }
}
