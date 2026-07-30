package testTgbot.F1notification.notify;

import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationLogRepository extends JpaRepository<NotificationLogEntity, Long> {

    boolean existsBySessionKeyAndKindAndChatId(Long sessionKey, NotificationLogEntity.Kind kind, Long chatId);
}
