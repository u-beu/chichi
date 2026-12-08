package com.example.chichi.domain.song.repository.recent;

import com.redis.testcontainers.RedisContainer;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;

class RecentPlayedSongRedisRepositoryTest {
    private static RedisContainer redisContainer = new RedisContainer("redis:7.2-alpine");
    private static StringRedisTemplate redisTemplate;
    private static RecentPlayedSongRedisRepository recentPlayedSongRepository;

    @BeforeAll
    static void setup() {
        redisContainer.start();

        String host = redisContainer.getHost();
        Integer port = redisContainer.getFirstMappedPort();

        RedisStandaloneConfiguration config = new RedisStandaloneConfiguration(host, port);
        LettuceConnectionFactory lettuce = new LettuceConnectionFactory(config);
        lettuce.afterPropertiesSet();

        redisTemplate = new StringRedisTemplate();
        redisTemplate.setConnectionFactory(lettuce);
        redisTemplate.afterPropertiesSet();

        recentPlayedSongRepository = new RecentPlayedSongRedisRepository(redisTemplate);
    }

    @BeforeEach
    void clearRepository() {
        redisTemplate.getConnectionFactory().getConnection().flushAll();
    }

    /**
     * [목적] 최근 재생곡을 한도(30개) 초과로 저장한 뒤 한도로 제한하면 가장 오래된 곡부터 삭제되는지 확인한다.
     *
     * [검증]
     * 1. 35개 저장 직후 가장 오래된 곡(1)이 첫 번째이다.
     * 2. deleteOverLimit(30) 이후 가장 오래된 곡이 6으로 바뀐다(5개 삭제).
     */
    @Test
    @DisplayName("최근 재생곡 35개를 저장한 후 30개로 제한하면 가장 오래된 곡 5개가 없어진다.")
    void save_deleteOverLimit() {
        long userId = 123L;
        List<Long> songIds = LongStream.rangeClosed(1, 35)
                .boxed()
                .toList();

        // 1(과거, score 낮다) ~ 35(최신, score 높다)
        songIds.forEach(e -> recentPlayedSongRepository.save(
                userId,
                e,
                LocalDateTime.now()
                        .plusMinutes(e)
                        .atZone(ZoneId.systemDefault())
                        .toInstant()
                        .toEpochMilli()));

        List<String> allValues = redisTemplate.opsForZSet().range("recent:user:" + userId, 0, -1).stream().toList();
        assertThat(allValues.get(0)).isEqualTo(String.valueOf(1L));

        recentPlayedSongRepository.deleteOverLimit(String.valueOf(userId), 30);

        List<String> limitValues = redisTemplate.opsForZSet().range("recent:user:" + userId, 0, -1).stream().toList();
        assertThat(limitValues.get(0)).isEqualTo(String.valueOf(6L));
    }

    /**
     * [목적] 최근 재생곡 id 목록이 최신순으로 조회되는지 확인한다.
     *
     * [검증]
     * 1. 조회된 개수가 저장한 개수(15)와 같다.
     * 2. 첫 번째가 가장 최신(15), 마지막이 가장 오래된 곡(1)이다.
     */
    @Test
    @DisplayName("최근 재생곡을 최신~과거순으로 가져오는데 성공한다.")
    void getRecentPlayedSongsOrderByLatest() {
        long discordId = 123L;
        List<Long> songIds = LongStream.rangeClosed(1, 15)
                .boxed()
                .toList();
        // 1(과거, score 낮다) ~ 15(최신, score 높다)
        songIds.forEach(e -> recentPlayedSongRepository.save(
                discordId,
                e,
                LocalDateTime.now()
                        .plusMinutes(e)
                        .atZone(ZoneId.systemDefault())
                        .toInstant()
                        .toEpochMilli()));

        List<Long> values = recentPlayedSongRepository.findRecentPlayedSongIdsByUserIdLatest(discordId);

        assertThat(values.size()).isEqualTo(15);
        assertThat(values.get(0)).isEqualTo(15L);
        assertThat(values.get(14)).isEqualTo(1L);
    }

    /**
     * [목적] 비회원 임시 기록이 회원 키와 분리되어 저장되고, 저장 시 TTL(24시간)이 설정/갱신되는지 확인한다.
     *
     * [검증]
     * 1. 비회원 기록이 score 최신순으로 조회된다.
     * 2. 회원 기록 조회에는 영향이 없다.
     * 3. 키 TTL이 24시간 이내로 설정되고, 삭제하면 기록이 사라진다.
     */
    @Test
    @DisplayName("비회원 임시 기록은 회원 키와 분리되어 24시간 TTL로 저장되고 삭제할 수 있다.")
    void saveGuest_ttl_delete() {
        long discordId = 999L;
        recentPlayedSongRepository.saveGuest(discordId, 1L, 1000L);
        recentPlayedSongRepository.saveGuest(discordId, 2L, 2000L);

        var tuples = recentPlayedSongRepository.findGuestWithScores(discordId);
        Long ttl = redisTemplate.getExpire("guest:recent-played:" + discordId);

        assertThat(tuples).extracting(t -> t.getValue()).containsExactly("2", "1");
        assertThat(recentPlayedSongRepository.findRecentPlayedSongIdsByUserIdLatest(discordId)).isEmpty();
        assertThat(ttl).isBetween(86300L, 86400L);

        recentPlayedSongRepository.deleteGuest(discordId);
        assertThat(recentPlayedSongRepository.findGuestWithScores(discordId)).isEmpty();
    }

    /**
     * [목적] 비회원 임시 기록도 한도 초과 시 가장 오래된 곡부터 삭제되는지 확인한다.
     *
     * [검증]
     * 1. 5개 저장 후 deleteGuestOverLimit(3)을 하면 최신 3개(5,4,3)만 남는다.
     */
    @Test
    @DisplayName("비회원 임시 기록이 한도를 넘으면 가장 오래된 곡부터 삭제된다.")
    void deleteGuestOverLimit() {
        long discordId = 999L;
        LongStream.rangeClosed(1, 5)
                .forEach(e -> recentPlayedSongRepository.saveGuest(discordId, e, e * 1000));

        recentPlayedSongRepository.deleteGuestOverLimit(discordId, 3);

        assertThat(recentPlayedSongRepository.findGuestWithScores(discordId))
                .extracting(t -> t.getValue())
                .containsExactly("5", "4", "3");
    }
}
