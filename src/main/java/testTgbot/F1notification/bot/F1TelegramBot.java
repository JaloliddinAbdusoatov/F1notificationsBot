package testTgbot.F1notification.bot;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.telegram.telegrambots.longpolling.interfaces.LongPollingUpdateConsumer;
import org.telegram.telegrambots.longpolling.starter.SpringLongPollingBot;
import org.telegram.telegrambots.meta.api.methods.AnswerCallbackQuery;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.CallbackQuery;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.User;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.ReplyKeyboard;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.generics.TelegramClient;

import testTgbot.F1notification.circuit.CircuitService;
import testTgbot.F1notification.circuit.CircuitService.CircuitSummary;
import testTgbot.F1notification.config.BotProperties;
import testTgbot.F1notification.notify.TelegramNotifier;
import testTgbot.F1notification.openf1.dto.DriverDto;
import testTgbot.F1notification.openf1.dto.MeetingDto;
import testTgbot.F1notification.openf1.RaceInfoService;
import testTgbot.F1notification.user.DisplayOptions;
import testTgbot.F1notification.user.TimezoneCatalog;
import testTgbot.F1notification.user.UserEntity;
import testTgbot.F1notification.user.UserRegistrationService;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Slf4j
@Component
public class F1TelegramBot implements SpringLongPollingBot, LongPollingUpdateConsumer {

    private static final String CMD_START = "/start";
    private static final int TELEGRAM_MAX_MESSAGE_LENGTH = 4000;

    private final ChatUpdateExecutor updateExecutor = new ChatUpdateExecutor();
    private final BotProperties botProperties;
    private final UserRegistrationService users;
    private final RaceInfoService raceInfoService;
    private final CircuitService circuitService;
    private final TelegramNotifier notifier;
    private final TelegramClient telegramClient;

    private final Cache<Long, List<String>> chatTeamChoices = chatCache();
    private final Cache<Long, MeetingMenu> chatMeetings = chatCache();

    private final Map<String, MessageHandler> messageHandlers = Map.ofEntries(
            Map.entry(CMD_START, this::start),
            Map.entry(KeyboardFactory.BTN_BACK, (chatId, from) -> back(chatId)),
            Map.entry(KeyboardFactory.BTN_NEXT, (chatId, from) -> fromMainMenu(chatId, this::handleNextRace)),
            Map.entry(KeyboardFactory.BTN_LIVE, (chatId, from) -> fromMainMenu(chatId, this::handleLiveWeekend)),
            Map.entry(KeyboardFactory.BTN_SCHEDULE, (chatId, from) -> handleSchedule(chatId)),
            Map.entry(KeyboardFactory.BTN_RESULTS, (chatId, from) -> handleResults(chatId)),
            Map.entry(KeyboardFactory.BTN_STANDINGS, (chatId, from) -> fromMainMenu(chatId, this::handleStandings)),
            Map.entry(KeyboardFactory.BTN_CIRCUITS, (chatId, from) -> fromMainMenu(chatId, this::handleCircuits)),
            Map.entry(KeyboardFactory.BTN_SETTINGS, (chatId, from) -> fromMainMenu(chatId, this::handleSettings)),
            Map.entry(KeyboardFactory.BTN_SET_NOTIF, (chatId, from) -> handleNotificationsMenu(chatId)),
            Map.entry(KeyboardFactory.BTN_SET_TZ, (chatId, from) -> handleTimezoneMenu(chatId)),
            Map.entry(KeyboardFactory.BTN_SET_REMINDER, (chatId, from) -> handleReminderTimeMenu(chatId)),
            Map.entry(KeyboardFactory.BTN_SET_DRIVER, (chatId, from) -> handleFavoriteDriverMenu(chatId)),
            Map.entry(KeyboardFactory.BTN_SET_TEAM, (chatId, from) -> handleFavoriteTeamMenu(chatId))
    );

    private static final Set<String> EARLY_CALLBACKS = Set.of(
            CallbackData.SCH, CallbackData.RES, CallbackData.QUA, CallbackData.CIR
    );

    private final Map<String, CallbackHandler> callbackHandlers = Map.ofEntries(
            Map.entry(CallbackData.SCH, this::onScheduleCallback),
            Map.entry(CallbackData.RES, this::onResultsCallback),
            Map.entry(CallbackData.QUA, this::onQualifyingCallback),
            Map.entry(CallbackData.CIR, this::onCircuitCallback),
            Map.entry(CallbackData.SET_TZ, this::onTimezoneCallback),
            Map.entry(CallbackData.SET_RM, this::onReminderCallback),
            Map.entry(CallbackData.SET_NR, this::onRaceToggleCallback),
            Map.entry(CallbackData.SET_NQ, this::onQualifyingToggleCallback),
            Map.entry(CallbackData.SET_NS, this::onSprintToggleCallback),
            Map.entry(CallbackData.SET_FD, this::onFavoriteDriverCallback),
            Map.entry(CallbackData.SET_FT, this::onFavoriteTeamCallback),
            Map.entry(CallbackData.SET_FC, this::onClearFavoritesCallback)
    );

    private record MeetingMenu(KeyboardFactory.MeetingKeyboard keyboard, boolean resultsOnly) {
    }

    @FunctionalInterface
    private interface MessageHandler {
        void handle(long chatId, User from) throws TelegramApiException;
    }

    @FunctionalInterface
    private interface ChatAction {
        void handle(long chatId) throws TelegramApiException;
    }

    @FunctionalInterface
    private interface CallbackHandler {
        void handle(CallbackQuery query, long chatId, String argument) throws TelegramApiException;
    }

    private static <T> Cache<Long, T> chatCache() {
        return Caffeine.newBuilder().expireAfterAccess(Duration.ofMinutes(30)).maximumSize(10_000).build();
    }

    public F1TelegramBot(BotProperties botProperties,
                         UserRegistrationService users,
                         RaceInfoService raceInfoService,
                         CircuitService circuitService,
                         TelegramNotifier notifier) {
        this.botProperties = botProperties;
        this.users = users;
        this.raceInfoService = raceInfoService;
        this.circuitService = circuitService;
        this.notifier = notifier;
        this.telegramClient = notifier.client();
    }

    @Override
    public String getBotToken() {
        return botProperties.token();
    }

    @Override
    public LongPollingUpdateConsumer getUpdatesConsumer() {
        return this;
    }

    @Override
    public void consume(List<Update> updates) {
        for (Update update : updates) {
            if (update.hasCallbackQuery()) {
                updateExecutor.submit(update.getCallbackQuery().getFrom().getId(), () -> consume(update));
            } else if (update.hasMessage() && update.getMessage().hasText()) {
                updateExecutor.submit(update.getMessage().getChatId(), () -> consume(update));
            }
        }
    }

    @PreDestroy
    void stopUpdates() {
        updateExecutor.close();
    }

    private void consume(Update update) {
        try {
            if (update.hasCallbackQuery()) {
                handleCallback(update.getCallbackQuery());
                return;
            }
            if (!update.hasMessage() || !update.getMessage().hasText()) {
                return;
            }

            long chatId = update.getMessage().getChatId();
            String text = update.getMessage().getText().trim();
            User from = update.getMessage().getFrom();

            MessageHandler handler = messageHandlers.get(text);
            if (handler != null) {
                handler.handle(chatId, from);
                return;
            }

            MeetingMenu menu = chatMeetings.getIfPresent(chatId);
            Long meetingKey = menu == null ? null : menu.keyboard().labelToMeetingKey().get(text);
            if (meetingKey != null) {
                handleMeetingSelection(chatId, meetingKey, menu);
            } else {
                sendMain(chatId, "Please use the menu buttons below 👇");
            }
        } catch (Exception e) {
            log.error("Failed to process update", e);
        }
    }

    private void start(long chatId, User from) throws TelegramApiException {
        clearMeetingState(chatId);
        chatTeamChoices.invalidate(chatId);
        handleStart(chatId, from);
    }

    private void back(long chatId) {
        clearMeetingState(chatId);
        chatTeamChoices.invalidate(chatId);
        sendMain(chatId, "Main menu. Choose an option below 👇");
    }

    private void fromMainMenu(long chatId, ChatAction action) throws TelegramApiException {
        clearMeetingState(chatId);
        action.handle(chatId);
    }

    private void handleStart(long chatId, User from) throws TelegramApiException {
        String username = from != null ? from.getUserName() : null;
        String firstName = from != null ? from.getFirstName() : null;
        users.registerIfNew(chatId, username, firstName);

        String welcomeText = """
                🏁 Welcome to the F1 info bot!

                • Next Race / Live Weekend — quick status
                • Schedule / Results / Standings / Circuits
                • Settings — timezone, reminders, favorites

                Reminders are on by default for Race, Qualifying, and Sprint.
                Choose a button below 👇""";

        sendMain(chatId, welcomeText);
    }

    private void handleNextRace(long chatId) {
        try {
            sendMain(chatId, raceInfoService.buildNextRaceMessage(opts(chatId)));
        } catch (Exception e) {
            log.error("Next race failed chatId={}", chatId, e);
            sendMain(chatId, "⚠️ Could not load the next race.");
        }
    }

    private void handleLiveWeekend(long chatId) {
        try {
            sendMain(chatId, raceInfoService.buildLiveWeekendMessage(opts(chatId)));
        } catch (Exception e) {
            log.error("Live weekend failed chatId={}", chatId, e);
            sendMain(chatId, "⚠️ Could not load live weekend info.");
        }
    }

    private void handleSchedule(long chatId) throws TelegramApiException {
        try {
            List<MeetingDto> meetings = raceInfoService.getCurrentSeasonMeetings();
            String text = raceInfoService.buildScheduleMessage(meetings, opts(chatId));
            showMeetingList(chatId, meetings, text, false);
        } catch (Exception e) {
            log.error("Schedule failed chatId={}", chatId, e);
            sendMain(chatId, "⚠️ Temporary problem connecting to OpenF1.");
        }
    }

    private void handleResults(long chatId) throws TelegramApiException {
        try {
            List<MeetingDto> meetings = raceInfoService.getFinishedMeetings();
            String text = raceInfoService.buildResultsListMessage(meetings, opts(chatId));
            showMeetingList(chatId, meetings, text, true);
        } catch (Exception e) {
            log.error("Results failed chatId={}", chatId, e);
            sendMain(chatId, "⚠️ Temporary problem connecting to OpenF1.");
        }
    }

    private void showMeetingList(long chatId, List<MeetingDto> meetings, String text, boolean resultsOnly)
            throws TelegramApiException {
        if (meetings.isEmpty()) {
            clearMeetingState(chatId);
            sendMain(chatId, text);
            return;
        }

        KeyboardFactory.MeetingKeyboard keyboard = KeyboardFactory.meetingsMenu(meetings);
        chatMeetings.put(chatId, new MeetingMenu(keyboard, resultsOnly));
        sendWithKeyboard(chatId, text, keyboard.markup());
    }

    private void handleMeetingSelection(long chatId, long meetingKey, MeetingMenu menu) throws TelegramApiException {
        try {
            boolean resultsOnly = menu.resultsOnly();
            String detail = raceInfoService.buildMeetingDetailMessage(meetingKey, resultsOnly, opts(chatId));
            boolean finished = raceInfoService.isRaceFinished(meetingKey);
            sendWithKeyboard(chatId, detail, menu.keyboard().markup());

            // Extra actions (Qualifying / Race results) as inline under the message
            InlineKeyboardMarkup actions = KeyboardFactory.meetingActions(
                    meetingKey, true, resultsOnly || finished);
            if (actions != null) {
                sendInline(chatId, "More for this weekend:", actions);
            }
        } catch (Exception e) {
            log.error("Failed to load meeting detail. meetingKey={}", meetingKey, e);
            sendMain(chatId, "⚠️ Failed to load data. Please try again later.");
        }
    }

    private void clearMeetingState(long chatId) {
        chatMeetings.invalidate(chatId);
    }

    private void handleStandings(long chatId) {
        try {
            sendMain(chatId, raceInfoService.buildStandingsMessage(opts(chatId)));
        } catch (Exception e) {
            log.error("Standings failed chatId={}", chatId, e);
            sendMain(chatId, "⚠️ Could not load championship standings.");
        }
    }

    private void handleCircuits(long chatId) throws TelegramApiException {
        try {
            List<CircuitSummary> circuits = circuitService.getSeasonCircuits();
            String text = circuitService.buildCircuitsListMessage(circuits);
            if (circuits.isEmpty()) {
                sendMain(chatId, text);
                return;
            }
            sendInline(chatId, text, KeyboardFactory.circuitsInline(circuits));
        } catch (Exception e) {
            log.error("Circuits failed chatId={}", chatId, e);
            sendMain(chatId, "⚠️ Failed to load the circuits list.");
        }
    }

    private void handleSettings(long chatId) throws TelegramApiException {
        users.registerIfNew(chatId, null, null);
        UserEntity user = users.requireUser(chatId);
        String text = settingsSummary(user);
        sendWithKeyboard(chatId, text, KeyboardFactory.settingsMenu());
    }

    private void handleNotificationsMenu(long chatId) throws TelegramApiException {
        UserEntity user = users.requireUser(chatId);
        String text = "🔔 Notification preferences\n\nTap to toggle:";
        sendInline(chatId, text, KeyboardFactory.notificationsInline(user));
    }

    private void handleTimezoneMenu(long chatId) throws TelegramApiException {
        UserEntity user = users.requireUser(chatId);
        String text = "🌐 Choose your timezone\n\nCurrent: "
                + TimezoneCatalog.labelForZoneId(user.getTimezone());
        sendInline(chatId, text, KeyboardFactory.timezoneInline());
    }

    private void handleReminderTimeMenu(long chatId) throws TelegramApiException {
        UserEntity user = users.requireUser(chatId);
        String text = "⏱ Reminder lead time\n\nCurrent: "
                + user.getReminderMinutesBefore()
                + " minutes before session start.\nTap a new value:";
        sendInline(chatId, text, KeyboardFactory.reminderTimeInline(user.getReminderMinutesBefore()));
    }

    private void handleFavoriteDriverMenu(long chatId) throws TelegramApiException {
        List<DriverDto> drivers = raceInfoService.listDriversForFavorites();
        if (drivers.isEmpty()) {
            sendWithKeyboard(chatId, "⚠️ Driver list unavailable right now.", KeyboardFactory.settingsMenu());
            return;
        }
        sendInline(chatId, "⭐ Pick your favorite driver:", KeyboardFactory.driversInline(drivers));
    }

    private void handleFavoriteTeamMenu(long chatId) throws TelegramApiException {
        List<String> teams = raceInfoService.listTeamsForFavorites();
        if (teams.isEmpty()) {
            sendWithKeyboard(chatId, "⚠️ Team list unavailable right now.", KeyboardFactory.settingsMenu());
            return;
        }
        chatTeamChoices.put(chatId, teams);
        sendInline(chatId, "⭐ Pick your favorite team:", KeyboardFactory.teamsInline(teams));
    }

    private void handleCallback(CallbackQuery query) throws TelegramApiException {
        String data = query.getData();
        long chatId = query.getFrom().getId();
        String callbackId = query.getId();

        if (data == null) {
            answerCallback(callbackId, null);
            return;
        }

        int delimiter = data.indexOf(':') + 1;
        String action = delimiter == 0 ? data : data.substring(0, delimiter);
        boolean acknowledged = EARLY_CALLBACKS.contains(action);
        if (acknowledged) {
            try {
                answerCallback(callbackId, null);
            } catch (TelegramApiException e) {
                log.debug("Could not acknowledge callback {}", callbackId, e);
            }
        }

        try {
            users.registerIfNew(chatId, query.getFrom().getUserName(), query.getFrom().getFirstName());
            CallbackHandler handler = callbackHandlers.get(action);
            if (handler == null) {
                answerCallback(callbackId, "Unknown action");
            } else {
                handler.handle(query, chatId, data.substring(delimiter));
            }
        } catch (Exception e) {
            log.error("Callback failed data={} chatId={}", data, chatId, e);
            if (!acknowledged) {
                answerCallback(callbackId, "Something went wrong");
            }
            sendMain(chatId, "⚠️ Failed to load data. Please try again.");
        }
    }

    private void onScheduleCallback(CallbackQuery query, long chatId, String argument)
            throws TelegramApiException {
        long meetingKey = Long.parseLong(argument);
        String detail = raceInfoService.buildMeetingDetailMessage(meetingKey, false, opts(chatId));
        boolean finished = raceInfoService.isRaceFinished(meetingKey);
        sendInline(chatId, detail, KeyboardFactory.meetingActions(meetingKey, true, finished));
    }

    private void onResultsCallback(CallbackQuery query, long chatId, String argument)
            throws TelegramApiException {
        long meetingKey = Long.parseLong(argument);
        String detail = raceInfoService.buildMeetingDetailMessage(meetingKey, true, opts(chatId));
        sendInline(chatId, detail, KeyboardFactory.meetingActions(meetingKey, true, false));
    }

    private void onQualifyingCallback(CallbackQuery query, long chatId, String argument)
            throws TelegramApiException {
        long meetingKey = Long.parseLong(argument);
        String detail = raceInfoService.buildQualifyingResultsMessage(meetingKey, opts(chatId));
        sendInline(chatId, detail, KeyboardFactory.meetingActions(meetingKey, false, true));
    }

    private void onCircuitCallback(CallbackQuery query, long chatId, String argument)
            throws TelegramApiException {
        int circuitKey = Integer.parseInt(argument);
        sendMain(chatId, circuitService.buildCircuitDetailMessage(circuitKey));
    }

    private void onTimezoneCallback(CallbackQuery query, long chatId, String argument)
            throws TelegramApiException {
        String callbackId = query.getId();
        String code = argument;
        String zone = TimezoneCatalog.OPTIONS.get(code);
        if (zone != null) {
            users.setTimezone(chatId, zone);
            answerCallback(callbackId, "Timezone: " + code);
            sendWithKeyboard(chatId, settingsSummary(users.requireUser(chatId)), KeyboardFactory.settingsMenu());
        } else {
            answerCallback(callbackId, "Unknown timezone");
        }
    }

    private void onReminderCallback(CallbackQuery query, long chatId, String argument)
            throws TelegramApiException {
        String callbackId = query.getId();
        int minutes = Integer.parseInt(argument);
        if (!KeyboardFactory.REMINDER_MINUTE_OPTIONS.contains(minutes)) {
            answerCallback(callbackId, "Invalid value");
            return;
        }
        users.setReminderMinutesBefore(chatId, minutes);
        answerCallback(callbackId, "Reminder: " + minutes + " min");
        sendWithKeyboard(chatId, settingsSummary(users.requireUser(chatId)), KeyboardFactory.settingsMenu());
    }

    private void onRaceToggleCallback(CallbackQuery query, long chatId, String argument)
            throws TelegramApiException {
        String callbackId = query.getId();
        UserEntity user = users.requireUser(chatId);
        users.setNotifyRace(chatId, !user.isNotifyRace());
        answerCallback(callbackId, "Race reminders updated");
        sendInline(chatId, "🔔 Notification preferences\n\nTap to toggle:",
                KeyboardFactory.notificationsInline(users.requireUser(chatId)));
    }

    private void onQualifyingToggleCallback(CallbackQuery query, long chatId, String argument)
            throws TelegramApiException {
        String callbackId = query.getId();
        UserEntity user = users.requireUser(chatId);
        users.setNotifyQuali(chatId, !user.isNotifyQuali());
        answerCallback(callbackId, "Quali reminders updated");
        sendInline(chatId, "🔔 Notification preferences\n\nTap to toggle:",
                KeyboardFactory.notificationsInline(users.requireUser(chatId)));
    }

    private void onSprintToggleCallback(CallbackQuery query, long chatId, String argument)
            throws TelegramApiException {
        String callbackId = query.getId();
        UserEntity user = users.requireUser(chatId);
        users.setNotifySprint(chatId, !user.isNotifySprint());
        answerCallback(callbackId, "Sprint reminders updated");
        sendInline(chatId, "🔔 Notification preferences\n\nTap to toggle:",
                KeyboardFactory.notificationsInline(users.requireUser(chatId)));
    }

    private void onFavoriteDriverCallback(CallbackQuery query, long chatId, String argument)
            throws TelegramApiException {
        String callbackId = query.getId();
        int number = Integer.parseInt(argument);
        users.setFavoriteDriver(chatId, number);
        answerCallback(callbackId, "Favorite driver saved");
        sendWithKeyboard(chatId, settingsSummary(users.requireUser(chatId)), KeyboardFactory.settingsMenu());
    }

    private void onFavoriteTeamCallback(CallbackQuery query, long chatId, String argument)
            throws TelegramApiException {
        String callbackId = query.getId();
        int index = Integer.parseInt(argument);
        List<String> teams = chatTeamChoices.getIfPresent(chatId);
        if (teams != null && index >= 0 && index < teams.size()) {
            users.setFavoriteTeam(chatId, teams.get(index));
            answerCallback(callbackId, "Favorite team saved");
            sendWithKeyboard(chatId, settingsSummary(users.requireUser(chatId)), KeyboardFactory.settingsMenu());
        } else {
            answerCallback(callbackId, "Team expired — open menu again");
        }
    }

    private void onClearFavoritesCallback(CallbackQuery query, long chatId, String argument)
            throws TelegramApiException {
        String callbackId = query.getId();
        users.setFavoriteDriver(chatId, null);
        users.setFavoriteTeam(chatId, null);
        answerCallback(callbackId, "Favorites cleared");
        sendWithKeyboard(chatId, settingsSummary(users.requireUser(chatId)), KeyboardFactory.settingsMenu());
    }

    private String settingsSummary(UserEntity user) {
        String driver = user.getFavoriteDriverNumber() != null
                ? "#" + user.getFavoriteDriverNumber()
                : "none";
        String team = user.getFavoriteTeam() != null ? user.getFavoriteTeam() : "none";
        return """
                ⚙️ Settings

                🌐 Timezone: %s
                🔔 Race: %s | Quali: %s | Sprint: %s
                ⏱ Reminder: %d minutes before
                ⭐ Driver: %s
                ⭐ Team: %s
                """.formatted(
                TimezoneCatalog.labelForZoneId(user.getTimezone()),
                onOff(user.isNotifyRace()),
                onOff(user.isNotifyQuali()),
                onOff(user.isNotifySprint()),
                user.getReminderMinutesBefore(),
                driver,
                team
        ).trim();
    }

    private static String onOff(boolean value) {
        return value ? "ON" : "OFF";
    }

    private DisplayOptions opts(long chatId) {
        return users.displayOptions(chatId);
    }

    private void sendMain(long chatId, String text) {
        notifier.send(chatId, truncate(text), KeyboardFactory.mainMenu());
    }

    private void sendWithKeyboard(long chatId, String text, ReplyKeyboard keyboard) throws TelegramApiException {
        telegramClient.execute(SendMessage.builder()
                .chatId(chatId)
                .text(truncate(text))
                .replyMarkup(keyboard)
                .build());
    }

    private void sendInline(long chatId, String text, InlineKeyboardMarkup inline) throws TelegramApiException {
        SendMessage.SendMessageBuilder builder = SendMessage.builder()
                .chatId(chatId)
                .text(truncate(text));
        if (inline != null && inline.getKeyboard() != null && !inline.getKeyboard().isEmpty()) {
            builder.replyMarkup(inline);
        }
        telegramClient.execute(builder.build());
    }

    private void answerCallback(String callbackId, String text) throws TelegramApiException {
        AnswerCallbackQuery.AnswerCallbackQueryBuilder builder = AnswerCallbackQuery.builder()
                .callbackQueryId(callbackId);
        if (text != null) {
            builder.text(text);
        }
        telegramClient.execute(builder.build());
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
