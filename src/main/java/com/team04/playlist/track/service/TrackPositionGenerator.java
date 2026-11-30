package com.team04.playlist.track.service;

import com.team04.playlist.global.exception.BusinessException;
import com.team04.playlist.global.exception.ErrorCode;
import org.springframework.stereotype.Component;

// 곡 순서를 정하는 정렬 키(a0, a1, ..., az, b0 ...) 생성
// 정렬 키는 DB에서 글자 순서(ascii_bin)로 정렬된다. 숫자(0~9)가 소문자(a~z)보다 앞에 온다.
@Component
public class TrackPositionGenerator {

    static final String DIGITS = "0123456789abcdefghijklmnopqrstuvwxyz";
    static final String FIRST_KEY = "a0";

    // 마지막 정렬 키 바로 뒤의 키 (곡이 없으면 첫 키)
    public String after(String last) {
        if (last == null) {
            return FIRST_KEY;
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
