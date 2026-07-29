package testTgbot.F1notification.user;

import lombok.extern.slf4j.Slf4j;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Temporary Sprint 2 implementation: stores users in memory (RAM) instead of PostgreSQL
 * for testing bot flow (/start, buttons).
 *
 * Sprint 3 replaced this with {@code JpaUserRegistrationService}.
 * {@code @Service} was removed so it is not registered as a Spring bean
 * (two UserRegistrationService beans would break startup).
 */
@Slf4j
public class InMemoryUserRegistrationService implements UserRegistrationService {

    private final Set<Long> knownChatIds = ConcurrentHashMap.newKeySet();

    @Override
    public void registerIfNew(long chatId, String username, String firstName) {
        if (knownChatIds.add(chatId)) {
            log.info("New user (stored temporarily in memory): chatId={}, username={}, firstName={}",
                    chatId, username, firstName);
        }
    }
}
