package com.example.chichi.domain.sse;

import com.example.chichi.domain.bot.dto.PlaybackFailureResponse;
import com.example.chichi.domain.song.dto.SongListResponse;
import com.example.chichi.domain.song.dto.SongResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;

@Slf4j
@Service
public class SseService {
    private static final long HEARTBEAT_INTERVAL_MS = 30_000L;

    // 같은 계정으로 여러 탭/기기가 연결될 수 있으므로 사용자당 emitter를 여러 개 보관
    private final Map<Long, Set<SseEmitter>> emitters = new ConcurrentHashMap<>();

    public SseEmitter createConnection(long userId) {
        SseEmitter emitter = new SseEmitter(30 * 60 * 1000L);
        this.emitters.computeIfAbsent(userId, id -> new CopyOnWriteArraySet<>()).add(emitter);

        // 종료된 emitter만 제거하여 같은 사용자의 다른 연결은 유지
        emitter.onCompletion(() -> removeEmitter(userId, emitter));
        emitter.onTimeout(() -> removeEmitter(userId, emitter));
        emitter.onError(e -> removeEmitter(userId, emitter));

        try {
            emitter.send(SseEmitter.event().name("connect").data("connected"));
        } catch (IOException e) {
            removeEmitter(userId, emitter);
        }
        return emitter;
    }

    public void broadcast(long userId, SongResponse song) {
        SongListResponse.SongSimpleResponse data =
                new SongListResponse.SongSimpleResponse(song.songId(), song.title(), song.uploader(), song.image(), song.videoId(), false);
        sendToUser(userId, "recentSongUpdate", data);
    }

    public void broadcastPlaybackFailure(long userId, PlaybackFailureResponse response) {
        sendToUser(userId, "playbackFailure", response);
    }

    // nginx proxy_read_timeout(60s)으로 SSE 연결이 끊기지 않도록 주기적으로 comment 전송
    @Scheduled(fixedRate = HEARTBEAT_INTERVAL_MS)
    public void sendHeartbeat() {
        emitters.forEach((userId, userEmitters) -> {
            for (SseEmitter emitter : userEmitters) {
                try {
                    emitter.send(SseEmitter.event().comment("ping"));
                } catch (IOException e) {
                    removeEmitter(userId, emitter);
                }
            }
        });
    }

    private void sendToUser(long userId, String eventName, Object data) {
        Set<SseEmitter> userEmitters = emitters.get(userId);
        if (userEmitters == null) {
            return;
        }
        for (SseEmitter emitter : userEmitters) {
            try {
                emitter.send(SseEmitter.event().name(eventName).data(data));
            } catch (IOException e) {
                removeEmitter(userId, emitter);
            }
        }
    }

    // emitter를 제거하고, 사용자의 연결이 모두 사라지면 키도 함께 제거 (원자적 처리)
    private void removeEmitter(long userId, SseEmitter emitter) {
        emitters.computeIfPresent(userId, (id, userEmitters) -> {
            userEmitters.remove(emitter);
            return userEmitters.isEmpty() ? null : userEmitters;
        });
    }
}
