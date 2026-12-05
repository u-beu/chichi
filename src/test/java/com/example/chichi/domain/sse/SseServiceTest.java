package com.example.chichi.domain.sse;

import com.example.chichi.domain.bot.dto.PlaybackFailureResponse;
import com.example.chichi.domain.song.dto.SongResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArraySet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class SseServiceTest {

    private final SseService sseService = new SseService();

    @SuppressWarnings("unchecked")
    private Map<Long, Set<SseEmitter>> emitters() {
        return (Map<Long, Set<SseEmitter>>) ReflectionTestUtils.getField(sseService, "emitters");
    }

    private void fireCompletion(SseEmitter emitter) {
        ((Runnable) ReflectionTestUtils.getField(emitter, "completionCallback")).run();
    }

    private SseEmitter registerMockEmitter(long userId) {
        SseEmitter emitter = mock(SseEmitter.class);
        emitters().computeIfAbsent(userId, id -> new CopyOnWriteArraySet<>()).add(emitter);
        return emitter;
    }

    /**
     * [목적] 같은 사용자가 여러 탭/기기로 연결해도 emitter가 모두 유지되는지 확인한다.
     *
     * [검증]
     * 1. 같은 userId로 두 번 연결하면 두 emitter가 모두 등록된다.
     */
    @Test
    @DisplayName("같은 사용자가 여러 번 연결하면 emitter가 모두 유지된다.")
    void createConnection_multipleEmitters() {
        long userId = 1L;
        SseEmitter first = sseService.createConnection(userId);
        SseEmitter second = sseService.createConnection(userId);

        assertThat(emitters().get(userId)).containsExactlyInAnyOrder(first, second);
    }

    /**
     * [목적] 한 연결이 종료되어도 같은 사용자의 다른 연결은 유지되는지 확인한다.
     *
     * [검증]
     * 1. 이전 emitter의 종료 콜백이 실행되어도 다른 emitter는 유지된다.
     */
    @Test
    @DisplayName("한 연결이 종료되어도 같은 사용자의 다른 emitter는 제거되지 않는다.")
    void createConnection_oneEmitterCompletion() {
        long userId = 1L;
        SseEmitter oldEmitter = sseService.createConnection(userId);
        SseEmitter newEmitter = sseService.createConnection(userId);

        fireCompletion(oldEmitter);

        assertThat(emitters().get(userId)).containsExactly(newEmitter);
    }

    /**
     * [목적] 사용자의 모든 연결이 종료되면 사용자 항목이 제거되는지 확인한다.
     *
     * [검증]
     * 1. 모든 emitter의 종료 콜백이 실행되면 해당 사용자의 키가 제거된다.
     */
    @Test
    @DisplayName("모든 연결이 종료되면 사용자 항목이 제거된다.")
    void createConnection_allEmittersCompletion() {
        long userId = 1L;
        SseEmitter first = sseService.createConnection(userId);
        SseEmitter second = sseService.createConnection(userId);

        fireCompletion(first);
        fireCompletion(second);

        assertThat(emitters()).doesNotContainKey(userId);
    }

    /**
     * [목적] 사용자의 모든 연결로 최근 재생 곡 이벤트가 전송되는지 확인한다.
     *
     * [검증]
     * 1. 같은 사용자의 두 emitter 모두에 send가 호출된다.
     * 2. 다른 사용자의 emitter에는 전송되지 않는다.
     */
    @Test
    @DisplayName("broadcast는 해당 사용자의 모든 emitter에 전송한다.")
    void broadcast_allEmitters() throws IOException {
        SseEmitter first = registerMockEmitter(1L);
        SseEmitter second = registerMockEmitter(1L);
        SseEmitter other = registerMockEmitter(2L);

        sseService.broadcast(1L, new SongResponse(10L, "title", "uploader", "image", "videoId"));

        verify(first).send(any(SseEmitter.SseEventBuilder.class));
        verify(second).send(any(SseEmitter.SseEventBuilder.class));
        org.mockito.Mockito.verifyNoInteractions(other);
    }

    /**
     * [목적] 재생 실패 이벤트도 사용자의 모든 연결로 전송되는지 확인한다.
     *
     * [검증]
     * 1. 같은 사용자의 두 emitter 모두에 send가 호출된다.
     */
    @Test
    @DisplayName("broadcastPlaybackFailure는 해당 사용자의 모든 emitter에 전송한다.")
    void broadcastPlaybackFailure_allEmitters() throws IOException {
        SseEmitter first = registerMockEmitter(1L);
        SseEmitter second = registerMockEmitter(1L);

        sseService.broadcastPlaybackFailure(1L, new PlaybackFailureResponse("not_in_voice", "message"));

        verify(first).send(any(SseEmitter.SseEventBuilder.class));
        verify(second).send(any(SseEmitter.SseEventBuilder.class));
    }

    /**
     * [목적] 전송에 실패한 emitter만 제거되고 정상 연결은 유지되는지 확인한다.
     *
     * [검증]
     * 1. 전송 실패한 emitter는 제거된다.
     * 2. 정상 emitter는 전송을 받고 유지된다.
     */
    @Test
    @DisplayName("전송에 실패한 emitter만 제거된다.")
    void broadcast_removesOnlyFailedEmitter() throws IOException {
        SseEmitter failed = registerMockEmitter(1L);
        SseEmitter healthy = registerMockEmitter(1L);
        doThrow(new IOException("closed")).when(failed).send(any(SseEmitter.SseEventBuilder.class));

        sseService.broadcast(1L, new SongResponse(10L, "title", "uploader", "image", "videoId"));

        verify(healthy).send(any(SseEmitter.SseEventBuilder.class));
        assertThat(emitters().get(1L)).containsExactly(healthy);
    }

    /**
     * [목적] 연결이 없는 사용자에게 전송해도 예외가 발생하지 않는지 확인한다.
     *
     * [검증]
     * 1. 예외 없이 종료된다.
     */
    @Test
    @DisplayName("연결이 없는 사용자에게 broadcast해도 예외가 발생하지 않는다.")
    void broadcast_noEmitter() {
        assertThatNoException().isThrownBy(() ->
                sseService.broadcast(1L, new SongResponse(10L, "title", "uploader", "image", "videoId")));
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

        assertThat(emitters().get(userId)).containsExactly(emitter);
    }

    /**
     * [목적] heartbeat가 모든 사용자의 모든 연결에 전송되고, 실패한 연결만 제거되는지 확인한다.
     *
     * [검증]
     * 1. 정상 emitter들은 heartbeat를 받는다.
     * 2. 전송 실패한 emitter만 제거된다.
     */
    @Test
    @DisplayName("heartbeat는 모든 emitter에 전송하고 실패한 emitter만 제거한다.")
    void sendHeartbeat_multipleEmitters() throws IOException {
        SseEmitter failed = registerMockEmitter(1L);
        SseEmitter healthy = registerMockEmitter(1L);
        SseEmitter otherUser = registerMockEmitter(2L);
        doThrow(new IOException("closed")).when(failed).send(any(SseEmitter.SseEventBuilder.class));

        sseService.sendHeartbeat();

        verify(healthy).send(any(SseEmitter.SseEventBuilder.class));
        verify(otherUser).send(any(SseEmitter.SseEventBuilder.class));
        assertThat(emitters().get(1L)).containsExactly(healthy);
        assertThat(emitters().get(2L)).containsExactly(otherUser);
    }
}
