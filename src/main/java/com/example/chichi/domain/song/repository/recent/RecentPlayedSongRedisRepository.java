package com.example.chichi.domain.song.repository.recent;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.stereotype.Repository;

import java.time.Duration;
import java.util.List;
import java.util.Set;

@Slf4j
@Repository
@RequiredArgsConstructor
public class RecentPlayedSongRedisRepository {
    private final StringRedisTemplate redisTemplate;
    private final String KEY_PREFIX = "recent:user:";
    private final String GUEST_KEY_PREFIX = "guest:recent-played:";
    private final Duration GUEST_TTL = Duration.ofHours(24);

    public void save(Long userId, Long songId, Long lastPlayedAt) {
        redisTemplate.opsForZSet()
                .add(KEY_PREFIX + userId, String.valueOf(songId), lastPlayedAt);
    }

    public void deleteByUserIdAndSongId(Long userId, Long songId) {
        redisTemplate.opsForZSet()
                .remove(KEY_PREFIX + userId, String.valueOf(songId));
    }

    public void deleteOverLimit(String userId, int limit) {
        redisTemplate.opsForZSet()
                .removeRange(KEY_PREFIX + userId, 0, -(limit + 1));
    }

    public List<Long> findRecentPlayedSongIdsByUserIdLatest(Long userId) {
        Set<String> values = redisTemplate.opsForZSet()
                .reverseRange(KEY_PREFIX + userId, 0, -1);
        if (values == null || values.isEmpty()) {
            return List.of();
        }
        return values.stream()
                .map(Long::parseLong)
                .toList();
    }

    public void saveGuest(Long discordId, Long songId, Long lastPlayedAt) {
        String key = GUEST_KEY_PREFIX + discordId;
        redisTemplate.opsForZSet().add(key, String.valueOf(songId), lastPlayedAt);
        redisTemplate.expire(key, GUEST_TTL);
    }

    public void deleteGuestOverLimit(Long discordId, int limit) {
        redisTemplate.opsForZSet()
                .removeRange(GUEST_KEY_PREFIX + discordId, 0, -(limit + 1));
    }

    public Set<ZSetOperations.TypedTuple<String>> findGuestWithScores(Long discordId) {
        return redisTemplate.opsForZSet()
                .reverseRangeWithScores(GUEST_KEY_PREFIX + discordId, 0, -1);
    }

    public void deleteGuest(Long discordId) {
        redisTemplate.delete(GUEST_KEY_PREFIX + discordId);
    }
}
