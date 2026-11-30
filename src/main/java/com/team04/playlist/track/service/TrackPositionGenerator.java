package com.team04.playlist.track.service;

import com.team04.playlist.global.exception.BusinessException;
import com.team04.playlist.global.exception.ErrorCode;
import com.team04.playlist.track.entity.PlaylistTrack;
import org.springframework.stereotype.Component;

// 곡 순서를 정하는 정렬 키(a0, a1, ..., az, b0 ...) 생성
// 사용하는 글자와 첫 키는 PlaylistTrack에 정의된 도메인 규칙을 따른다.
@Component
public class TrackPositionGenerator {

    private static final String DIGITS = PlaylistTrack.POSITION_DIGITS;

    // 마지막 정렬 키 바로 뒤의 키 (곡이 없으면 첫 키)
    public String after(String last) {
        if (last == null) {
            return PlaylistTrack.FIRST_POSITION;
        }
        validate(last);

        char[] chars = last.toCharArray();
        for (int i = chars.length - 1; i >= 0; i--) {
            int index = DIGITS.indexOf(chars[i]);
            if (index < DIGITS.length() - 1) {
                // 이 자리를 한 칸 올리면 끝 (뒷자리는 이미 0으로 바뀜)
                chars[i] = DIGITS.charAt(index + 1);
                return new String(chars);
            }
            // z는 0으로 바꾸고 앞자리로 올림
            chars[i] = DIGITS.charAt(0);
        }
        // 모든 자리가 z였으면 원래 키 뒤에 한 글자를 붙임 (zz → zz0)
        return last + DIGITS.charAt(0);
    }

    private void validate(String key) {
        if (key.isEmpty()) {
            throw new BusinessException(ErrorCode.INVALID_POSITION);
        }
        for (char c : key.toCharArray()) {
            if (DIGITS.indexOf(c) < 0) {
                throw new BusinessException(ErrorCode.INVALID_POSITION);
            }
        }
    }
}
