package testTgbot.F1notification.bot;

import org.telegram.telegrambots.meta.api.objects.replykeyboard.ReplyKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.KeyboardButton;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.KeyboardRow;

import testTgbot.F1notification.circuit.CircuitService.CircuitSummary;
import testTgbot.F1notification.openf1.dto.MeetingDto;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class KeyboardFactory {

    public static final String BTN_SCHEDULE = "Schedule";
    public static final String BTN_RESULTS = "Results";
    public static final String BTN_CIRCUITS = "Circuits";
    public static final String BTN_BACK = "⬅️ Back";

    private static final DateTimeFormatter SHORT_DATE = DateTimeFormatter.ofPattern("dd.MM");
    private static final int BUTTON_MAX_LENGTH = 64;

    private KeyboardFactory() {
    }

    public static ReplyKeyboardMarkup mainMenu() {
        KeyboardRow row1 = new KeyboardRow();
        row1.add(new KeyboardButton(BTN_SCHEDULE));
        row1.add(new KeyboardButton(BTN_RESULTS));

        KeyboardRow row2 = new KeyboardRow();
        row2.add(new KeyboardButton(BTN_CIRCUITS));

        return ReplyKeyboardMarkup.builder()
                .keyboard(List.of(row1, row2))
                .resizeKeyboard(true)
                .isPersistent(true)
                .build();
    }

    public static MeetingKeyboard meetingsMenu(List<MeetingDto> meetings) {
        Map<String, Long> labelToMeetingKey = new LinkedHashMap<>();
        List<KeyboardRow> rows = new ArrayList<>();

        rows.add(backRow());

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

        return new MeetingKeyboard(markup(rows), labelToMeetingKey);
    }

    public static CircuitKeyboard circuitsMenu(List<CircuitSummary> circuits) {
        Map<String, Integer> labelToCircuitKey = new LinkedHashMap<>();
        List<KeyboardRow> rows = new ArrayList<>();

        rows.add(backRow());

        for (CircuitSummary circuit : circuits) {
            String base = circuit.shortName();
            String label = truncate(base, BUTTON_MAX_LENGTH);
            if (labelToCircuitKey.containsKey(label)) {
                label = truncate(base + " · " + circuit.country(), BUTTON_MAX_LENGTH);
            }
            labelToCircuitKey.put(label, circuit.circuitKey());

            KeyboardRow row = new KeyboardRow();
            row.add(new KeyboardButton(label));
            rows.add(row);
        }

        return new CircuitKeyboard(markup(rows), labelToCircuitKey);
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
                .isPersistent(true)
                .build();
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

    public static String meetingButtonLabel(MeetingDto meeting) {
        String country = meeting.countryName() != null ? meeting.countryName() : "Race";
        String circuit = meeting.circuitShortName() != null ? meeting.circuitShortName() : "";
        if (circuit.isBlank()) {
            return country;
        }
        return country + " · " + circuit;
    }

    private static String truncate(String text, int max) {
        if (text.length() <= max) {
            return text;
        }
        return text.substring(0, max - 1) + "…";
    }

    public record MeetingKeyboard(ReplyKeyboardMarkup markup, Map<String, Long> labelToMeetingKey) {
    }

    public record CircuitKeyboard(ReplyKeyboardMarkup markup, Map<String, Integer> labelToCircuitKey) {
    }
}
