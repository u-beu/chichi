package com.example.chichi.domain.song.service;

import com.example.chichi.domain.song.dto.*;
import com.example.chichi.domain.song.repository.recent.RecentPlayedSongRedisRepository;
import com.example.chichi.domain.song.repository.songlike.SongLikeRepository;
import com.example.chichi.domain.song.repository.SongRepository;
import com.example.chichi.global.exception.ApiException;
import com.example.chichi.global.exception.ExceptionType;
import com.example.chichi.domain.song.entity.Song;
import com.example.chichi.domain.song.entity.SongLike;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class SongService {
    private final SongRepository songRepository;
    private final RecentPlayedSongRedisRepository recentPlayedSongRepository;
    private final SongLikeRepository songLikeRepository;

    private final int RECENT_SONG_LIMIT = 30;

    @Transactional
    public SongResponse addSong(String title, String uploader, String image,
                                String videoId) {
        Optional<Song> optionalSong = songRepository.findByVideoId(videoId);
        if (optionalSong.isPresent()) {
            return new SongResponse(optionalSong.get());
        } else {
            Song saved = songRepository.save(Song.builder()
                    .title(title)
                    .uploader(uploader)
                    .image(image)
                    .videoId(videoId)
                    .build()
            );
            return new SongResponse(saved);
        }
    }

    @Transactional
    public void removeSong(Long songId) {
        songLikeRepository.deleteBySongId(songId);
        songRepository.deleteById(songId);
    }

    public SongResponse getSong(Long id) {
        Song song = songRepository.findById(id).orElseThrow(
                () -> new ApiException(ExceptionType.SONG_NOT_FOUND));
        return new SongResponse(song);
    }

    public CheckSongResponse isRegisteredSong(String videoId) {
        Optional<Song> optionalSong = songRepository.findByVideoId(videoId);
        return new CheckSongResponse(
                optionalSong.isPresent(),
                optionalSong.map(Song::getId).orElse(null));
    }

    @Transactional
    public void addRecentPlayedSong(Long userId, Long songId) {
        long score = LocalDateTime.now()
                .atZone(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli();
        recentPlayedSongRepository.save(userId, songId, score);
        recentPlayedSongRepository.deleteOverLimit(String.valueOf(userId), RECENT_SONG_LIMIT);
    }

    @Transactional
    public void addGuestRecentPlayedSong(Long discordId, Long songId) {
        long score = LocalDateTime.now()
                .atZone(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli();
        recentPlayedSongRepository.saveGuest(discordId, songId, score);
        recentPlayedSongRepository.deleteGuestOverLimit(discordId, RECENT_SONG_LIMIT);
    }

    @Transactional
    public void migrateGuestRecentPlayedSongs(Long discordId, Long userId) {
        Set<ZSetOperations.TypedTuple<String>> guestSongs =
                recentPlayedSongRepository.findGuestWithScores(discordId);
        if (guestSongs == null || guestSongs.isEmpty()) {
            return;
        }
        for (ZSetOperations.TypedTuple<String> tuple : guestSongs) {
            if (tuple.getValue() == null || tuple.getScore() == null) {
                continue;
            }
            recentPlayedSongRepository.save(
                    userId, Long.parseLong(tuple.getValue()), tuple.getScore().longValue());
        }
        recentPlayedSongRepository.deleteOverLimit(String.valueOf(userId), RECENT_SONG_LIMIT);
        recentPlayedSongRepository.deleteGuest(discordId);
    }

    @Transactional
    public void removeRecentPlayedSong(Long userId, Long songId) {
        recentPlayedSongRepository.deleteByUserIdAndSongId(userId, songId);
    }

    public SongListResponse getRecentPlayedSongList(Long userId) {
        List<Long> recentSongIds = recentPlayedSongRepository.findRecentPlayedSongIdsByUserIdLatest(userId);
        Set<Long> likedSongIds = likedSongScoresByUserId(userId)
                .stream()
                .map(SongScoreDto::songId)
                .collect(Collectors.toSet());

        Set<SongListResponse.SongSimpleResponse> items = songRepository.findRecentSongSimplesByIds(recentSongIds, likedSongIds);

        Map<Long, SongListResponse.SongSimpleResponse> itemMap = items.stream()
                .collect(Collectors.toMap(
                        SongListResponse.SongSimpleResponse::songId,
                        item -> item));

        List<SongListResponse.SongSimpleResponse> sortedItems = recentSongIds.stream()
                .map(itemMap::get)
                .filter(Objects::nonNull)
                .toList();

        return new SongListResponse(
                sortedItems, new SongListResponse.Meta(sortedItems.size(), RECENT_SONG_LIMIT));
    }

    public SongLikeResponse toggleSongLikeButton(Long songId, Long userId) {
        Optional<SongLike> songlike = songLikeRepository.findByUserIdAndSongId(userId, songId);

        if (songlike.isPresent()) {
            songLikeRepository.delete(songlike.get());
            return new SongLikeResponse(false);
        }

        long score = LocalDateTime.now()
                .atZone(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli();
        try {
            songLikeRepository.save(SongLike.builder()
                    .userId(userId).songId(songId).score(score).build());
        } catch (DataIntegrityViolationException e) {
            log.debug("[SONGLIKE] 동시 요청으로 이미 좋아요 처리됨 userId={}, songId={}", userId, songId);
        }
        return new SongLikeResponse(true);
    }

    public SongListResponse getLikedSongList(Long userId) {
        Set<SongScoreDto> likedSongScores = likedSongScoresByUserId(userId);
        List<Long> sortedLikedSongIds = likedSongScores.stream()
                .sorted(Comparator.comparingDouble(SongScoreDto::score).reversed())
                .map(SongScoreDto::songId)
                .toList();

        Set<SongListResponse.SongSimpleResponse> items = songRepository.findLikedSongSimplesByIds(sortedLikedSongIds);

        Map<Long, SongListResponse.SongSimpleResponse> itemMap = items.stream()
                .collect(Collectors.toMap(
                        SongListResponse.SongSimpleResponse::songId,
                        item -> item));

        List<SongListResponse.SongSimpleResponse> sortedItems = sortedLikedSongIds.stream()
                .map(itemMap::get)
                .filter(Objects::nonNull)
                .toList();

        return new SongListResponse(
                sortedItems, new SongListResponse.Meta(sortedItems.size(), sortedItems.size()));
    }

    private Set<SongScoreDto> likedSongScoresByUserId(Long userId) {
        return songLikeRepository.findLikedSongScoresByUserIdFromDB(userId);
    }
}
