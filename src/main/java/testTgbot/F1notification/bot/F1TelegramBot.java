package testTgbot.F1notification.bot;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.telegram.telegrambots.client.okhttp.OkHttpTelegramClient;
import org.telegram.telegrambots.longpolling.interfaces.LongPollingUpdateConsumer;
import org.telegram.telegrambots.longpolling.starter.SpringLongPollingBot;
import org.telegram.telegrambots.longpolling.util.LongPollingSingleThreadUpdateConsumer;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.User;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.ReplyKeyboardMarkup;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.generics.TelegramClient;

import testTgbot.F1notification.circuit.CircuitService;
import testTgbot.F1notification.circuit.CircuitService.CircuitSummary;
import testTgbot.F1notification.config.BotProperties;
import testTgbot.F1notification.openf1.dto.MeetingDto;
import testTgbot.F1notification.openf1.dto.RaceInfoService;
import testTgbot.F1notification.user.UserRegistrationService;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Component
public class F1TelegramBot implements SpringLongPollingBot, LongPollingSingleThreadUpdateConsumer {

    private static final String CMD_START = "/start";
    private static final int TELEGRAM_MAX_MESSAGE_LENGTH = 4000;

    private final BotProperties botProperties;
    private final UserRegistrationService userRegistrationService;
    private final RaceInfoService raceInfoService;
    private final CircuitService circuitService;
    private final TelegramClient telegramClient;

    private final Map<Long, Map<String, Long>> chatMeetingButtons = new ConcurrentHashMap<>();
    private final Map<Long, Map<String, Integer>> chatCircuitButtons = new ConcurrentHashMap<>();
    private final Map<Long, Boolean> chatResultsOnly = new ConcurrentHashMap<>();
    private final Map<Long, ReplyKeyboardMarkup> chatListKeyboard = new ConcurrentHashMap<>();

    public F1TelegramBot(BotProperties botProperties,
                          UserRegistrationService userRegistrationService,
                          RaceInfoService raceInfoService,
                          CircuitService circuitService) {
        this.botProperties = botProperties;
        this.userRegistrationService = userRegistrationService;
        this.raceInfoService = raceInfoService;
        this.circuitService = circuitService;
        this.telegramClient = new OkHttpTelegramClient(botProperties.token());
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
    public void consume(Update update) {
        if (!update.hasMessage() || !update.getMessage().hasText()) {
            return;
        }

        long chatId = update.getMessage().getChatId();
        String text = update.getMessage().getText().trim();
        User from = update.getMessage().getFrom();

        try {
            if (CMD_START.equals(text)) {
                clearChatState(chatId);
                handleStart(chatId, from);
            } else if (KeyboardFactory.BTN_BACK.equals(text)) {
                clearChatState(chatId);
                sendWithMainMenu(chatId, "Main menu. Choose Schedule, Results, or Circuits 👇");
            } else if (KeyboardFactory.BTN_SCHEDULE.equals(text)) {
                handleSchedule(chatId);
            } else if (KeyboardFactory.BTN_RESULTS.equals(text)) {
                handleResults(chatId);
            } else if (KeyboardFactory.BTN_CIRCUITS.equals(text)) {
                handleCircuits(chatId);
            } else if (chatMeetingButtons.containsKey(chatId)
                    && chatMeetingButtons.get(chatId).containsKey(text)) {
                handleMeetingSelection(chatId, chatMeetingButtons.get(chatId).get(text));
            } else if (chatCircuitButtons.containsKey(chatId)
                    && chatCircuitButtons.get(chatId).containsKey(text)) {
                handleCircuitSelection(chatId, chatCircuitButtons.get(chatId).get(text));
            } else {
                sendWithMainMenu(chatId, "Please use Schedule, Results, or Circuits from the menu below 👇");
            }
        } catch (TelegramApiException e) {
            log.error("Failed to send Telegram message. chatId={}", chatId, e);
        }
    }

    private void handleStart(long chatId, User from) throws TelegramApiException {
        String username = from != null ? from.getUserName() : null;
        String firstName = from != null ? from.getFirstName() : null;

        userRegistrationService.registerIfNew(chatId, username, firstName);

        String welcomeText = """
                🏁 Welcome to the F1 info bot!

                • Schedule — season calendar
                • Results — finished race results
                • Circuits — circuit information

                Choose a button below 👇""";

        sendWithMainMenu(chatId, welcomeText);
    }

    private void handleSchedule(long chatId) throws TelegramApiException {
        try {
            clearCircuitState(chatId);
            List<MeetingDto> meetings = raceInfoService.getCurrentSeasonMeetings();
            String text = raceInfoService.buildScheduleMessage(meetings);
            showMeetingList(chatId, meetings, text, false);
        } catch (Exception e) {
            log.error("Failed to load schedule. chatId={}", chatId, e);
            sendWithMainMenu(chatId, "⚠️ Temporary problem connecting to OpenF1. Please try again later.");
        }
    }

    private void handleResults(long chatId) throws TelegramApiException {
        try {
            clearCircuitState(chatId);
            List<MeetingDto> meetings = raceInfoService.getFinishedMeetings();
            String text = raceInfoService.buildResultsListMessage(meetings);
            showMeetingList(chatId, meetings, text, true);
        } catch (Exception e) {
            log.error("Failed to load results. chatId={}", chatId, e);
            sendWithMainMenu(chatId, "⚠️ Temporary problem connecting to OpenF1. Please try again later.");
        }
    }

    private void handleCircuits(long chatId) throws TelegramApiException {
        try {
            clearMeetingState(chatId);
            List<CircuitSummary> circuits = circuitService.getSeasonCircuits();
            String text = circuitService.buildCircuitsListMessage(circuits);

            if (circuits.isEmpty()) {
                sendWithMainMenu(chatId, truncate(text));
                return;
            }

            KeyboardFactory.CircuitKeyboard keyboard = KeyboardFactory.circuitsMenu(circuits);
            chatCircuitButtons.put(chatId, keyboard.labelToCircuitKey());
            chatListKeyboard.put(chatId, keyboard.markup());

            SendMessage message = SendMessage.builder()
                    .chatId(chatId)
                    .text(truncate(text))
                    .replyMarkup(keyboard.markup())
                    .build();
            telegramClient.execute(message);
        } catch (Exception e) {
            log.error("Failed to load circuits. chatId={}", chatId, e);
            sendWithMainMenu(chatId, "⚠️ Failed to load the circuits list.");
        }
    }

    private void showMeetingList(long chatId, List<MeetingDto> meetings, String text, boolean resultsOnly)
            throws TelegramApiException {
        if (meetings.isEmpty()) {
            clearChatState(chatId);
            sendWithMainMenu(chatId, truncate(text));
            return;
        }

        KeyboardFactory.MeetingKeyboard keyboard = KeyboardFactory.meetingsMenu(meetings);
        chatMeetingButtons.put(chatId, keyboard.labelToMeetingKey());
        chatResultsOnly.put(chatId, resultsOnly);
        chatListKeyboard.put(chatId, keyboard.markup());

        SendMessage message = SendMessage.builder()
                .chatId(chatId)
                .text(truncate(text))
                .replyMarkup(keyboard.markup())
                .build();
        telegramClient.execute(message);
    }

    private void handleMeetingSelection(long chatId, long meetingKey) throws TelegramApiException {
        try {
            boolean resultsOnly = Boolean.TRUE.equals(chatResultsOnly.get(chatId));
            String detail = raceInfoService.buildMeetingDetailMessage(meetingKey, resultsOnly);
            sendWithCurrentListOrMain(chatId, detail);
        } catch (Exception e) {
            log.error("Failed to load meeting detail. meetingKey={}", meetingKey, e);
            sendWithMainMenu(chatId, "⚠️ Failed to load data. Please try again later.");
        }
    }

    private void handleCircuitSelection(long chatId, int circuitKey) throws TelegramApiException {
        try {
            String detail = circuitService.buildCircuitDetailMessage(circuitKey);
            sendWithCurrentListOrMain(chatId, detail);
        } catch (Exception e) {
            log.error("Failed to load circuit detail. circuitKey={}", circuitKey, e);
            sendWithMainMenu(chatId, "⚠️ Failed to load circuit information.");
        }
    }

    private void sendWithCurrentListOrMain(long chatId, String text) throws TelegramApiException {
        ReplyKeyboardMarkup listKeyboard = chatListKeyboard.get(chatId);
        SendMessage.SendMessageBuilder builder = SendMessage.builder()
                .chatId(chatId)
                .text(truncate(text));
        if (listKeyboard != null) {
            builder.replyMarkup(listKeyboard);
        } else {
            builder.replyMarkup(KeyboardFactory.mainMenu());
        }
        telegramClient.execute(builder.build());
    }

    private void clearMeetingState(long chatId) {
        chatMeetingButtons.remove(chatId);
        chatResultsOnly.remove(chatId);
    }

    private void clearCircuitState(long chatId) {
        chatCircuitButtons.remove(chatId);
    }

    private void clearChatState(long chatId) {
        clearMeetingState(chatId);
        clearCircuitState(chatId);
        chatListKeyboard.remove(chatId);
    }

    private void sendWithMainMenu(long chatId, String text) throws TelegramApiException {
        SendMessage message = SendMessage.builder()
                .chatId(chatId)
                .text(text)
                .replyMarkup(KeyboardFactory.mainMenu())
                .build();
        telegramClient.execute(message);
    }

    private String truncate(String text) {
        if (text.length() <= TELEGRAM_MAX_MESSAGE_LENGTH) {
            return text;
        }
        return text.substring(0, TELEGRAM_MAX_MESSAGE_LENGTH - 1) + "…";
    }
}
