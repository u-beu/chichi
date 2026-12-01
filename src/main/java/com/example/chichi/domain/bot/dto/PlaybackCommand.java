package com.example.chichi.domain.bot.dto;

public record PlaybackCommand(
        String action,
        Long discordId,
        String query,
        String videoId
) {
    private static final String ACTION_PLAYBACK = "playback";

    public static PlaybackCommand playback(Long discordId, String query, String videoId) {
        return new PlaybackCommand(ACTION_PLAYBACK, discordId, query, videoId);
    }
}
