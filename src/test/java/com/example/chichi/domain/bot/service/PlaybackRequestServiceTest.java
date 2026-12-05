package com.example.chichi.domain.bot.service;

import com.example.chichi.domain.bot.dto.PlaybackRequest;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.ListOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class PlaybackRequestServiceTest {

    private static final long DISCORD_ID = 2L;

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private ListOperations<String, String> listOperations;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private PlaybackRequestService playbackRequestService;

    @BeforeEach
    void setUp() {
        playbackRequestService = new PlaybackRequestService(redisTemplate, objectMapper);
        ReflectionTestUtils.setField(playbackRequestService, "queueKey", "bot:commands");
        given(redisTemplate.opsForList()).willReturn(listOperations);
    }

    /**
     * [목적] 재생 요청 시 제목/가수로 만든 query가 bot:commands 큐에 발행되는지 확인한다.
     *
     * [검증]
     * 1. action이 playback이다.
     * 2. discordId가 요청한 사용자와 일치한다.
     * 3. query가 "제목 가수" 형태이다.
     * 4. videoId가 요청의 videoId와 일치한다.
     * 5. guild_id 필드가 포함되지 않는다.
     * 6. 요청의 mode(add)가 그대로 발행된다.
     */
    @Test
    @DisplayName("요청의 제목/가수로 query를 만들어 bot:commands에 발행한다.")
    void requestPlayback() throws Exception {
        playbackRequestService.requestPlayback(DISCORD_ID, new PlaybackRequest("test-title", "test-uploader", "test-videoId", "add"));

        JsonNode json = publishedPayload();
        assertThat(json.get("action").asText()).isEqualTo("playback");
        assertThat(json.get("discordId").asLong()).isEqualTo(DISCORD_ID);
        assertThat(json.get("query").asText()).isEqualTo("test-title test-uploader");
        assertThat(json.get("videoId").asText()).isEqualTo("test-videoId");
        assertThat(json.has("guild_id")).isFalse();
        assertThat(json.get("mode").asText()).isEqualTo("add");
    }

    /**
     * [목적] 가수 정보가 없는 재생 요청은 제목만으로 query가 만들어지는지 확인한다.
     *
     * [검증]
     * 1. 발행된 query가 제목과 같다.
     */
    @Test
    @DisplayName("가수가 비어 있으면 제목만 query로 발행한다.")
    void requestPlayback_withoutUploader() throws Exception {
        playbackRequestService.requestPlayback(DISCORD_ID, new PlaybackRequest("test-title", null, "test-videoId", null));

        assertThat(publishedPayload().get("query").asText()).isEqualTo("test-title");
    }

    /**
     * [목적] mode가 없거나 알 수 없는 값이면 기본값 play로 발행되는지 확인한다.
     *
     * [검증]
     * 1. null, 빈 문자열, 알 수 없는 값, 대문자 값 모두 발행된 mode가 play이다.
     */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"foo", "ADD"})
    @DisplayName("mode가 없거나 알 수 없는 값이면 play로 발행한다.")
    void requestPlayback_defaultMode(String mode) throws Exception {
        playbackRequestService.requestPlayback(DISCORD_ID, new PlaybackRequest("test-title", "test-uploader", "test-videoId", mode));

        assertThat(publishedPayload().get("mode").asText()).isEqualTo("play");
    }

    /**
     * [목적] mode가 play이면 그대로 play로 발행되는지 확인한다.
     *
     * [검증]
     * 1. 발행된 mode가 play이다.
     */
    @Test
    @DisplayName("mode가 play이면 play로 발행한다.")
    void requestPlayback_playMode() throws Exception {
        playbackRequestService.requestPlayback(DISCORD_ID, new PlaybackRequest("test-title", "test-uploader", "test-videoId", "play"));

        assertThat(publishedPayload().get("mode").asText()).isEqualTo("play");
    }

    private JsonNode publishedPayload() throws Exception {
        ArgumentCaptor<String> payload = ArgumentCaptor.forClass(String.class);
        verify(listOperations).leftPush(eq("bot:commands"), payload.capture());
        return objectMapper.readTree(payload.getValue());
    }
}
