package testTgbot.F1notification.notify;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.telegram.telegrambots.client.okhttp.OkHttpTelegramClient;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.ReplyKeyboard;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.exceptions.TelegramApiRequestException;
import org.telegram.telegrambots.meta.generics.TelegramClient;

import testTgbot.F1notification.bot.Html;
import testTgbot.F1notification.bot.MessageTemplates;
import testTgbot.F1notification.config.BotProperties;
import testTgbot.F1notification.user.UserRegistrationService;

import java.util.Locale;
import java.util.concurrent.TimeUnit;

@Slf4j
@Component
public class TelegramNotifier {

    private static final long BULK_INTERVAL_NANOS = TimeUnit.SECONDS.toNanos(1) / 25;

    public enum DeliveryResult {
        SENT, REJECTED, UNKNOWN
    }

    @FunctionalInterface
    interface Sleeper {
        void sleep(long milliseconds) throws InterruptedException;
    }

    private final TelegramClient telegramClient;
    private final UserRegistrationService userRegistrationService;
    private final Sleeper sleeper;
    private long lastBulkSend = System.nanoTime() - BULK_INTERVAL_NANOS;

    @Autowired
    public TelegramNotifier(BotProperties botProperties, UserRegistrationService userRegistrationService) {
        this(new OkHttpTelegramClient(botProperties.token()), userRegistrationService, Thread::sleep);
    }

    TelegramNotifier(TelegramClient telegramClient, UserRegistrationService userRegistrationService, Sleeper sleeper) {
        this.telegramClient = telegramClient;
        this.userRegistrationService = userRegistrationService;
        this.sleeper = sleeper;
    }

    public TelegramClient client() {
        return telegramClient;
    }

    public void send(long chatId, String text) {
        send(chatId, text, null);
    }

    public void send(long chatId, String text, ReplyKeyboard keyboard) {
        sendHtml(chatId, MessageTemplates.plain(text), keyboard, false);
    }

    public DeliveryResult sendBulk(long chatId, String text) {
        return sendHtml(chatId, MessageTemplates.plain(text), null, true);
    }

    public DeliveryResult sendHtml(long chatId, String html, ReplyKeyboard keyboard, boolean bulk) {
        var chunks = Html.split(html);
        for (int index = 0; index < chunks.size(); index++) {
            var builder = SendMessage.builder().chatId(chatId).text(chunks.get(index)).parseMode("HTML");
            if (keyboard != null && index == chunks.size() - 1) {
                builder.replyMarkup(keyboard);
            }
            DeliveryResult result = send(chatId, builder.build(), bulk);
            if (result != DeliveryResult.SENT) {
                // A partial message must not be resent as a whole.
                return index == 0 ? result : DeliveryResult.UNKNOWN;
            }
        }
        return DeliveryResult.SENT;
    }

    private DeliveryResult send(long chatId, SendMessage message, boolean bulk) {
        try {
            for (int attempt = 0; ; attempt++) {
                if (bulk) {
                    waitForBulkSlot();
                }
                try {
                    telegramClient.execute(message);
                    return DeliveryResult.SENT;
                } catch (TelegramApiRequestException e) {
                    Integer code = e.getErrorCode();
                    if (Integer.valueOf(429).equals(code) && attempt == 0) {
                        Integer retryAfter = e.getParameters() == null ? null : e.getParameters().getRetryAfter();
                        sleeper.sleep(TimeUnit.SECONDS.toMillis(retryAfter == null ? 1 : Math.max(0, retryAfter)));
                        continue;
                    }

                    if (Integer.valueOf(403).equals(code) || isChatNotFound(code, e.getApiResponse())) {
                        log.info("Deactivating user chatId={} after Telegram error {}", chatId, code);
                        userRegistrationService.setActive(chatId, false);
                    } else {
                        log.warn("Failed to send message to chatId={}: {}", chatId, e.getMessage());
                    }
                    // Only an explicit client error proves that Telegram refused the send.
                    return code != null && code >= 400 && code < 500
                            ? DeliveryResult.REJECTED : DeliveryResult.UNKNOWN;
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return DeliveryResult.REJECTED;
        } catch (TelegramApiException e) {
            log.warn("Delivery outcome unknown for chatId={}: {}", chatId, e.getMessage());
            return DeliveryResult.UNKNOWN;
        }
    }

    private static boolean isChatNotFound(Integer code, String detail) {
        return Integer.valueOf(400).equals(code) && detail != null
                && detail.toLowerCase(Locale.ROOT).contains("chat not found");
    }

    private synchronized void waitForBulkSlot() throws InterruptedException {
        long remaining = BULK_INTERVAL_NANOS - (System.nanoTime() - lastBulkSend);
        if (remaining > 0) {
            TimeUnit.NANOSECONDS.sleep(remaining);
        }
        lastBulkSend = System.nanoTime();
    }
}
