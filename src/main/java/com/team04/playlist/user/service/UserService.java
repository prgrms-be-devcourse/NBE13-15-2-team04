package com.team04.playlist.user.service;

import com.team04.playlist.global.exception.BusinessException;
import com.team04.playlist.global.exception.ErrorCode;
import com.team04.playlist.user.dto.UserResponse;
import com.team04.playlist.user.dto.UserSummary;
import com.team04.playlist.user.entity.Provider;
import com.team04.playlist.user.entity.User;
import com.team04.playlist.user.repository.UserRepository;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class UserService {
    private static final int NICKNAME_RETRY_COUNT = 5;
    // 닉네임 중복 시 뒤에 붙이는 랜덤 숫자의 자릿수 (4 → 1000~9999)
    private static final int NICKNAME_SUFFIX_DIGITS = 4;

    private final UserRepository userRepository;

    // 내 정보 조회
    public UserResponse getMe(Long userId) {
        return UserResponse.from(getUser(userId));
    }

    // 닉네임 변경. 앞뒤 공백을 제거한 뒤 길이와 중복을 확인한다.
    // 지금 쓰고 있는 닉네임과 같으면 변경 없이 그대로 응답한다.
    @Transactional
    public UserResponse updateNickname(Long userId, String nickname) {
        User user = getUser(userId);
        String newNickname = normalizeNickname(nickname);
        if (newNickname.equals(user.getNickname())) {
            return UserResponse.from(user);
        }
        if (userRepository.existsByNickname(newNickname)) {
            throw new BusinessException(ErrorCode.DUPLICATE_NICKNAME);
        }

        user.updateNickname(newNickname);
        try {
            // 중복 확인과 저장 사이에 다른 사용자가 같은 닉네임을 먼저 저장한 경우
            // 유니크 제약(uk_users_nickname) 위반을 여기서 바로 확인하도록 즉시 반영한다.
            userRepository.flush();
        } catch (DataIntegrityViolationException ex) {
            throw new BusinessException(ErrorCode.DUPLICATE_NICKNAME);
        }
        return UserResponse.from(user);
    }

    //TODO: 유저 닉네임,아이디 가져옴
    public UserSummary getUserSummary(Long userId){
        return UserSummary.from(this.getUser(userId));
    }

    // 소셜 계정(provider, providerId)으로 가입한 사용자를 찾는다.
    public Optional<User> findByProvider(Provider provider, String providerId) {
        return userRepository.findByProviderAndProviderId(provider, providerId);
    }

    // 소셜 계정으로 새 사용자를 가입시킨다. 닉네임이 겹치면 중복되지 않는 닉네임으로 바꿔 저장한다.
    @Transactional
    public User register(Provider provider, String providerId, String nickname) {
        return userRepository.save(User.builder()
                .provider(provider)
                .providerId(providerId)
                .nickname(generateUniqueNickname(nickname))
                .build());
    }

    // 소셜 닉네임을 기반으로 중복되지 않는 닉네임을 만든다.
    // 이미 사용 중이면 뒤에 4자리 숫자를 붙여 재시도하고, 그래도 겹치면 랜덤 닉네임을 쓴다.
    private String generateUniqueNickname(String nickname) {
        String base = (nickname == null || nickname.isBlank()) ? User.DEFAULT_NICKNAME : nickname.strip();
        base = truncate(base, User.NICKNAME_MAX_LENGTH);
        if (!userRepository.existsByNickname(base)) {
            return base;
        }

        // 랜덤 숫자를 붙여도 최대 길이를 넘지 않도록 숫자 자릿수만큼 앞부분을 자른다.
        String prefix = truncate(base, User.NICKNAME_MAX_LENGTH - NICKNAME_SUFFIX_DIGITS);
        int suffixMin = (int) Math.pow(10, NICKNAME_SUFFIX_DIGITS - 1);
        int suffixMax = suffixMin * 10;
        for (int i = 0; i < NICKNAME_RETRY_COUNT; i++) {
            String candidate = prefix + ThreadLocalRandom.current().nextInt(suffixMin, suffixMax);
            if (!userRepository.existsByNickname(candidate)) {
                return candidate;
            }
        }

        // 기본 닉네임 뒤에 남은 길이만큼 랜덤 문자를 붙인다.
        String random = UUID.randomUUID().toString().replace("-", "");
        int randomLength = Math.min(User.NICKNAME_MAX_LENGTH - User.DEFAULT_NICKNAME.length(), random.length());
        return User.DEFAULT_NICKNAME + random.substring(0, randomLength);
    }

    // 앞뒤 공백을 제거한 닉네임이 2~20자인지 확인한다. (요청 검증은 공백 포함 길이라 다시 확인)
    private static String normalizeNickname(String nickname) {
        String stripped = nickname == null ? "" : nickname.strip();
        int length = stripped.codePointCount(0, stripped.length());
        if (length < User.NICKNAME_MIN_LENGTH || length > User.NICKNAME_MAX_LENGTH) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "닉네임은 2~20자여야 합니다.");
        }
        return stripped;
    }

    // DB 컬럼(VARCHAR(20))은 글자 수 기준이라 코드 포인트 단위로 자른다. (이모지 등이 깨지지 않도록)
    private static String truncate(String value, int maxLength) {
        if (value.codePointCount(0, value.length()) <= maxLength) {
            return value;
        }
        return value.substring(0, value.offsetByCodePoints(0, maxLength));
    }

    private User getUser(Long id){
        return userRepository.findById(id).orElseThrow(
                () -> new BusinessException(ErrorCode.USER_NOT_FOUND)
        );
    }
}
