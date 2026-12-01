package com.example.chichi.domain.song.controller;

import com.example.chichi.config.auth.customAnnotation.AuthUserId;
import com.example.chichi.domain.song.dto.*;
import com.example.chichi.global.ApiResponse;
import com.example.chichi.domain.song.service.SongService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class SongController {

    private final SongService songService;

    @PostMapping("/api/songs")
    public ResponseEntity<ApiResponse<SongResponse>> addSong(@RequestBody @Valid AddSongRequest request) {
        SongResponse response = songService.addSong(
                request.title(),
                request.uploader(),
                request.image(),
                request.videoId());
        return ResponseEntity.ok(
                ApiResponse.ok("곡 등록에 성공하였습니다.", response)
        );
    }

    @DeleteMapping("/api/songs/{song-id}")
    public ResponseEntity<ApiResponse<String>> removeSong(@PathVariable("song-id") Long songId) {
        songService.removeSong(songId);
        return ResponseEntity.ok(
                ApiResponse.ok("곡 삭제에 성공하였습니다.")
        );
    }

    @GetMapping("/api/songs/{song-id}")
    public ResponseEntity<ApiResponse<SongResponse>> getSong(@PathVariable("song-id") Long songId) {
        SongResponse response = songService.getSong(songId);
        return ResponseEntity.ok(
                ApiResponse.ok("곡 조회에 성공하였습니다", response)
        );
    }

    @GetMapping("/api/songs/{video-id}/check")
    public ResponseEntity<ApiResponse<CheckSongResponse>> isRegisteredSong(@PathVariable("video-id") String videoId) {
        CheckSongResponse response = songService.isRegisteredSong(videoId);
        return ResponseEntity.ok(
                ApiResponse.ok("등록된 곡 여부 조회에 성공하였습니다", response)
        );
    }

    @PostMapping("/api/users/me/recent-played-songs/{song-id}")
    public ResponseEntity<ApiResponse<String>> addRecentPlayedSong(@PathVariable("song-id") Long songId,
                                                                   @AuthUserId Long userId) {
        songService.addRecentPlayedSong(userId, songId);
        return ResponseEntity.ok(
                ApiResponse.ok("최근 재생곡 추가에 성공하였습니다.")
        );
    }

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
