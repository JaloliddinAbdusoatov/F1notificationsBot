package testTgbot.F1notification.user;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * PostgreSQL (Spring Data JPA) implementation of {@link UserRegistrationService}.
 * Replaces the temporary InMemoryUserRegistrationService; bot code stays unchanged
 * because it depends only on the interface.
 */
@Slf4j
@Service
public class JpaUserRegistrationService implements UserRegistrationService {

    private final UserRepository userRepository;

    public JpaUserRegistrationService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    @Transactional
    public void registerIfNew(long chatId, String username, String firstName) {
        if (userRepository.existsByChatId(chatId)) {
            return;
        }

        UserEntity entity = new UserEntity();
        entity.setChatId(chatId);
        entity.setUsername(username);
        entity.setFirstName(firstName);
        entity.setActive(true);

        userRepository.save(entity);
        log.info("New user saved to database: chatId={}, username={}, firstName={}",
                chatId, username, firstName);
    }
}
