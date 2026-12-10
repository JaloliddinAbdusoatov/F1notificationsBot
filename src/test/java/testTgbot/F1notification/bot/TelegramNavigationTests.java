package testTgbot.F1notification.bot;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.telegram.telegrambots.meta.api.methods.AnswerCallbackQuery;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.methods.updatingmessages.EditMessageText;
import org.telegram.telegrambots.meta.api.objects.CallbackQuery;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.User;
import org.telegram.telegrambots.meta.api.objects.message.Message;
import org.telegram.telegrambots.meta.generics.TelegramClient;
import testTgbot.F1notification.circuit.CircuitService;
import testTgbot.F1notification.config.BotProperties;
import testTgbot.F1notification.notify.TelegramNotifier;
import testTgbot.F1notification.openf1.OpenF1Client;
import testTgbot.F1notification.openf1.RaceInfoService;
import testTgbot.F1notification.user.UserEntity;
import testTgbot.F1notification.user.UserRegistrationService;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;
import static testTgbot.F1notification.bot.CallbackData.Action.*;

class TelegramNavigationTests {

    @Test
    void aLanguageCallbackEditsTheOriginalMessageAndLeadsToTheTimezonePicker() throws Exception {
        var client = mock(TelegramClient.class);
        var notifier = mock(TelegramNotifier.class);
        when(notifier.client()).thenReturn(client);
        var messages = RaceTablesTests.texts();
        var openF1 = mock(OpenF1Client.class);
        var users = mock(UserRegistrationService.class);
        var user = new UserEntity();
        user.setChatId(44L);
        when(users.requireUser(44L)).thenReturn(user);
        var cards = new RaceCards(messages);
        var screens = new BotScreens(messages, openF1, new RaceTables(openF1, messages), cards, mock(CircuitService.class));
        var preferences = new PreferenceScreens(messages, users, new RaceInfoService(openF1));
        var bot = new F1TelegramBot(new BotProperties("123:fake", "f1_bot", 15), users, screens, preferences, messages, notifier);

        try {
            bot.consume(List.of(update(CallbackData.of(SAVE_LANGUAGE, "uz", "o"))));
            verify(users, timeout(1500)).setLanguage(44L, "uz");
            var edit = ArgumentCaptor.forClass(EditMessageText.class);
            verify(client, timeout(1500)).execute(edit.capture());
            EditMessageText message = edit.getValue();
            assertThat(message.getMessageId()).isEqualTo(125);
            assertThat(message.getParseMode()).isEqualTo("HTML");
            assertThat(message.getText()).contains("Vaqt zonasi");
            var firstButton = message.getReplyMarkup().getKeyboard().get(0).get(0);
            assertThat(firstButton.getText()).contains("Asia/Tashkent");
            assertThat(CallbackData.parse(firstButton.getCallbackData()))
                    .contains(CallbackData.of(SAVE_ZONE, "suggested", "o"));
            verify(client).execute(any(AnswerCallbackQuery.class));
            verify(client, never()).execute(any(SendMessage.class));
        } finally {
            bot.stopUpdates();
        }
    }

    private static Update update(CallbackData route) {
        var update = mock(Update.class);
        var query = mock(CallbackQuery.class);
        var sender = mock(User.class);
        var message = mock(Message.class);
        when(sender.getId()).thenReturn(44L);
        when(message.getChatId()).thenReturn(44L);
        when(message.getMessageId()).thenReturn(125);
        when(query.getId()).thenReturn("test-callback");
        when(query.getFrom()).thenReturn(sender);
        when(query.getMessage()).thenReturn(message);
        when(query.getData()).thenReturn(route.encode());
        when(update.hasCallbackQuery()).thenReturn(true);
        when(update.getCallbackQuery()).thenReturn(query);
        return update;
    }
}
