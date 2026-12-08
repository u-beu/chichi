package com.example.chichi.domain.bot.service;

import com.example.chichi.domain.bot.dto.PlayHistoryMessage;
import com.example.chichi.domain.song.entity.Song;
import com.example.chichi.domain.song.service.SongService;
import com.example.chichi.domain.song.dto.SongResponse;
import com.example.chichi.domain.user.service.UserService;
import com.example.chichi.domain.sse.SseService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class PlayHistoryServiceTest {

    @Mock
    private SseService sseService;

    @Mock
    private SongService songService;

    @Mock
    private UserService userService;

    @InjectMocks
    private PlayHistoryService playHistoryService;

    /**
     * [목적] 재생 기록 메시지 처리 시 곡 저장, 최근 재생 목록 갱신, SSE 전송이 모두 수행되는지 확인한다.
     *
     * [검증]
     * 1. 최근 재생 목록에 해당 사용자와 곡이 추가된다.
     * 2. 해당 사용자에게 곡 정보가 SSE로 전송된다.
     */
    @Test
    @DisplayName("재생 기록 메시지를 처리하면 곡 저장, 최근 재생 목록 갱신, SSE 전송이 수행된다.")
    void handle() {
        long userId = 1L;
        long discordId = 2L;
        String title = "test-title";
        String uploader = "test-uploader";
        String videoId = "test-videoId";
        given(userService.findUserIdByDiscordId(eq(discordId))).willReturn(Optional.of(userId));

        Song song = Song.builder()
                .title(title)
                .uploader(uploader)
                .videoId(videoId)
                .build();
        ReflectionTestUtils.setField(song, "id", 3L);
        SongResponse recentSong = new SongResponse(song);
        given(songService.addSong(eq(title), eq(uploader), eq(null), eq(videoId))).willReturn(recentSong);

        playHistoryService.handle(new PlayHistoryMessage(title, uploader, null, videoId, discordId));

        verify(songService).addRecentPlayedSong(eq(userId), eq(recentSong.songId()));
        verify(sseService).broadcast(eq(userId), eq(recentSong));
    }

    /**
     * [목적] 비회원(가입 전) 재생 기록 메시지는 곡만 저장하고 임시 기록에 쌓는지 확인한다.
     *
     * [검증]
     * 1. 비회원 임시 최근 재생 목록에 discordId와 곡이 추가된다.
     * 2. 회원용 최근 재생 목록 갱신과 SSE 전송은 일어나지 않는다.
     */
    @Test
    @DisplayName("비회원이면 곡을 저장하고 임시 재생 기록에만 추가하며 SSE는 전송하지 않는다.")
    void handle_guest() {
        long discordId = 2L;
        given(userService.findUserIdByDiscordId(eq(discordId))).willReturn(Optional.empty());

        Song song = Song.builder()
                .title("title")
                .uploader("uploader")
                .videoId("videoId")
                .build();
        ReflectionTestUtils.setField(song, "id", 3L);
        SongResponse recentSong = new SongResponse(song);
        given(songService.addSong(eq("title"), eq("uploader"), eq(null), eq("videoId"))).willReturn(recentSong);

        playHistoryService.handle(new PlayHistoryMessage("title", "uploader", null, "videoId", discordId));

        verify(songService).addGuestRecentPlayedSong(eq(discordId), eq(recentSong.songId()));
        verify(songService, never()).addRecentPlayedSong(anyLong(), anyLong());
        verifyNoInteractions(sseService);
    }
}
