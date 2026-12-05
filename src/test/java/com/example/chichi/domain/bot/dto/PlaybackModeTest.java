package com.example.chichi.domain.bot.dto;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class PlaybackModeTest {

    /**
     * [목적] 등록된 code는 해당 mode로 변환되는지 확인한다.
     *
     * [검증]
     * 1. "play"는 PLAY, "add"는 ADD로 변환된다.
     */
    @Test
    @DisplayName("등록된 code는 해당 mode로 변환한다.")
    void from() {
        assertThat(PlaybackMode.from("play")).isEqualTo(PlaybackMode.PLAY);
        assertThat(PlaybackMode.from("add")).isEqualTo(PlaybackMode.ADD);
    }

    /**
     * [목적] code가 없거나 알 수 없는 값이면 기본값 PLAY로 변환되는지 확인한다.
     *
     * [검증]
     * 1. null, 빈 문자열, 알 수 없는 값, 대소문자가 다른 값은 PLAY이다.
     */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"foo", "ADD", " add"})
    @DisplayName("없거나 알 수 없는 code는 PLAY로 변환한다.")
    void from_default(String code) {
        assertThat(PlaybackMode.from(code)).isEqualTo(PlaybackMode.PLAY);
    }
}
