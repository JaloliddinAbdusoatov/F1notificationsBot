package testTgbot.F1notification.user;

/**
 * Stores first-time visitor data (TZ 3.1).
 *
 * Sprint 2 used a temporary in-memory implementation
 * ({@link InMemoryUserRegistrationService}). Sprint 3 replaced it with
 * PostgreSQL + Spring Data JPA without changing bot code.
 */
public interface UserRegistrationService {

    /**
     * Saves the user if they do not already exist by chatId; otherwise does nothing.
     *
     * @param chatId    Telegram chat ID (unique)
     * @param username  Telegram username (without @), may be null
     * @param firstName User's first name
     */
    void registerIfNew(long chatId, String username, String firstName);
}
