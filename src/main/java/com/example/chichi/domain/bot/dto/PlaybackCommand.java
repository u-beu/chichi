package com.example.chichi.domain.bot.dto;

public record PlaybackCommand(
        String action,
        Long discordId,
        String query,
        String videoId,
        String mode
) {
    private static final String ACTION_PLAYBACK = "playback";

    public static PlaybackCommand playback(Long discordId, String query, String videoId, PlaybackMode mode) {
        return new PlaybackCommand(ACTION_PLAYBACK, discordId, query, videoId, mode.getCode());
    }
}
