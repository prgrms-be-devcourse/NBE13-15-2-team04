package com.team04.playlist.like.service;

import static org.assertj.core.api.Assertions.assertThat;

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
 * 여러 요청이 동시에 좋아요를 누르거나 취소해도 like_count 와 좋아요 행 수가 맞는지 검증한다.
 * 스레드마다 트랜잭션이 따로 커밋돼야 하므로 @DataJpaTest(테스트 전체가 한 트랜잭션)가 아니라 @SpringBootTest 를 쓰고,
 * 만든 데이터는 @AfterEach 에서 직접 지운다.
 */
@SpringBootTest
class LikeServiceConcurrencyTest {

    private static final int THREADS = 20;

    @Autowired
    private LikeService likeService;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @PersistenceContext
    private EntityManager em;

    private Long ownerId;
    private Long playlistId;
    private List<Long> userIds;

    @BeforeEach
    void setUp() {
        String run = UUID.randomUUID().toString().substring(0, 8);
        transactionTemplate.executeWithoutResult(status -> {
            User owner = persistUser(run, 0);
            Playlist playlist = Playlist.create(owner, "동시성", null, true);
            em.persist(playlist);
            ownerId = owner.getId();
            playlistId = playlist.getId();

            userIds = new ArrayList<>();
            for (int i = 1; i <= THREADS; i++) {
                userIds.add(persistUser(run, i).getId());
            }
        });
    }

    @AfterEach
    void tearDown() {
        jdbcTemplate.update("DELETE FROM playlist_like WHERE playlist_id = ?", playlistId);
        jdbcTemplate.update("DELETE FROM playlist WHERE id = ?", playlistId);
        for (Long id : userIds) {
            jdbcTemplate.update("DELETE FROM users WHERE id = ?", id);
        }
        jdbcTemplate.update("DELETE FROM users WHERE id = ?", ownerId);
    }

    @Test
    @DisplayName("서로 다른 20명이 동시에 좋아요 → like_count 20, 좋아요 행 20 (갱신 손실 없음)")
    void differentUsersLikeAtOnce() throws InterruptedException {
        List<Throwable> errors = runConcurrently(userIds.stream()
                .<Runnable>map(userId -> () -> likeService.like(userId, playlistId))
                .toList());

        assertThat(errors).isEmpty();
        assertThat(likeCount()).isEqualTo(THREADS);
        assertThat(likeRows()).isEqualTo(THREADS);
    }

    @Test
    @DisplayName("같은 사람이 20번 동시에 좋아요 → 좋아요 행 1, like_count 1 (중복 증가 없음)")
    void sameUserLikesAtOnce() throws InterruptedException {
        Long userId = userIds.getFirst();
        List<Runnable> tasks = new ArrayList<>();
        for (int i = 0; i < THREADS; i++) {
            tasks.add(() -> likeService.like(userId, playlistId));
        }

        List<Throwable> errors = runConcurrently(tasks);

        assertThat(errors).isEmpty();
        assertThat(likeRows()).isEqualTo(1);
        assertThat(likeCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("20명이 좋아요한 뒤 동시에 취소 → like_count 0, 좋아요 행 0")
    void differentUsersUnlikeAtOnce() throws InterruptedException {
        userIds.forEach(userId -> likeService.like(userId, playlistId));

        List<Throwable> errors = runConcurrently(userIds.stream()
                .<Runnable>map(userId -> () -> likeService.unlike(userId, playlistId))
                .toList());

        assertThat(errors).isEmpty();
        assertThat(likeCount()).isZero();
        assertThat(likeRows()).isZero();
    }

    @Test
    @DisplayName("같은 사람이 20번 동시에 취소 → like_count 가 음수로 내려가지 않고 0")
    void sameUserUnlikesAtOnce() throws InterruptedException {
        Long userId = userIds.getFirst();
        likeService.like(userId, playlistId);
        List<Runnable> tasks = new ArrayList<>();
        for (int i = 0; i < THREADS; i++) {
            tasks.add(() -> likeService.unlike(userId, playlistId));
        }

        List<Throwable> errors = runConcurrently(tasks);

        assertThat(errors).isEmpty();
        assertThat(likeCount()).isZero();
        assertThat(likeRows()).isZero();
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

    private User persistUser(String run, int index) {
        User user = User.builder()
                .provider(Provider.KAKAO)
                .providerId("cc-" + run + "-" + index)
                .nickname("cc" + run + index)
                .build();
        em.persist(user);
        return user;
    }

    private int likeCount() {
        return jdbcTemplate.queryForObject("SELECT like_count FROM playlist WHERE id = ?", Integer.class, playlistId);
    }

    private int likeRows() {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM playlist_like WHERE playlist_id = ?", Integer.class,
                playlistId);
    }

    @Test
    @DisplayName("10명은 취소, 다른 10명은 좋아요를 동시에 → like_count 10, 좋아요 행 10")
    void likeAndUnlikeAtOnce() throws InterruptedException {
        List<Long> unlikers = userIds.subList(0, THREADS / 2);       // 미리 좋아요한 10명 → 취소
        List<Long> likers = userIds.subList(THREADS / 2, THREADS);   // 새로 좋아요할 10명
        unlikers.forEach(userId -> likeService.like(userId, playlistId));

        List<Runnable> tasks = new ArrayList<>();
        for (int i = 0; i < unlikers.size(); i++) {
            Long unliker = unlikers.get(i);
            Long liker = likers.get(i);
            tasks.add(() -> likeService.unlike(unliker, playlistId));
            tasks.add(() -> likeService.like(liker, playlistId));
        }

        List<Throwable> errors = runConcurrently(tasks);

        assertThat(errors).isEmpty();
        assertThat(likeCount()).isEqualTo(THREADS / 2);
        assertThat(likeRows()).isEqualTo(THREADS / 2);
    }

}
