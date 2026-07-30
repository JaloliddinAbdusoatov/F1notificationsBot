package testTgbot.F1notification.user;

import java.time.ZoneId;

/**
 * Per-user display preferences used when formatting bot messages.
 */
public record DisplayOptions(
        ZoneId zoneId,
        Integer favoriteDriverNumber,
        String favoriteTeam
) {
    public static DisplayOptions defaults() {
        return new DisplayOptions(ZoneId.of("UTC"), null, null);
    }

    public static DisplayOptions from(UserEntity user) {
        ZoneId zone;
        try {
            zone = ZoneId.of(user.getTimezone() != null ? user.getTimezone() : "UTC");
        } catch (Exception e) {
            zone = ZoneId.of("UTC");
        }
        return new DisplayOptions(zone, user.getFavoriteDriverNumber(), user.getFavoriteTeam());
    }
}
