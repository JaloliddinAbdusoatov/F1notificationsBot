package testTgbot.F1notification.bot;

import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.telegram.telegrambots.longpolling.interfaces.LongPollingUpdateConsumer;
import org.telegram.telegrambots.longpolling.starter.SpringLongPollingBot;
import org.telegram.telegrambots.meta.api.methods.AnswerCallbackQuery;
import org.telegram.telegrambots.meta.api.methods.send.SendChatAction;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.methods.updatingmessages.EditMessageText;
import org.telegram.telegrambots.meta.api.objects.CallbackQuery;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.User;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.ReplyKeyboard;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.exceptions.TelegramApiRequestException;
import org.telegram.telegrambots.meta.generics.TelegramClient;
import testTgbot.F1notification.bot.BotScreens.Screen;
import testTgbot.F1notification.config.BotProperties;
import testTgbot.F1notification.notify.TelegramNotifier;
import testTgbot.F1notification.user.UserEntity;
import testTgbot.F1notification.user.UserRegistrationService;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static testTgbot.F1notification.bot.CallbackData.Action.*;

@Slf4j
@Component
public class F1TelegramBot implements SpringLongPollingBot, LongPollingUpdateConsumer {

    private static final Map<String, CallbackData> COMMANDS = Map.ofEntries(
            Map.entry("start", CallbackData.of(LANGUAGES, "o")), Map.entry("next", CallbackData.of(NEXT)),
            Map.entry("live", CallbackData.of(LIVE)), Map.entry("schedule", CallbackData.of(LIST, "s", 0)),
            Map.entry("results", CallbackData.of(LIST, "r", 0)), Map.entry("standings", CallbackData.of(STANDINGS, "d", 0)),
            Map.entry("circuits", CallbackData.of(CIRCUITS, 0)), Map.entry("settings", CallbackData.of(PREFS)),
            Map.entry("help", CallbackData.of(HELP))
    );
    private static final Set<CallbackData.Action> SLOW = Set.of(NEXT, LIVE, LIST, MEETING, CLASSIFY,
            STANDINGS, CIRCUITS, CIRCUIT, FAVORITES, SAVE_TEAM, SAVE_DRIVER);

    private final ChatUpdateExecutor executor = new ChatUpdateExecutor();
    private final BotProperties bot;
    private final UserRegistrationService users;
    private final BotScreens screens;
    private final PreferenceScreens preferences;
    private final UiText text;
    private final TelegramClient client;

    public F1TelegramBot(BotProperties bot, UserRegistrationService users, BotScreens screens, PreferenceScreens preferences,
                        UiText text, TelegramNotifier notifier) {
        this.bot = bot;
        this.users = users;
        this.screens = screens;
        this.preferences = preferences;
        this.text = text;
        this.client = notifier.client();
    }

    @Override
    public String getBotToken() { return bot.token(); }

    @Override
    public LongPollingUpdateConsumer getUpdatesConsumer() { return this; }

    @Override
    public void consume(List<Update> updates) {
        for (var update : updates) {
            if (update.hasCallbackQuery() && update.getCallbackQuery().getFrom() != null) {
                var query = update.getCallbackQuery();
                executor.submit(query.getFrom().getId(), () -> callback(query));
            } else if (update.hasMessage() && update.getMessage().hasText()) {
                var message = update.getMessage();
                executor.submit(message.getChatId(), () -> command(message.getChatId(), message.getText(), message.getFrom()));
            }
        }
    }

    @PreDestroy
    void stopUpdates() { executor.close(); }

    private void callback(CallbackQuery query) {
        long chatId = query.getFrom().getId();
        Integer messageId = query.getMessage() != null && query.getMessage().getChatId() == chatId
                ? query.getMessage().getMessageId() : null;
        acknowledge(query.getId());
        var route = CallbackData.parse(query.getData()).orElse(null);
        if (route != null && route.action() == NOOP) {
            return;
        }
        Language language = Language.EN;
        try {
            var user = user(chatId, query.getFrom());
            language = language(user);
            if (route != null && SLOW.contains(route.action())) {
                typing(chatId);
            }
            publish(chatId, messageId, route == null ? screens.error(language, "error.action") : route(route, user, language));
        } catch (RuntimeException | TelegramApiException e) {
            report(chatId, messageId, language, e);
        }
    }

    private void command(long chatId, String payload, User from) {
        String command = commandName(payload);
        var route = COMMANDS.get(command);
        Language language = Language.EN;
        Integer loading = null;
        try {
            var user = user(chatId, from);
            language = language(user);
            if ("start".equals(command)) {
                send(chatId, MessageTemplates.card(text.get(language, "menu"),
                        text.get(language, "welcome.hello"), ""), KeyboardFactory.mainMenu());
            }
            if (route != null && SLOW.contains(route.action())) {
                typing(chatId);
                var message = send(chatId, MessageTemplates.card(MessageTemplates.LOADING + " "
                        + text.get(language, "loading"), "", ""), null);
                loading = message.getMessageId();
            }
            publish(chatId, loading, route == null ? screens.home(language) : route(route, user, language));
        } catch (RuntimeException | TelegramApiException e) {
            report(chatId, loading, language, e);
        }
    }

    private String commandName(String payload) {
        String word = payload.strip().split("\\s+", 2)[0];
        if (!word.startsWith("/")) { return ""; }
        String address = word.substring(1);
        int mention = address.indexOf('@');
        if (mention >= 0) {
            if (!address.substring(mention + 1).equalsIgnoreCase(bot.username().replaceFirst("^@", ""))) { return ""; }
            address = address.substring(0, mention);
        }
        return address.toLowerCase(Locale.ROOT);
    }

    private Screen route(CallbackData route, UserEntity user, Language language) {
        return switch (route.action()) {
            case SAVE_ZONE -> {
                var updated = preferences.render(route, user, language);
                yield route.is(1, "o") ? screens.home(language) : updated;
            }
            case PREFS, TOGGLE, MUTE, REGION, ZONE, REMINDER_TIME, SAVE_TIME,
                    FAVORITES, SAVE_DRIVER, SAVE_TEAM, CLEAR, LANGUAGES, SAVE_LANGUAGE ->
                    preferences.render(route, user, language);
            default -> screens.render(route, user, language);
        };
    }

    private UserEntity user(long chatId, User from) {
        users.registerIfNew(chatId, from == null ? null : from.getUserName(), from == null ? null : from.getFirstName());
        return users.requireUser(chatId);
    }

    private Language language(UserEntity user) {
        return Language.from(user.getLanguage());
    }

    private void acknowledge(String id) {
        try {
            client.execute(AnswerCallbackQuery.builder().callbackQueryId(id).build());
        } catch (TelegramApiException e) {
            log.debug("Could not acknowledge callback", e);
        }
    }

    private void typing(long chatId) {
        try {
            client.execute(SendChatAction.builder().chatId(chatId).action("typing").build());
        } catch (TelegramApiException e) {
            log.debug("Could not send typing action", e);
        }
    }

    private void publish(long chatId, Integer messageId, Screen screen) throws TelegramApiException {
        var chunks = Html.split(screen.html());
        if (messageId == null) {
            send(chatId, chunks.get(0), screen.keyboard());
        } else {
            try {
                client.execute(EditMessageText.builder().chatId(chatId).messageId(messageId)
                        .text(chunks.get(0)).parseMode("HTML").replyMarkup(screen.keyboard()).build());
            } catch (TelegramApiRequestException e) {
                String detail = String.valueOf(e.getApiResponse()).toLowerCase(Locale.ROOT);
                if (detail.contains("message is not modified")) {
                    return;
                }
                if (!detail.contains("message to edit not found") && !detail.contains("message can't be edited")) {
                    throw e;
                }
                send(chatId, chunks.get(0), screen.keyboard());
            }
        }
        for (int index = 1; index < chunks.size(); index++) {
            send(chatId, chunks.get(index), null);
        }
    }

    private org.telegram.telegrambots.meta.api.objects.message.Message send(long chatId, String html, ReplyKeyboard keyboard)
            throws TelegramApiException {
        var message = SendMessage.builder().chatId(chatId).text(html).parseMode("HTML");
        if (keyboard != null) {
            message.replyMarkup(keyboard);
        }
        return client.execute(message.build());
    }

    private void report(long chatId, Integer messageId, Language language, Exception cause) {
        log.warn("Bot screen failed for chatId={}", chatId, cause);
        try {
            publish(chatId, messageId, screens.error(language, "error"));
        } catch (TelegramApiException e) {
            log.debug("Could not deliver error screen", e);
        }
    }
}
