package com.team04.playlist.user.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.team04.playlist.collaboration.entity.Collaborator;
import com.team04.playlist.collaboration.repository.CollaboratorRepository;
import com.team04.playlist.global.exception.ErrorCode;
import com.team04.playlist.global.security.JwtProvider;
import com.team04.playlist.playlist.entity.Playlist;
import com.team04.playlist.playlist.repository.PlaylistRepository;
import com.team04.playlist.user.entity.Provider;
import com.team04.playlist.user.entity.User;
import com.team04.playlist.user.repository.UserRepository;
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
import org.springframework.transaction.annotation.Transactional;

/**
 * /api/v1/users/me 하위 API를 JWT 인증, 요청 검증, DB(H2, Flyway 마이그레이션)까지 포함해 검증한다.
 * 테스트마다 트랜잭션을 롤백해 서로 영향을 주지 않는다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class UserControllerIntegrationTest {

    private static final String URI = "/api/v1/users/me";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PlaylistRepository playlistRepository;

    @Autowired
    private CollaboratorRepository collaboratorRepository;

    @Autowired
    private JwtProvider jwtProvider;

    @Test
    @DisplayName("내 정보를 조회한다")
    void getMe() throws Exception {
        User me = save("1001", "홍길동");

        mockMvc.perform(get(URI).header(HttpHeaders.AUTHORIZATION, bearer(me)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(me.getId()))
                .andExpect(jsonPath("$.nickname").value("홍길동"))
                .andExpect(jsonPath("$.provider").value("KAKAO"))
                .andExpect(jsonPath("$.createdAt").exists());
    }

    @Test
    @DisplayName("토큰 없이 조회하면 401 UNAUTHORIZED")
    void getMeWithoutToken() throws Exception {
        expectError(mockMvc.perform(get(URI)), ErrorCode.UNAUTHORIZED);
    }

    @Test
    @DisplayName("닉네임을 수정하면 200과 바뀐 정보를 응답하고 DB에 반영된다")
    void updateNickname() throws Exception {
        User me = save("1001", "홍길동");

        mockMvc.perform(updateNickname(me, "새닉네임"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(me.getId()))
                .andExpect(jsonPath("$.nickname").value("새닉네임"));

        userRepository.flush();
        assertThat(userRepository.findById(me.getId()).orElseThrow().getNickname()).isEqualTo("새닉네임");
    }

    @Test
    @DisplayName("다른 사용자가 쓰는 닉네임이면 409 DUPLICATE_NICKNAME")
    void duplicateNickname() throws Exception {
        User me = save("1001", "홍길동");
        save("2002", "임꺽정");

        expectError(mockMvc.perform(updateNickname(me, "임꺽정")), ErrorCode.DUPLICATE_NICKNAME);
    }

    @Test
    @DisplayName("닉네임이 비었거나 2~20자가 아니면 400 INVALID_INPUT")
    void invalidNickname() throws Exception {
        User me = save("1001", "홍길동");

        expectError(mockMvc.perform(updateNickname(me, "")), ErrorCode.INVALID_INPUT);
        expectError(mockMvc.perform(updateNickname(me, "a")), ErrorCode.INVALID_INPUT);
        expectError(mockMvc.perform(updateNickname(me, "a".repeat(21))), ErrorCode.INVALID_INPUT);
    }

    @Test
    @DisplayName("내가 만든 플레이리스트를 비공개 포함·삭제 제외하고 만든 순서로, 공개 여부와 함께 조회한다")
    void getMyPlaylists() throws Exception {
        User me = save("1001", "홍길동");
        User other = save("2002", "임꺽정");
        Playlist first = savePlaylist(me, "첫 번째", true);
        Playlist secret = savePlaylist(me, "비공개", false);
        Playlist deleted = savePlaylist(me, "삭제됨", true);
        deleted.softDelete();
        savePlaylist(other, "남의 것", true);
        playlistRepository.flush();

        mockMvc.perform(get(URI + "/playlists").header(HttpHeaders.AUTHORIZATION, bearer(me)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].playlistId").value(first.getId()))
                .andExpect(jsonPath("$.content[1].playlistId").value(secret.getId()))
                .andExpect(jsonPath("$.content[0].ownerNickname").value("홍길동"))
                .andExpect(jsonPath("$.content[0].isPublic").value(true))
                .andExpect(jsonPath("$.content[1].isPublic").value(false));
    }

    @Test
    @DisplayName("편집자로 참여 중인 플레이리스트를 비공개 포함·삭제 제외하고, 공개 여부와 함께 조회한다")
    void getMyCollaborations() throws Exception {
        User me = save("1001", "홍길동");
        User owner = save("2002", "임꺽정");
        Playlist shared = savePlaylist(owner, "공유", true);
        Playlist secret = savePlaylist(owner, "비공개 공유", false);
        Playlist deleted = savePlaylist(owner, "삭제된 공유", true);
        savePlaylist(owner, "참여 안 함", true);
        savePlaylist(me, "내가 만든 것", true);
        invite(shared, me, owner);
        invite(secret, me, owner);
        invite(deleted, me, owner);
        deleted.softDelete();
        playlistRepository.flush();

        mockMvc.perform(get(URI + "/collaborations").header(HttpHeaders.AUTHORIZATION, bearer(me)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].playlistId").value(shared.getId()))
                .andExpect(jsonPath("$.content[1].playlistId").value(secret.getId()))
                .andExpect(jsonPath("$.content[0].isPublic").value(true))
                .andExpect(jsonPath("$.content[1].isPublic").value(false));
    }

    @Test
    @DisplayName("참여 중인 플레이리스트가 없으면 빈 목록을 응답한다")
    void noCollaborations() throws Exception {
        User me = save("1001", "홍길동");

        mockMvc.perform(get(URI + "/collaborations").header(HttpHeaders.AUTHORIZATION, bearer(me)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0));
    }

    @Test
    @DisplayName("토큰 없이 내 목록을 조회하면 401 UNAUTHORIZED")
    void myListsWithoutToken() throws Exception {
        expectError(mockMvc.perform(get(URI + "/playlists")), ErrorCode.UNAUTHORIZED);
        expectError(mockMvc.perform(get(URI + "/collaborations")), ErrorCode.UNAUTHORIZED);
    }

    private Playlist savePlaylist(User owner, String title, boolean isPublic) {
        return playlistRepository.saveAndFlush(Playlist.create(owner, title, null, isPublic));
    }

    private void invite(Playlist playlist, User user, User invitedBy) {
        collaboratorRepository.saveAndFlush(Collaborator.create(playlist, user, invitedBy));
    }

    private User save(String providerId, String nickname) {
        return userRepository.saveAndFlush(User.builder()
                .provider(Provider.KAKAO)
                .providerId(providerId)
                .nickname(nickname)
                .build());
    }

    private MockHttpServletRequestBuilder updateNickname(
            User user, String nickname) {
        return patch(URI)
                .header(HttpHeaders.AUTHORIZATION, bearer(user))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nickname\":\"" + nickname + "\"}");
    }

    private String bearer(User user) {
        return "Bearer " + jwtProvider.createAccess(String.valueOf(user.getId()));
    }

    private static void expectError(ResultActions result, ErrorCode errorCode) throws Exception {
        result.andExpect(status().is(errorCode.getStatus().value()))
                .andExpect(jsonPath("$.code").value(errorCode.name()));
    }
}
