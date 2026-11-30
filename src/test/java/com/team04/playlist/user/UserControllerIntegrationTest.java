package com.team04.playlist.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.team04.playlist.global.exception.ErrorCode;
import com.team04.playlist.global.security.JwtProvider;
import com.team04.playlist.user.entity.Provider;
import com.team04.playlist.user.entity.User;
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
 * GET·PATCH /api/v1/users/me 를 JWT 인증, 요청 검증, DB(H2, schema.sql)까지 포함해 검증한다.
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
