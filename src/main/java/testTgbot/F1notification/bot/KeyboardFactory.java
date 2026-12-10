package testTgbot.F1notification.bot;

import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.ReplyKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardRow;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.KeyboardButton;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.KeyboardRow;

import java.util.List;
import java.util.function.IntFunction;

import static testTgbot.F1notification.bot.CallbackData.Action.NOOP;

public final class KeyboardFactory {

    public static final int PAGE_SIZE = 8;
    public static final List<Integer> REMINDER_MINUTE_OPTIONS = List.of(5, 10, 15, 30, 60, 120);

    private KeyboardFactory() {
    }

    public static ReplyKeyboardMarkup mainMenu() {
        return ReplyKeyboardMarkup.builder().keyboard(List.of(
                commands("/next", "/live"), commands("/schedule", "/results"),
                commands("/standings", "/circuits"), commands("/settings", "/help")))
                .resizeKeyboard(true).isPersistent(false).build();
    }

    public static InlineKeyboardButton button(String label, CallbackData.Action action, Object... args) {
        return button(label, CallbackData.of(action, args));
    }

    public static InlineKeyboardButton button(String label, CallbackData callback) {
        return InlineKeyboardButton.builder().text(RaceTables.cell(label, 48).stripTrailing())
                .callbackData(callback.encode()).build();
    }

    public static InlineKeyboardRow row(InlineKeyboardButton... buttons) {
        var row = new InlineKeyboardRow();
        row.addAll(List.of(buttons));
        return row;
    }

    public static InlineKeyboardMarkup markup(List<InlineKeyboardRow> rows) {
        return InlineKeyboardMarkup.builder().keyboard(rows).build();
    }

    static InlineKeyboardRow pager(Page<?> page, Language language, UiText text,
                                   IntFunction<CallbackData> target) {
        var result = new InlineKeyboardRow();
        if (page.index() > 0) {
            result.add(button("◀ " + text.get(language, "prev"), target.apply(page.index() - 1)));
        }
        result.add(button((page.index() + 1) + "/" + page.count(), NOOP));
        if (page.index() + 1 < page.count()) {
            result.add(button(text.get(language, "page.next") + " ▶", target.apply(page.index() + 1)));
        }
        return result;
    }

    static <T> Page<T> page(List<T> items, int requested) {
        int pages = Math.max(1, (items.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        int index = Math.min(pages - 1, Math.max(0, requested));
        int start = index * PAGE_SIZE;
        return new Page<>(items.subList(start, Math.min(start + PAGE_SIZE, items.size())), index, pages);
    }

    private static KeyboardRow commands(String... commands) {
        var row = new KeyboardRow();
        for (String command : commands) {
            row.add(new KeyboardButton(command));
        }
        return row;
    }

    record Page<T>(List<T> items, int index, int count) {
    }
}
