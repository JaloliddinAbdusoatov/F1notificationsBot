package testTgbot.F1notification.bot;

import testTgbot.F1notification.user.UserEntity;
import testTgbot.F1notification.user.UserRegistrationService;

import java.util.Locale;
import java.util.Optional;

public enum ReminderType {
    RACE, QUALIFYING, SPRINT;

    public String code() { return name().toLowerCase(Locale.ROOT); }

    public static ReminderType fromCode(String code) { return valueOf(code.toUpperCase(Locale.ROOT)); }

    public static Optional<ReminderType> fromSession(String session) {
        return Optional.ofNullable(switch (session == null ? "" : session) {
            case "Race" -> RACE;
            case "Qualifying", "Sprint Qualifying", "Sprint Shootout" -> QUALIFYING;
            case "Sprint" -> SPRINT;
            default -> null;
        });
    }

    public boolean enabled(UserEntity user) {
        return switch (this) {
            case RACE -> user.isNotifyRace();
            case QUALIFYING -> user.isNotifyQuali();
            case SPRINT -> user.isNotifySprint();
        };
    }

    public void set(UserRegistrationService users, long chatId, boolean enabled) {
        switch (this) {
            case RACE -> users.setNotifyRace(chatId, enabled);
            case QUALIFYING -> users.setNotifyQuali(chatId, enabled);
            case SPRINT -> users.setNotifySprint(chatId, enabled);
        }
    }
}
