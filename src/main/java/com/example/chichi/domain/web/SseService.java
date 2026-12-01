package com.example.chichi.domain.web;

import com.example.chichi.domain.bot.dto.PlaybackFailureResponse;
import com.example.chichi.domain.song.dto.SongListResponse;
import com.example.chichi.domain.song.dto.SongResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
public class SseService {
    private static final long HEARTBEAT_INTERVAL_MS = 30_000L;

    private final Map<Long, SseEmitter> emitters = new ConcurrentHashMap<>();

    public SseEmitter createConnection(long userId) {
        SseEmitter emitter = new SseEmitter(30 * 60 * 1000L);
        this.emitters.put(userId, emitter);

        // 재연결로 새 emitter가 등록된 뒤 이전 emitter의 종료 콜백이 새 emitter를 지우지 않도록 자기 자신일 때만 제거
        emitter.onCompletion(() -> this.emitters.remove(userId, emitter));
        emitter.onTimeout(() -> this.emitters.remove(userId, emitter));
        emitter.onError(e -> this.emitters.remove(userId, emitter));

        try {
            emitter.send(SseEmitter.event().name("connect").data("connected"));
        } catch (IOException e) {
            emitters.remove(userId, emitter);
        }
        return emitter;
    }

    public void broadcast(long userId, SongResponse song) {
        SseEmitter emitter = emitters.get(userId);
        SongListResponse.SongSimpleResponse data =
                new SongListResponse.SongSimpleResponse(song.songId(), song.title(), song.uploader(), song.image(), song.videoId(), false);

        if (emitter != null) {
            try {
                emitter.send(
                        SseEmitter.event().name("recentSongUpdate").data(data)
                );
            } catch (IOException e) {
                emitters.remove(userId, emitter);
            }
        }
    }

    public void broadcastPlaybackFailure(long userId, PlaybackFailureResponse response) {
        SseEmitter emitter = emitters.get(userId);
        if (emitter != null) {
            try {
                emitter.send(SseEmitter.event().name("playbackFailure").data(response));
            } catch (IOException e) {
                emitters.remove(userId, emitter);
            }
        }
    }

    // nginx proxy_read_timeout(60s)으로 SSE 연결이 끊기지 않도록 주기적으로 comment 전송
    @Scheduled(fixedRate = HEARTBEAT_INTERVAL_MS)
    public void sendHeartbeat() {
        emitters.forEach((userId, emitter) -> {
            try {
                emitter.send(SseEmitter.event().comment("ping"));
            } catch (IOException e) {
                emitters.remove(userId, emitter);
            }
        });
    }
}
