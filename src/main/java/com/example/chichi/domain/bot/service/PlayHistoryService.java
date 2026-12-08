package com.example.chichi.domain.bot.service;

import com.example.chichi.domain.bot.dto.PlayHistoryMessage;
import com.example.chichi.domain.song.service.SongService;
import com.example.chichi.domain.song.dto.SongResponse;
import com.example.chichi.domain.user.service.UserService;
import com.example.chichi.domain.sse.SseService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
@RequiredArgsConstructor
public class PlayHistoryService {
    private final SseService sseService;
    private final SongService songService;
    private final UserService userService;

    public void handle(PlayHistoryMessage message) {
        SongResponse recentPlayedSong = songService.addSong(
                message.title(),
                message.uploader(),
                message.image(),
                message.videoId());
        Optional<Long> userId = userService.findUserIdByDiscordId(message.discordId());
        if (userId.isPresent()) {
            songService.addRecentPlayedSong(userId.get(), recentPlayedSong.songId());
            sseService.broadcast(userId.get(), recentPlayedSong);
        } else {
            songService.addGuestRecentPlayedSong(message.discordId(), recentPlayedSong.songId());
        }
    }
}
