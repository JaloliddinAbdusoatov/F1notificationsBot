package testTgbot.F1notification.notify;

import org.junit.jupiter.api.Test;
import testTgbot.F1notification.notify.NotificationLogEntity.Kind;
import testTgbot.F1notification.notify.TelegramNotifier.DeliveryResult;
import testTgbot.F1notification.openf1.OpenF1Client;
import testTgbot.F1notification.bot.NotificationScreens;
import testTgbot.F1notification.bot.BotScreens.Screen;
import testTgbot.F1notification.openf1.dto.SessionDto;
import testTgbot.F1notification.openf1.dto.SessionResultDto;
import testTgbot.F1notification.user.UserEntity;
import testTgbot.F1notification.user.UserRegistrationService;

import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ResultsBroadcastSchedulerTests {

    private static final long SESSION_KEY = 84L;
    private static final Duration LOOKBACK = Duration.ofHours(6);

    private final OpenF1Client openF1 = mock(OpenF1Client.class);
    private final NotificationScreens messages = mock(NotificationScreens.class);
    private final UserRegistrationService users = mock(UserRegistrationService.class);
    private final TelegramNotifier notifier = mock(TelegramNotifier.class);
    private final NotificationLogRepository logs = mock(NotificationLogRepository.class);

    @Test
    void reloadsUnpublishedResultsAndSkipsAlreadyDeliveredChatsAfterRestart() {
        var session = mock(SessionDto.class);
        var result = mock(SessionResultDto.class);
        when(session.sessionKey()).thenReturn(SESSION_KEY);
        when(openF1.getRecentlyFinishedResultSessions(any(), eq(LOOKBACK))).thenReturn(List.of(session));
        when(openF1.getSessionResults(SESSION_KEY)).thenReturn(List.of(), List.of(result));
        when(openF1.getDrivers(SESSION_KEY)).thenReturn(List.of());
        when(users.findAllActive()).thenReturn(List.of(user(11L), user(12L)));
        when(messages.results(eq(session), isNull(), any(), eq(List.of(result)), eq(List.of())))
                .thenReturn(new Screen("Result", null));
        when(notifier.sendHtml(anyLong(), eq("Result"), isNull(), eq(true))).thenReturn(DeliveryResult.SENT);

        Set<Long> claimedChats = new HashSet<>();
        when(logs.existsBySessionKeyAndKindAndChatId(eq(SESSION_KEY), eq(Kind.RESULTS), anyLong()))
                .thenAnswer(call -> claimedChats.contains(call.<Long>getArgument(2)));
        when(logs.saveAndFlush(any(NotificationLogEntity.class))).thenAnswer(call -> {
            NotificationLogEntity recorded = call.getArgument(0);
            claimedChats.add(recorded.getChatId());
            return recorded;
        });

        scheduler().broadcastNewResults();
        verifyNoInteractions(notifier);
        scheduler().broadcastNewResults();
        scheduler().broadcastNewResults();

        verify(openF1, times(2)).getSessionResults(SESSION_KEY);
        verify(openF1).getDrivers(SESSION_KEY);
        verify(notifier).sendHtml(11L, "Result", null, true);
        verify(notifier).sendHtml(12L, "Result", null, true);
    }

    @Test
    void honorsHistoricalGlobalBroadcastRecords() {
        var session = mock(SessionDto.class);
        when(session.sessionKey()).thenReturn(SESSION_KEY);
        when(openF1.getRecentlyFinishedResultSessions(any(), eq(LOOKBACK))).thenReturn(List.of(session));
        when(logs.existsBySessionKeyAndKindAndChatId(SESSION_KEY, Kind.RESULTS, 0L)).thenReturn(true);

        scheduler().broadcastNewResults();

        verifyNoInteractions(users, notifier);
    }

    private ResultsBroadcastScheduler scheduler() {
        return new ResultsBroadcastScheduler(openF1, messages, users, new NotificationDelivery(logs, notifier),
                logs, LOOKBACK);
    }

    private static UserEntity user(long chatId) {
        UserEntity user = new UserEntity();
        user.setChatId(chatId);
        return user;
    }
}
