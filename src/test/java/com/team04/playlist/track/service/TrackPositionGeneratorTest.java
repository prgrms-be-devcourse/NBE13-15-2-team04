package com.team04.playlist.track.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.team04.playlist.global.exception.BusinessException;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TrackPositionGeneratorTest {

    private final TrackPositionGenerator generator = new TrackPositionGenerator();

    @Test
    @DisplayName("첫 곡은 a0")
    void firstKey() {
        assertThat(generator.after(null)).isEqualTo("a0");
    }

    @Test
    @DisplayName("마지막 자리를 한 칸 올림: a0 → a1, a9 → aa")
    void increaseLastChar() {
        assertThat(generator.after("a0")).isEqualTo("a1");
        assertThat(generator.after("a9")).isEqualTo("aa");
    }

    @Test
    @DisplayName("z는 앞자리로 올림: az → b0")
    void carry() {
        assertThat(generator.after("az")).isEqualTo("b0");
    }

    @Test
    @DisplayName("모든 자리가 z면 한 글자를 붙임: zz → zz0")
    void appendWhenAllZ() {
        assertThat(generator.after("zz")).isEqualTo("zz0");
    }

    @Test
    @DisplayName("계속 추가해도 글자 순서대로 정렬된다")
    void keysStaySorted() {
        List<String> keys = new ArrayList<>();
        String key = null;
        for (int i = 0; i < 1000; i++) {
            key = generator.after(key);
            keys.add(key);
        }

        // DB(ascii_bin)와 같은 방식인 글자 코드 순서로 비교
        assertThat(keys).isSorted();
        assertThat(keys).doesNotHaveDuplicates();
    }

    @Test
    @DisplayName("a0 ~ zz 범위(936개)까지는 정렬 키가 2글자로 유지된다")
    void keysStayShort() {
        String key = null;
        for (int i = 0; i < 936; i++) {
            key = generator.after(key);
            assertThat(key).hasSize(2);
        }
        assertThat(key).isEqualTo("zz");
    }

    @Test
    @DisplayName("허용하지 않는 글자가 있으면 400 INVALID_POSITION")
    void invalidKey() {
        assertThatThrownBy(() -> generator.after("A0")).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> generator.after("")).isInstanceOf(BusinessException.class);
    }
}
