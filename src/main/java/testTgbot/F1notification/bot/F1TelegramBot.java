package testTgbot.F1notification.bot;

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
import org.telegram.telegrambots.meta.api.objects.replykeyboard.ReplyKeyboardMarkup;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.generics.TelegramClient;

import testTgbot.F1notification.circuit.CircuitService;
import testTgbot.F1notification.circuit.CircuitService.CircuitSummary;
import testTgbot.F1notification.config.BotProperties;
import testTgbot.F1notification.notify.TelegramNotifier;
import testTgbot.F1notification.openf1.dto.DriverDto;
import testTgbot.F1notification.openf1.dto.MeetingDto;
import testTgbot.F1notification.openf1.dto.RaceInfoService;
import testTgbot.F1notification.user.DisplayOptions;
import testTgbot.F1notification.user.TimezoneCatalog;
import testTgbot.F1notification.user.UserEntity;
import testTgbot.F1notification.user.UserRegistrationService;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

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

    /** Temporary map for favorite-team index → team name per chat. */
    private final Map<Long, List<String>> chatTeamChoices = new ConcurrentHashMap<>();
    private final Map<Long, Map<String, Long>> chatMeetingButtons = new ConcurrentHashMap<>();
    private final Map<Long, Boolean> chatResultsOnly = new ConcurrentHashMap<>();
    private final Map<Long, ReplyKeyboardMarkup> chatListKeyboard = new ConcurrentHashMap<>();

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

            if (CMD_START.equals(text)) {
                clearMeetingState(chatId);
                chatTeamChoices.remove(chatId);
                handleStart(chatId, from);
            } else if (KeyboardFactory.BTN_BACK.equals(text)) {
                clearMeetingState(chatId);
                chatTeamChoices.remove(chatId);
                sendMain(chatId, "Main menu. Choose an option below 👇");
            } else if (KeyboardFactory.BTN_NEXT.equals(text)) {
                clearMeetingState(chatId);
                handleNextRace(chatId);
            } else if (KeyboardFactory.BTN_LIVE.equals(text)) {
                clearMeetingState(chatId);
                handleLiveWeekend(chatId);
            } else if (KeyboardFactory.BTN_SCHEDULE.equals(text)) {
                handleSchedule(chatId);
            } else if (KeyboardFactory.BTN_RESULTS.equals(text)) {
                handleResults(chatId);
            } else if (KeyboardFactory.BTN_STANDINGS.equals(text)) {
                clearMeetingState(chatId);
                handleStandings(chatId);
            } else if (KeyboardFactory.BTN_CIRCUITS.equals(text)) {
                clearMeetingState(chatId);
                handleCircuits(chatId);
            } else if (KeyboardFactory.BTN_SETTINGS.equals(text)) {
                clearMeetingState(chatId);
                handleSettings(chatId);
            } else if (KeyboardFactory.BTN_SET_NOTIF.equals(text)) {
                handleNotificationsMenu(chatId);
            } else if (KeyboardFactory.BTN_SET_TZ.equals(text)) {
                handleTimezoneMenu(chatId);
            } else if (KeyboardFactory.BTN_SET_REMINDER.equals(text)) {
                handleReminderTimeMenu(chatId);
            } else if (KeyboardFactory.BTN_SET_DRIVER.equals(text)) {
                handleFavoriteDriverMenu(chatId);
            } else if (KeyboardFactory.BTN_SET_TEAM.equals(text)) {
                handleFavoriteTeamMenu(chatId);
            } else if (chatMeetingButtons.containsKey(chatId)
                    && chatMeetingButtons.get(chatId).containsKey(text)) {
                handleMeetingSelection(chatId, chatMeetingButtons.get(chatId).get(text));
            } else {
                sendMain(chatId, "Please use the menu buttons below 👇");
            }
        } catch (Exception e) {
            log.error("Failed to process update", e);
        }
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
        chatMeetingButtons.put(chatId, keyboard.labelToMeetingKey());
        chatResultsOnly.put(chatId, resultsOnly);
        chatListKeyboard.put(chatId, keyboard.markup());
        sendWithKeyboard(chatId, text, keyboard.markup());
    }

    private void handleMeetingSelection(long chatId, long meetingKey) throws TelegramApiException {
        try {
            boolean resultsOnly = Boolean.TRUE.equals(chatResultsOnly.get(chatId));
            String detail = raceInfoService.buildMeetingDetailMessage(meetingKey, resultsOnly, opts(chatId));
            boolean finished = raceInfoService.isRaceFinished(meetingKey);
            ReplyKeyboardMarkup listKeyboard = chatListKeyboard.get(chatId);

            // Keep race list on the bottom reply keyboard
            if (listKeyboard != null) {
                sendWithKeyboard(chatId, detail, listKeyboard);
            } else {
                sendMain(chatId, detail);
            }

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
        chatMeetingButtons.remove(chatId);
        chatResultsOnly.remove(chatId);
        chatListKeyboard.remove(chatId);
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

        boolean acknowledged = data.startsWith(CallbackData.SCH) || data.startsWith(CallbackData.RES)
                || data.startsWith(CallbackData.QUA) || data.startsWith(CallbackData.CIR);
        if (acknowledged) {
            try {
                answerCallback(callbackId, null);
            } catch (TelegramApiException e) {
                log.debug("Could not acknowledge callback {}", callbackId, e);
            }
        }

        try {
            users.registerIfNew(chatId, query.getFrom().getUserName(), query.getFrom().getFirstName());
            if (data.startsWith(CallbackData.SCH)) {
                long meetingKey = Long.parseLong(data.substring(CallbackData.SCH.length()));
                String detail = raceInfoService.buildMeetingDetailMessage(meetingKey, false, opts(chatId));
                boolean finished = raceInfoService.isRaceFinished(meetingKey);
                sendInline(chatId, detail, KeyboardFactory.meetingActions(meetingKey, true, finished));
            } else if (data.startsWith(CallbackData.RES)) {
                long meetingKey = Long.parseLong(data.substring(CallbackData.RES.length()));
                String detail = raceInfoService.buildMeetingDetailMessage(meetingKey, true, opts(chatId));
                sendInline(chatId, detail, KeyboardFactory.meetingActions(meetingKey, true, false));
            } else if (data.startsWith(CallbackData.QUA)) {
                long meetingKey = Long.parseLong(data.substring(CallbackData.QUA.length()));
                String detail = raceInfoService.buildQualifyingResultsMessage(meetingKey, opts(chatId));
                sendInline(chatId, detail, KeyboardFactory.meetingActions(meetingKey, false, true));
            } else if (data.startsWith(CallbackData.CIR)) {
                int circuitKey = Integer.parseInt(data.substring(CallbackData.CIR.length()));
                sendMain(chatId, circuitService.buildCircuitDetailMessage(circuitKey));
            } else if (data.startsWith(CallbackData.SET_TZ)) {
                String code = data.substring(CallbackData.SET_TZ.length());
                String zone = TimezoneCatalog.OPTIONS.get(code);
                if (zone != null) {
                    users.setTimezone(chatId, zone);
                    answerCallback(callbackId, "Timezone: " + code);
                    sendWithKeyboard(chatId, settingsSummary(users.requireUser(chatId)), KeyboardFactory.settingsMenu());
                } else {
                    answerCallback(callbackId, "Unknown timezone");
                }
            } else if (data.startsWith(CallbackData.SET_RM)) {
                int minutes = Integer.parseInt(data.substring(CallbackData.SET_RM.length()));
                if (!KeyboardFactory.REMINDER_MINUTE_OPTIONS.contains(minutes)) {
                    answerCallback(callbackId, "Invalid value");
                    return;
                }
                users.setReminderMinutesBefore(chatId, minutes);
                answerCallback(callbackId, "Reminder: " + minutes + " min");
                sendWithKeyboard(chatId, settingsSummary(users.requireUser(chatId)), KeyboardFactory.settingsMenu());
            } else if (CallbackData.SET_NR.equals(data)) {
                UserEntity user = users.requireUser(chatId);
                users.setNotifyRace(chatId, !user.isNotifyRace());
                answerCallback(callbackId, "Race reminders updated");
                sendInline(chatId, "🔔 Notification preferences\n\nTap to toggle:",
                        KeyboardFactory.notificationsInline(users.requireUser(chatId)));
            } else if (CallbackData.SET_NQ.equals(data)) {
                UserEntity user = users.requireUser(chatId);
                users.setNotifyQuali(chatId, !user.isNotifyQuali());
                answerCallback(callbackId, "Quali reminders updated");
                sendInline(chatId, "🔔 Notification preferences\n\nTap to toggle:",
                        KeyboardFactory.notificationsInline(users.requireUser(chatId)));
            } else if (CallbackData.SET_NS.equals(data)) {
                UserEntity user = users.requireUser(chatId);
                users.setNotifySprint(chatId, !user.isNotifySprint());
                answerCallback(callbackId, "Sprint reminders updated");
                sendInline(chatId, "🔔 Notification preferences\n\nTap to toggle:",
                        KeyboardFactory.notificationsInline(users.requireUser(chatId)));
            } else if (data.startsWith(CallbackData.SET_FD)) {
                int number = Integer.parseInt(data.substring(CallbackData.SET_FD.length()));
                users.setFavoriteDriver(chatId, number);
                answerCallback(callbackId, "Favorite driver saved");
                sendWithKeyboard(chatId, settingsSummary(users.requireUser(chatId)), KeyboardFactory.settingsMenu());
            } else if (data.startsWith(CallbackData.SET_FT)) {
                int index = Integer.parseInt(data.substring(CallbackData.SET_FT.length()));
                List<String> teams = chatTeamChoices.getOrDefault(chatId, List.of());
                if (index >= 0 && index < teams.size()) {
                    users.setFavoriteTeam(chatId, teams.get(index));
                    answerCallback(callbackId, "Favorite team saved");
                    sendWithKeyboard(chatId, settingsSummary(users.requireUser(chatId)), KeyboardFactory.settingsMenu());
                } else {
                    answerCallback(callbackId, "Team expired — open menu again");
                }
            } else if (CallbackData.SET_FC.equals(data)) {
                users.setFavoriteDriver(chatId, null);
                users.setFavoriteTeam(chatId, null);
                answerCallback(callbackId, "Favorites cleared");
                sendWithKeyboard(chatId, settingsSummary(users.requireUser(chatId)), KeyboardFactory.settingsMenu());
            } else {
                answerCallback(callbackId, "Unknown action");
            }
        } catch (Exception e) {
            log.error("Callback failed data={} chatId={}", data, chatId, e);
            if (!acknowledged) {
                answerCallback(callbackId, "Something went wrong");
            }
            sendMain(chatId, "⚠️ Failed to load data. Please try again.");
        }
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
