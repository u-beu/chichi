package com.example.chichi.domain.song.controller;

import com.example.chichi.config.auth.customAnnotation.AuthUserId;
import com.example.chichi.domain.song.dto.*;
import com.example.chichi.global.ApiResponse;
import com.example.chichi.domain.song.service.SongService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class SongController {

    private final SongService songService;

    @DeleteMapping("/api/users/me/recent-played-songs/{song-id}")
    public ResponseEntity<ApiResponse<String>> removeRecentPlayedSong(@PathVariable("song-id") Long songId,
                                                                      @AuthUserId Long userId) {
        songService.removeRecentPlayedSong(userId, songId);
        return ResponseEntity.ok(
                ApiResponse.ok("최근 재생곡 삭제에 성공하였습니다.")
        );
    }

    @GetMapping("/api/users/me/recent-played-songs")
    public ResponseEntity<ApiResponse<SongListResponse>> getRecentPlayedSongList(@AuthUserId Long userId) {
        SongListResponse response = songService.getRecentPlayedSongList(userId);
        return ResponseEntity.ok(
                ApiResponse.ok("최근 재생곡 리스트 조회에 성공하였습니다.", response)
        );
    }

    @PostMapping("/api/songs/{song-id}/like")
    public ResponseEntity<ApiResponse<SongLikeResponse>> toggleSongLikeButton(@PathVariable("song-id") Long songId,
                                                                              @AuthUserId Long userId) {
        SongLikeResponse response = songService.toggleSongLikeButton(songId, userId);
        String message = response.isLiked() ?
                "곡 [좋아요]에 성공하였습니다." : "곡 [좋아요 취소]에 성공하였습니다.";
        return ResponseEntity.ok(
                ApiResponse.ok(message, response)
        );
    }

    @GetMapping("/api/songs/like")
    public ResponseEntity<ApiResponse<SongListResponse>> getLikedSongList(@AuthUserId Long userId) {
        SongListResponse response = songService.getLikedSongList(userId);
        return ResponseEntity.ok(
                ApiResponse.ok("좋아요 곡 리스트 조회에 성공하였습니다.", response)
        );
    }
}
