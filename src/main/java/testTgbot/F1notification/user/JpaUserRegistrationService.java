package testTgbot.F1notification.user;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import testTgbot.F1notification.config.BotProperties;

import java.util.List;
import java.util.Optional;

@Slf4j
@Service
public class JpaUserRegistrationService implements UserRegistrationService {

    private final UserRepository userRepository;
    private final BotProperties botProperties;

    public JpaUserRegistrationService(UserRepository userRepository, BotProperties botProperties) {
        this.userRepository = userRepository;
        this.botProperties = botProperties;
    }

    @Override
    @Transactional
    public void registerIfNew(long chatId, String username, String firstName) {
        Optional<UserEntity> existing = userRepository.findByChatId(chatId);
        if (existing.isPresent()) {
            UserEntity user = existing.get();
            if (!user.isActive()) {
                user.setActive(true);
            }
            if (username != null) {
                user.setUsername(username);
            }
            if (firstName != null) {
                user.setFirstName(firstName);
            }
            return;
        }

        UserEntity entity = new UserEntity();
        entity.setChatId(chatId);
        entity.setUsername(username);
        entity.setFirstName(firstName);
        entity.setActive(true);
        entity.setTimezone("UTC");
        entity.setNotifyRace(true);
        entity.setNotifyQuali(true);
        entity.setNotifySprint(true);
        entity.setReminderMinutesBefore(Math.max(1, botProperties.reminderMinutesBefore()));
        userRepository.save(entity);
        log.info("New user saved: chatId={}, username={}", chatId, username);
    }

    @Override
    @Transactional(readOnly = true)
    public UserEntity requireUser(long chatId) {
        return userRepository.findByChatId(chatId)
                .orElseThrow(() -> new IllegalStateException("User not registered: " + chatId));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UserEntity> findByChatId(long chatId) {
        return userRepository.findByChatId(chatId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserEntity> findAllActive() {
        return userRepository.findAllByActiveTrue();
    }

    @Override
    @Transactional
    public void setActive(long chatId, boolean active) {
        userRepository.findByChatId(chatId).ifPresent(u -> u.setActive(active));
    }

    @Override
    @Transactional
    public void setLanguage(long chatId, String language) {
        requireUser(chatId).setLanguage(language);
    }

    @Override
    @Transactional
    public void setTimezone(long chatId, String timezone) {
        requireUser(chatId).setTimezone(timezone);
    }

    @Override
    @Transactional
    public void setNotifyRace(long chatId, boolean enabled) {
        requireUser(chatId).setNotifyRace(enabled);
    }

    @Override
    @Transactional
    public void setNotifyQuali(long chatId, boolean enabled) {
        requireUser(chatId).setNotifyQuali(enabled);
    }

    @Override
    @Transactional
    public void setNotifySprint(long chatId, boolean enabled) {
        requireUser(chatId).setNotifySprint(enabled);
    }

    @Override
    @Transactional
    public void setFavoriteDriver(long chatId, Integer driverNumber) {
        requireUser(chatId).setFavoriteDriverNumber(driverNumber);
    }

    @Override
    @Transactional
    public void setFavoriteTeam(long chatId, String teamName) {
        requireUser(chatId).setFavoriteTeam(teamName);
    }

    @Override
    @Transactional
    public void clearFavorites(long chatId) {
        UserEntity user = requireUser(chatId);
        user.setFavoriteDriverNumber(null);
        user.setFavoriteTeam(null);
    }

    @Override
    @Transactional
    public void setReminderMinutesBefore(long chatId, int minutes) {
        requireUser(chatId).setReminderMinutesBefore(Math.max(1, minutes));
    }

    @Override
    @Transactional(readOnly = true)
    public DisplayOptions displayOptions(long chatId) {
        return userRepository.findByChatId(chatId)
                .map(DisplayOptions::from)
                .orElseGet(DisplayOptions::defaults);
    }
}
