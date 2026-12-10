package testTgbot.F1notification;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import testTgbot.F1notification.notify.NotificationDelivery;
import testTgbot.F1notification.notify.NotificationLogEntity.Kind;
import testTgbot.F1notification.notify.TelegramNotifier;
import testTgbot.F1notification.notify.TelegramNotifier.DeliveryResult;
import testTgbot.F1notification.openf1.OpenF1Client;
import testTgbot.F1notification.user.UserRegistrationService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringBootTest
@ActiveProfiles("test")
@Testcontainers
class F1notificationApplicationTests {

    @Container
    static final PostgreSQLContainer<?> DATABASE = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", DATABASE::getJdbcUrl);
        registry.add("spring.datasource.username", DATABASE::getUsername);
        registry.add("spring.datasource.password", DATABASE::getPassword);
    }

    @MockBean
    private OpenF1Client openF1;

    @MockBean
    private TelegramNotifier notifier;

    @Autowired
    private NotificationDelivery delivery;

    @Autowired
    private UserRegistrationService users;

    @Test
    void storesLanguageIndependentlyFromTimezone() {
        long chatId = 314159L;
        users.registerIfNew(chatId, null, null);
        assertThat(users.requireUser(chatId).getLanguage()).isEqualTo("en");

        users.setLanguage(chatId, "uz");
        users.setTimezone(chatId, "Asia/Tashkent");
        users.setLanguage(chatId, "ru");

        assertThat(users.requireUser(chatId).getLanguage()).isEqualTo("ru");
        assertThat(users.requireUser(chatId).getTimezone()).isEqualTo("Asia/Tashkent");
    }

    @Test
    void contextLoads() {
    }

    @Test
    void postgresRemembersSentResultsPerChatAndKeepsUnknownRemindersClaimed() {
        when(notifier.sendBulk(11L, "Results")).thenReturn(DeliveryResult.SENT);
        when(notifier.sendBulk(12L, "Results")).thenReturn(DeliveryResult.SENT);
        when(notifier.sendBulk(11L, "Reminder")).thenReturn(DeliveryResult.UNKNOWN);

        assertThat(delivery.send(201L, Kind.RESULTS, 11L, "Results")).isTrue();
        assertThat(delivery.send(201L, Kind.RESULTS, 11L, "Results")).isFalse();
        assertThat(delivery.send(201L, Kind.RESULTS, 12L, "Results")).isTrue();
        assertThat(delivery.send(201L, Kind.REMINDER, 11L, "Reminder")).isFalse();
        assertThat(delivery.send(201L, Kind.REMINDER, 11L, "Reminder")).isFalse();

        verify(notifier, times(1)).sendBulk(11L, "Results");
        verify(notifier, times(1)).sendBulk(11L, "Reminder");
    }

    @Test
    void explicitlyRejectedMessageCanBeRetried() {
        when(notifier.sendBulk(13L, "Reminder")).thenReturn(DeliveryResult.REJECTED, DeliveryResult.SENT);

        assertThat(delivery.send(202L, Kind.REMINDER, 13L, "Reminder")).isFalse();
        assertThat(delivery.send(202L, Kind.REMINDER, 13L, "Reminder")).isTrue();
        assertThat(delivery.send(202L, Kind.REMINDER, 13L, "Reminder")).isFalse();
        verify(notifier, times(2)).sendBulk(13L, "Reminder");
    }
}
