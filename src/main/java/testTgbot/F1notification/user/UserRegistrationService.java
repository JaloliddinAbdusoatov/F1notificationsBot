package testTgbot.F1notification.user;

/**
 * User registration and preference management.
 */
public interface UserRegistrationService {

    void registerIfNew(long chatId, String username, String firstName);

    UserEntity requireUser(long chatId);

    java.util.Optional<UserEntity> findByChatId(long chatId);

    java.util.List<UserEntity> findAllActive();

    void setActive(long chatId, boolean active);

    void setLanguage(long chatId, String language);

    void setTimezone(long chatId, String timezone);

    void setNotifyRace(long chatId, boolean enabled);

    void setNotifyQuali(long chatId, boolean enabled);

    void setNotifySprint(long chatId, boolean enabled);

    void setFavoriteDriver(long chatId, Integer driverNumber);

    void setFavoriteTeam(long chatId, String teamName);

    void clearFavorites(long chatId);

    void setReminderMinutesBefore(long chatId, int minutes);

    DisplayOptions displayOptions(long chatId);
}
