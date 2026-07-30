package testTgbot.F1notification.bot;

import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.ReplyKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardRow;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.KeyboardButton;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.KeyboardRow;

import testTgbot.F1notification.circuit.CircuitService.CircuitSummary;
import testTgbot.F1notification.openf1.dto.DriverDto;
import testTgbot.F1notification.openf1.dto.MeetingDto;
import testTgbot.F1notification.user.TimezoneCatalog;
import testTgbot.F1notification.user.UserEntity;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class KeyboardFactory {

    public static final String BTN_NEXT = "Next Race";
    public static final String BTN_LIVE = "Live Weekend";
    public static final String BTN_SCHEDULE = "Schedule";
    public static final String BTN_RESULTS = "Results";
    public static final String BTN_STANDINGS = "Standings";
    public static final String BTN_CIRCUITS = "Circuits";
    public static final String BTN_SETTINGS = "Settings";
    public static final String BTN_BACK = "⬅️ Back";

    public static final String BTN_SET_NOTIF = "Notifications";
    public static final String BTN_SET_TZ = "Timezone";
    public static final String BTN_SET_REMINDER = "Reminder time";
    public static final String BTN_SET_DRIVER = "Favorite driver";
    public static final String BTN_SET_TEAM = "Favorite team";

    public static final List<Integer> REMINDER_MINUTE_OPTIONS = List.of(5, 10, 15, 30, 60, 120);

    private static final DateTimeFormatter SHORT_DATE = DateTimeFormatter.ofPattern("dd.MM");
    private static final int BUTTON_MAX_LENGTH = 64;

    private KeyboardFactory() {
    }

    public static ReplyKeyboardMarkup mainMenu() {
        KeyboardRow row1 = new KeyboardRow();
        row1.add(new KeyboardButton(BTN_NEXT));
        row1.add(new KeyboardButton(BTN_LIVE));

        KeyboardRow row2 = new KeyboardRow();
        row2.add(new KeyboardButton(BTN_SCHEDULE));
        row2.add(new KeyboardButton(BTN_RESULTS));

        KeyboardRow row3 = new KeyboardRow();
        row3.add(new KeyboardButton(BTN_STANDINGS));
        row3.add(new KeyboardButton(BTN_CIRCUITS));

        KeyboardRow row4 = new KeyboardRow();
        row4.add(new KeyboardButton(BTN_SETTINGS));

        return ReplyKeyboardMarkup.builder()
                .keyboard(List.of(row1, row2, row3, row4))
                .resizeKeyboard(true)
                .isPersistent(false)
                .build();
    }

    public static ReplyKeyboardMarkup settingsMenu() {
        KeyboardRow row1 = new KeyboardRow();
        row1.add(new KeyboardButton(BTN_SET_NOTIF));
        row1.add(new KeyboardButton(BTN_SET_TZ));

        KeyboardRow row2 = new KeyboardRow();
        row2.add(new KeyboardButton(BTN_SET_REMINDER));

        KeyboardRow row3 = new KeyboardRow();
        row3.add(new KeyboardButton(BTN_SET_DRIVER));
        row3.add(new KeyboardButton(BTN_SET_TEAM));

        KeyboardRow row4 = new KeyboardRow();
        row4.add(new KeyboardButton(BTN_BACK));

        return ReplyKeyboardMarkup.builder()
                .keyboard(List.of(row1, row2, row3, row4))
                .resizeKeyboard(true)
                .isPersistent(false)
                .build();
    }

    public static MeetingKeyboard meetingsMenu(List<MeetingDto> meetings) {
        Map<String, Long> labelToMeetingKey = new LinkedHashMap<>();
        List<KeyboardRow> rows = new ArrayList<>();

        for (MeetingDto meeting : meetings) {
            if (meeting.meetingKey() == null) {
                continue;
            }
            String label = uniqueMeetingLabel(meeting, labelToMeetingKey);
            labelToMeetingKey.put(label, meeting.meetingKey());

            KeyboardRow row = new KeyboardRow();
            row.add(new KeyboardButton(label));
            rows.add(row);
        }

        rows.add(backRow());
        return new MeetingKeyboard(markup(rows), labelToMeetingKey);
    }

    public static InlineKeyboardMarkup meetingsInline(List<MeetingDto> meetings, boolean resultsOnly) {
        List<InlineKeyboardRow> rows = new ArrayList<>();
        for (MeetingDto meeting : meetings) {
            if (meeting.meetingKey() == null) {
                continue;
            }
            String label = meetingButtonLabel(meeting);
            String data = resultsOnly
                    ? CallbackData.results(meeting.meetingKey())
                    : CallbackData.schedule(meeting.meetingKey());
            rows.add(new InlineKeyboardRow(button(label, data)));
        }
        return new InlineKeyboardMarkup(rows);
    }

    public static InlineKeyboardMarkup circuitsInline(List<CircuitSummary> circuits) {
        List<InlineKeyboardRow> rows = new ArrayList<>();
        for (CircuitSummary circuit : circuits) {
            rows.add(new InlineKeyboardRow(button(
                    truncate(circuit.shortName(), BUTTON_MAX_LENGTH),
                    CallbackData.circuit(circuit.circuitKey()))));
        }
        return new InlineKeyboardMarkup(rows);
    }

    public static InlineKeyboardMarkup meetingActions(long meetingKey, boolean showQuali, boolean showRaceResults) {
        List<InlineKeyboardButton> buttons = new ArrayList<>();
        if (showRaceResults) {
            buttons.add(button("Race results", CallbackData.results(meetingKey)));
        }
        if (showQuali) {
            buttons.add(button("Qualifying", CallbackData.quali(meetingKey)));
        }
        if (buttons.isEmpty()) {
            return null;
        }
        return new InlineKeyboardMarkup(List.of(new InlineKeyboardRow(buttons)));
    }

    public static InlineKeyboardMarkup timezoneInline() {
        List<InlineKeyboardRow> rows = new ArrayList<>();
        InlineKeyboardRow current = new InlineKeyboardRow();
        for (Map.Entry<String, String> entry : TimezoneCatalog.OPTIONS.entrySet()) {
            current.add(button(entry.getKey(), CallbackData.timezone(entry.getKey())));
            if (current.size() == 3) {
                rows.add(current);
                current = new InlineKeyboardRow();
            }
        }
        if (!current.isEmpty()) {
            rows.add(current);
        }
        return new InlineKeyboardMarkup(rows);
    }

    public static InlineKeyboardMarkup notificationsInline(UserEntity user) {
        InlineKeyboardRow row1 = new InlineKeyboardRow(
                button((user.isNotifyRace() ? "✅" : "❌") + " Race", CallbackData.SET_NR),
                button((user.isNotifyQuali() ? "✅" : "❌") + " Quali", CallbackData.SET_NQ),
                button((user.isNotifySprint() ? "✅" : "❌") + " Sprint", CallbackData.SET_NS)
        );
        return new InlineKeyboardMarkup(List.of(row1));
    }

    public static InlineKeyboardMarkup reminderTimeInline(int currentMinutes) {
        List<InlineKeyboardRow> rows = new ArrayList<>();
        InlineKeyboardRow current = new InlineKeyboardRow();
        for (int minutes : REMINDER_MINUTE_OPTIONS) {
            String label = (minutes == currentMinutes ? "✅ " : "") + minutes + " min";
            current.add(button(label, CallbackData.reminderMinutes(minutes)));
            if (current.size() == 3) {
                rows.add(current);
                current = new InlineKeyboardRow();
            }
        }
        if (!current.isEmpty()) {
            rows.add(current);
        }
        return new InlineKeyboardMarkup(rows);
    }

    public static InlineKeyboardMarkup driversInline(List<DriverDto> drivers) {
        List<InlineKeyboardRow> rows = new ArrayList<>();
        for (DriverDto driver : drivers) {
            if (driver.driverNumber() == null) {
                continue;
            }
            String name = driver.nameAcronym() != null ? driver.nameAcronym()
                    : (driver.fullName() != null ? driver.fullName() : "#" + driver.driverNumber());
            String label = truncate("#" + driver.driverNumber() + " " + name, 30);
            rows.add(new InlineKeyboardRow(button(label, CallbackData.favoriteDriver(driver.driverNumber()))));
        }
        rows.add(new InlineKeyboardRow(button("Clear favorite", CallbackData.SET_FC)));
        return new InlineKeyboardMarkup(rows);
    }

    public static InlineKeyboardMarkup teamsInline(List<String> teams) {
        List<InlineKeyboardRow> rows = new ArrayList<>();
        for (int i = 0; i < teams.size(); i++) {
            rows.add(new InlineKeyboardRow(button(
                    truncate(teams.get(i), 40),
                    CallbackData.favoriteTeam(i))));
        }
        rows.add(new InlineKeyboardRow(button("Clear favorite", CallbackData.SET_FC)));
        return new InlineKeyboardMarkup(rows);
    }

    public static String meetingButtonLabel(MeetingDto meeting) {
        String country = meeting.countryName() != null ? meeting.countryName() : "Race";
        String circuit = meeting.circuitShortName() != null ? meeting.circuitShortName() : "";
        String base = circuit.isBlank() ? country : country + " · " + circuit;
        if (meeting.dateStart() != null && base.length() > 40) {
            base = country + " · " + SHORT_DATE.format(meeting.dateStart());
        }
        return truncate(base, BUTTON_MAX_LENGTH);
    }

    private static String uniqueMeetingLabel(MeetingDto meeting, Map<String, Long> existing) {
        String base = meetingButtonLabel(meeting);
        String label = truncate(base, BUTTON_MAX_LENGTH);
        if (!existing.containsKey(label)) {
            return label;
        }
        String withDate = meeting.dateStart() != null
                ? base + " · " + SHORT_DATE.format(meeting.dateStart())
                : base + " · #" + meeting.meetingKey();
        return truncate(withDate, BUTTON_MAX_LENGTH);
    }

    private static KeyboardRow backRow() {
        KeyboardRow backRow = new KeyboardRow();
        backRow.add(new KeyboardButton(BTN_BACK));
        return backRow;
    }

    private static ReplyKeyboardMarkup markup(List<KeyboardRow> rows) {
        return ReplyKeyboardMarkup.builder()
                .keyboard(rows)
                .resizeKeyboard(true)
                .isPersistent(false)
                .build();
    }

    private static InlineKeyboardButton button(String text, String callbackData) {
        return InlineKeyboardButton.builder()
                .text(truncate(text, BUTTON_MAX_LENGTH))
                .callbackData(callbackData)
                .build();
    }

    private static String truncate(String text, int max) {
        if (text == null) {
            return "";
        }
        if (text.length() <= max) {
            return text;
        }
        return text.substring(0, max - 1) + "…";
    }

    public record MeetingKeyboard(ReplyKeyboardMarkup markup, Map<String, Long> labelToMeetingKey) {
    }
}
