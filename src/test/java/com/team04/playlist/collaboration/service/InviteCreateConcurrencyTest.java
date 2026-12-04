package com.team04.playlist.collaboration.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.team04.playlist.playlist.entity.Playlist;
import com.team04.playlist.playlist.repository.PlaylistRepository;
import com.team04.playlist.user.entity.Provider;
import com.team04.playlist.user.entity.User;
import com.team04.playlist.user.repository.UserRepository;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

// 초대 링크를 같은 플레이리스트에 동시에 여러 번 만들 때 (Owner가 버튼을 여러 번 누름)
// 실제 DB(H2)와 실제 트랜잭션으로 스레드를 한꺼번에 출발시킨다 (테스트에 @Transactional을 붙이면 안 됨)
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:invite-create-${random.uuid};"
        + "MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000")
class InviteCreateConcurrencyTest {

    private static final int THREADS = 5;

    @Autowired private PlaylistInviteService inviteService;
    @Autowired private UserRepository userRepository;
    @Autowired private PlaylistRepository playlistRepository;
    @Autowired private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("링크가 없는 플레이리스트에 동시에 5번 만들어도 모두 성공하고 링크는 1개, 마지막 토큰만 DB에 남는다")
    void createAtSameTime() throws InterruptedException {
        User owner = userRepository.save(User.builder()
                .provider(Provider.KAKAO).providerId(UUID.randomUUID().toString())
                .nickname("o" + UUID.randomUUID().toString().substring(0, 8)).build());
        Long playlistId = playlistRepository.save(Playlist.create(owner, "초대 동시성", null, false)).getId();

        List<String> tokens = Collections.synchronizedList(new ArrayList<>());
        List<Throwable> errors = Collections.synchronizedList(new ArrayList<>());
        ExecutorService executor = Executors.newFixedThreadPool(THREADS);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(THREADS);
        for (int i = 0; i < THREADS; i++) {
            executor.submit(() -> {
                try {
                    start.await();
                    tokens.add(inviteService.createInvite(playlistId, owner.getId()).inviteToken());
                } catch (Throwable e) {
                    errors.add(e);
                } finally {
                    done.countDown();
                }
            });
        }
        start.countDown();
        assertThat(done.await(30, TimeUnit.SECONDS)).as("30초 안에 모두 끝나야 함").isTrue();
        executor.shutdown();

        assertThat(errors).as("실패한 요청").isEmpty();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM playlist_invite WHERE playlist_id = ?", Integer.class, playlistId)).isEqualTo(1);
        String saved = jdbcTemplate.queryForObject(
                "SELECT token FROM playlist_invite WHERE playlist_id = ?", String.class, playlistId);
        assertThat(tokens).hasSize(THREADS).contains(saved);
    }
}
