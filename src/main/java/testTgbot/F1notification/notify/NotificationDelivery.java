package testTgbot.F1notification.notify;

import lombok.extern.slf4j.Slf4j;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import testTgbot.F1notification.notify.NotificationLogEntity.Kind;
import testTgbot.F1notification.notify.TelegramNotifier.DeliveryResult;

@Slf4j
@Service
public class NotificationDelivery {

    private final NotificationLogRepository logs;
    private final TelegramNotifier notifier;

    public NotificationDelivery(NotificationLogRepository logs, TelegramNotifier notifier) {
        this.logs = logs;
        this.notifier = notifier;
    }

    public boolean send(long sessionKey, Kind kind, long chatId, String text) {
        NotificationLogEntity claim = new NotificationLogEntity(sessionKey, kind, chatId);
        if (logs.existsBySessionKeyAndKindAndChatId(sessionKey, kind, chatId)) {
            return false;
        }

        try {
            // The repository commits this short transaction before any network call.
            logs.saveAndFlush(claim);
        } catch (DataIntegrityViolationException e) {
            if (e.getCause() instanceof ConstraintViolationException constraint
                    && "uk_notification_session_kind_chat".equals(constraint.getConstraintName())) {
                return false;
            }
            throw e;
        }

        DeliveryResult result = notifier.sendBulk(chatId, text);
        if (result == DeliveryResult.REJECTED) {
            logs.delete(claim);
        } else if (result == DeliveryResult.UNKNOWN) {
            // Telegram has no idempotency key. Retain the claim if the request might have reached it.
            log.warn("Retained delivery claim after unknown Telegram outcome: sessionKey={}, kind={}, chatId={}",
                    sessionKey, kind, chatId);
        }
        return result == DeliveryResult.SENT;
    }
}
