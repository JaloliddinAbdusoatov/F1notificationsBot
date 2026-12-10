package testTgbot.F1notification.notify;

import org.junit.jupiter.api.Test;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.ResponseParameters;
import org.telegram.telegrambots.meta.api.objects.message.Message;
import org.telegram.telegrambots.meta.exceptions.TelegramApiRequestException;
import org.telegram.telegrambots.meta.generics.TelegramClient;
import testTgbot.F1notification.notify.TelegramNotifier.DeliveryResult;
import testTgbot.F1notification.user.UserRegistrationService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class TelegramNotifierTests {

    private final TelegramClient client = mock(TelegramClient.class);
    private final UserRegistrationService users = mock(UserRegistrationService.class);
    private final TelegramNotifier.Sleeper sleeper = mock(TelegramNotifier.Sleeper.class);
    private final TelegramNotifier notifier = new TelegramNotifier(client, users, sleeper);

    @Test
    void unrelatedBadRequestDoesNotDeactivateChat() throws Exception {
        var badRequest = error(400, "Bad Request: message is too long");
        when(client.execute(any(SendMessage.class))).thenThrow(badRequest);
        assertThat(notifier.sendBulk(11L, "Hello")).isEqualTo(DeliveryResult.REJECTED);
        verifyNoInteractions(users, sleeper);
    }

    @Test
    void deactivatesBlockedAndMissingChats() throws Exception {
        var blocked = error(403, "Forbidden: bot was blocked");
        var missing = error(400, "Bad Request: chat not found");
        when(client.execute(any(SendMessage.class))).thenThrow(blocked, missing);
        assertThat(notifier.sendBulk(11L, "Hello")).isEqualTo(DeliveryResult.REJECTED);
        assertThat(notifier.sendBulk(12L, "Hello")).isEqualTo(DeliveryResult.REJECTED);
        verify(users).setActive(11L, false);
        verify(users).setActive(12L, false);
    }

    @Test
    void waitsForRetryAfterAndRetriesOnlyOnce() throws Exception {
        var tooManyRequests = error(429, "Too Many Requests");
        when(tooManyRequests.getParameters()).thenReturn(new ResponseParameters(null, 3));
        when(client.execute(any(SendMessage.class))).thenThrow(tooManyRequests).thenReturn(new Message());

        assertThat(notifier.sendBulk(11L, "Hello")).isEqualTo(DeliveryResult.SENT);
        var calls = inOrder(client, sleeper);
        calls.verify(client).execute(any(SendMessage.class));
        calls.verify(sleeper).sleep(3_000);
        calls.verify(client).execute(any(SendMessage.class));
        verify(client, times(2)).execute(any(SendMessage.class));
        verifyNoInteractions(users);
    }

    @Test
    void exhaustedRateLimitRemainsRetryableOnALaterRun() throws Exception {
        var tooManyRequests = error(429, "Too Many Requests");
        when(client.execute(any(SendMessage.class))).thenThrow(tooManyRequests);

        assertThat(notifier.sendBulk(11L, "Hello")).isEqualTo(DeliveryResult.REJECTED);
        verify(sleeper).sleep(1_000);
        verify(client, times(2)).execute(any(SendMessage.class));
        verifyNoInteractions(users);
    }

    private static TelegramApiRequestException error(int code, String description) {
        var exception = mock(TelegramApiRequestException.class);
        when(exception.getErrorCode()).thenReturn(code);
        when(exception.getApiResponse()).thenReturn(description);
        return exception;
    }
}
