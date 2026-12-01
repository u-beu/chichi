package com.example.chichi.domain.bot.consumer;

import com.example.chichi.domain.bot.dto.PlaybackFailureMessage;
import com.example.chichi.domain.bot.service.PlaybackFailureService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.SmartLifecycle;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Slf4j
@Component
@RequiredArgsConstructor
public class PlaybackFailureConsumer implements SmartLifecycle {
    private static final Duration POP_TIMEOUT = Duration.ofSeconds(5);
    private static final long RETRY_DELAY_MS = 1000L;

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final PlaybackFailureService playbackFailureService;

    @Value("${chichi.queue.playback-failure-key:spring:playback-failure}")
    private String queueKey;

    private volatile boolean running;
    private Thread consumerThread;

    @Override
    public void start() {
        running = true;
        consumerThread = new Thread(this::consume, "playback-failure-consumer");
        consumerThread.start();
    }

    @Override
    public void stop() {
        running = false;
        if (consumerThread != null) {
            consumerThread.interrupt();
        }
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    private void consume() {
        while (running) {
            try {
                String payload = redisTemplate.opsForList().rightPop(queueKey, POP_TIMEOUT);
                if (payload != null) {
                    process(payload);
                }
            } catch (Exception e) {
                if (!running) {
                    return;
                }
                log.error("재생 실패 큐 소비 실패, 재시도합니다.", e);
                try {
                    Thread.sleep(RETRY_DELAY_MS);
                } catch (InterruptedException ie) {
                    return;
                }
            }
        }
    }

    void process(String payload) {
        try {
            PlaybackFailureMessage message = objectMapper.readValue(payload, PlaybackFailureMessage.class);
            playbackFailureService.handle(message);
        } catch (Exception e) {
            log.warn("재생 실패 메시지 처리 실패, 폐기합니다. payload={}", payload, e);
        }
    }
}
