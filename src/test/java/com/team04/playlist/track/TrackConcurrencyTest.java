package com.team04.playlist.track;

import static org.assertj.core.api.Assertions.assertThat;

import com.team04.playlist.playlist.entity.Playlist;
import com.team04.playlist.playlist.repository.PlaylistRepository;
import com.team04.playlist.track.entity.PlaylistTrack;
import com.team04.playlist.track.entity.Track;
import com.team04.playlist.track.repository.PlaylistTrackRepository;
import com.team04.playlist.track.repository.TrackRepository;
import com.team04.playlist.track.service.TrackService;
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
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.IntConsumer;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

// 같은 플레이리스트에 여러 사람이 동시에 곡을 추가·삭제·순서 변경해도 순번이 1, 2, 3 ... 으로 유지되는지 검증
// 실제 DB(H2)와 실제 트랜잭션으로 여러 스레드를 한꺼번에 출발시킨다. (테스트에 @Transactional을 붙이면 안 됨)
// LOCK_TIMEOUT: H2 기본 잠금 대기(1초)를 늘려, 줄 선 요청이 시간 초과로 실패하지 않게 한다
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:track-concurrency-${random.uuid};"
        + "MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000")
class TrackConcurrencyTest {

    private static final int THREADS = 10;
    private static final AtomicLong EXTERNAL_ID_SEQ = new AtomicLong(1_000_000L);
    private static final AtomicLong USER_SEQ = new AtomicLong(); // 닉네임은 유니크라 테스트마다 다르게

    @Autowired private TrackService trackService;
    @Autowired private UserRepository userRepository;
    @Autowired private PlaylistRepository playlistRepository;
    @Autowired private TrackRepository trackRepository;
    @Autowired private PlaylistTrackRepository playlistTrackRepository;

    private Long ownerId;
    private Long playlistId;

    @BeforeEach
    void setUp() {
        User owner = userRepository.save(User.builder()
                .provider(Provider.KAKAO).providerId(UUID.randomUUID().toString()).nickname("owner" + USER_SEQ.incrementAndGet()).build());
        ownerId = owner.getId();
        playlistId = playlistRepository.save(Playlist.create(owner, "동시성 테스트", null, true)).getId();
    }

    @Test
    @DisplayName("동시 추가: 10명이 동시에 곡을 추가해도 순번이 1~10으로 겹치지 않는다")
    void concurrentAdd() throws InterruptedException {
        List<Track> tracks = saveTracks(THREADS);

        runConcurrently(i -> trackService.addTrack(playlistId, ownerId, tracks.get(i).getExternalId()));

        assertThat(positions()).containsExactlyElementsOf(oneTo(THREADS));
    }

    @Test
    @DisplayName("동시 순서 변경: 10명이 동시에 서로 다른 곡을 옮겨도 순번이 1~10으로 겹치지 않는다")
    void concurrentMove() throws InterruptedException {
        List<Track> tracks = givenPlaylistWith(THREADS);

        // i번째 곡을 뒤에서 i번째 자리로 (1 → 10, 2 → 9 ...)
        runConcurrently(i -> trackService.moveTrack(playlistId, ownerId, tracks.get(i).getId(), THREADS - i));

        assertThat(positions()).containsExactlyElementsOf(oneTo(THREADS));
        assertThat(trackIds()).containsExactlyInAnyOrderElementsOf(tracks.stream().map(Track::getId).toList());
    }

    @Test
    @DisplayName("동시 추가·삭제: 5곡 삭제와 5곡 추가가 섞여도 최종 10곡의 순번이 1~10으로 이어진다")
    void concurrentAddAndRemove() throws InterruptedException {
        List<Track> existing = givenPlaylistWith(THREADS);
        List<Track> newTracks = saveTracks(THREADS / 2);

        runConcurrently(i -> {
            if (i % 2 == 0) {
                trackService.removeTrack(playlistId, ownerId, existing.get(i).getId());
            } else {
                trackService.addTrack(playlistId, ownerId, newTracks.get(i / 2).getExternalId());
            }
        });

        assertThat(positions()).containsExactlyElementsOf(oneTo(THREADS));
    }

    // ===== 도우미 =====

    // 모든 스레드를 준비시킨 뒤 한 번에 출발시키고, 하나라도 실패하면 테스트 실패
    private void runConcurrently(IntConsumer task) throws InterruptedException {
        ExecutorService executor = Executors.newFixedThreadPool(THREADS);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(THREADS);
        List<Throwable> errors = Collections.synchronizedList(new ArrayList<>());

        for (int i = 0; i < THREADS; i++) {
            int index = i;
            executor.submit(() -> {
                try {
                    start.await();
                    task.accept(index);
                } catch (Throwable e) {
                    errors.add(e);
                } finally {
                    done.countDown();
                }
            });
        }
        start.countDown();

        assertThat(done.await(30, TimeUnit.SECONDS)).as("30초 안에 모든 요청이 끝나야 함").isTrue();
        executor.shutdown();
        assertThat(errors).as("실패한 요청").isEmpty();
    }

    // 곡만 DB에 저장 (플레이리스트에는 아직 안 담음). 이미 저장된 곡이라 iTunes는 호출되지 않는다
    private List<Track> saveTracks(int count) {
        List<Track> tracks = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            long externalId = EXTERNAL_ID_SEQ.incrementAndGet();
            tracks.add(trackRepository.save(Track.create(externalId, "곡" + externalId, "가수", null, null, null, null)));
        }
        return tracks;
    }

    // 곡 count개를 순번 1 ~ count로 담아 둔 플레이리스트
    private List<Track> givenPlaylistWith(int count) {
        List<Track> tracks = saveTracks(count);
        for (int i = 0; i < count; i++) {
            playlistTrackRepository.save(PlaylistTrack.create(playlistId, tracks.get(i), i + 1, ownerId));
        }
        return tracks;
    }

    private List<Integer> positions() {
        return playlistTrackRepository.findAllByPlaylistIdOrderByPositionAscIdAsc(playlistId).stream()
                .map(PlaylistTrack::getPosition)
                .toList();
    }

    private List<Long> trackIds() {
        return playlistTrackRepository.findAllByPlaylistIdOrderByPositionAscIdAsc(playlistId).stream()
                .map(pt -> pt.getTrack().getId())
                .toList();
    }

    private static List<Integer> oneTo(int n) {
        return IntStream.rangeClosed(1, n).boxed().toList();
    }
}
