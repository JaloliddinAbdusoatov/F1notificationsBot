package testTgbot.F1notification.notify;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.telegram.telegrambots.client.okhttp.OkHttpTelegramClient;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.ReplyKeyboard;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.exceptions.TelegramApiRequestException;
import org.telegram.telegrambots.meta.generics.TelegramClient;

import testTgbot.F1notification.config.BotProperties;
import testTgbot.F1notification.user.UserRegistrationService;

@Slf4j
@Component
public class TelegramNotifier {

    private static final int TELEGRAM_MAX_MESSAGE_LENGTH = 4000;

    private final TelegramClient telegramClient;
    private final UserRegistrationService userRegistrationService;

    public TelegramNotifier(BotProperties botProperties, UserRegistrationService userRegistrationService) {
        this.telegramClient = new OkHttpTelegramClient(botProperties.token());
        this.userRegistrationService = userRegistrationService;
    }

    public TelegramClient client() {
        return telegramClient;
    }

    public void send(long chatId, String text) {
        send(chatId, text, null);
    }

    public void send(long chatId, String text, ReplyKeyboard keyboard) {
        try {
            SendMessage.SendMessageBuilder builder = SendMessage.builder()
                    .chatId(chatId)
                    .text(truncate(text));
            if (keyboard != null) {
                builder.replyMarkup(keyboard);
            }
            telegramClient.execute(builder.build());
        } catch (TelegramApiException e) {
            handleSendFailure(chatId, e);
        }
    }

    private void handleSendFailure(long chatId, TelegramApiException e) {
        if (e instanceof TelegramApiRequestException requestException) {
            Integer code = requestException.getErrorCode();
            if (code != null && (code == 403 || code == 400)) {
                log.info("Deactivating user chatId={} after Telegram error {}", chatId, code);
                userRegistrationService.setActive(chatId, false);
                return;
            }
        }
        log.warn("Failed to send message to chatId={}: {}", chatId, e.getMessage());
    }

    private String truncate(String text) {
        if (text == null) {
            return "";
        }
        if (text.length() <= TELEGRAM_MAX_MESSAGE_LENGTH) {
            return text;
        }
        return text.substring(0, TELEGRAM_MAX_MESSAGE_LENGTH - 1) + "…";
    }
}
