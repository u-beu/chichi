package com.example.chichi.domain.web;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;

class SseServiceTest {

    private final SseService sseService = new SseService();

    @SuppressWarnings("unchecked")
    private Map<Long, SseEmitter> emitters() {
        return (Map<Long, SseEmitter>) ReflectionTestUtils.getField(sseService, "emitters");
    }

    private void fireCompletion(SseEmitter emitter) {
        ((Runnable) ReflectionTestUtils.getField(emitter, "completionCallback")).run();
    }

    /**
     * [목적] 재연결로 새 emitter가 등록된 뒤 이전 emitter가 종료되어도 새 emitter가 유지되는지 확인한다.
     *
     * [검증]
     * 1. 이전 emitter의 종료 콜백이 실행되어도 해당 사용자의 emitter는 새 emitter로 유지된다.
     */
    @Test
    @DisplayName("이전 연결이 종료되어도 재연결로 등록된 새 emitter는 제거되지 않는다.")
    void createConnection_oldEmitterCompletion() {
        long userId = 1L;
        SseEmitter oldEmitter = sseService.createConnection(userId);
        SseEmitter newEmitter = sseService.createConnection(userId);

        fireCompletion(oldEmitter);

        assertThat(emitters().get(userId)).isSameAs(newEmitter);
    }

    /**
     * [목적] 현재 등록된 emitter가 종료되면 정상적으로 제거되는지 확인한다.
     *
     * [검증]
     * 1. 현재 emitter의 종료 콜백이 실행되면 해당 사용자의 emitter가 제거된다.
     */
    @Test
    @DisplayName("현재 연결이 종료되면 emitter가 제거된다.")
    void createConnection_currentEmitterCompletion() {
        long userId = 1L;
        SseEmitter emitter = sseService.createConnection(userId);

        fireCompletion(emitter);

        assertThat(emitters()).doesNotContainKey(userId);
    }

    /**
     * [목적] heartbeat 전송이 예외 없이 수행되고 연결이 유지되는지 확인한다.
     *
     * [검증]
     * 1. sendHeartbeat가 예외 없이 종료된다.
     * 2. 등록된 emitter가 그대로 유지된다.
     */
    @Test
    @DisplayName("heartbeat를 전송해도 예외 없이 연결이 유지된다.")
    void sendHeartbeat() {
        long userId = 1L;
        SseEmitter emitter = sseService.createConnection(userId);

        assertThatNoException().isThrownBy(sseService::sendHeartbeat);

        assertThat(emitters().get(userId)).isSameAs(emitter);
    }
}
