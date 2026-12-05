package com.example.chichi.domain.bot.dto;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.Arrays;

@Getter
@RequiredArgsConstructor
public enum PlaybackMode {
    PLAY("play"),
    ADD("add");

    private final String code;

    // 없거나 알 수 없는 값은 PLAY로 처리해 기존 요청과 호환
    public static PlaybackMode from(String code) {
        return Arrays.stream(values())
                .filter(mode -> mode.code.equals(code))
                .findFirst()
                .orElse(PLAY);
    }
}
