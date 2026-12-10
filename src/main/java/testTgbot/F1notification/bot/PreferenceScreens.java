package testTgbot.F1notification.bot;

import org.springframework.stereotype.Component;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardRow;
import testTgbot.F1notification.bot.BotScreens.Screen;
import testTgbot.F1notification.openf1.RaceInfoService;
import testTgbot.F1notification.user.TimezoneCatalog;
import testTgbot.F1notification.user.TimezoneCatalog.TimezoneOption;
import testTgbot.F1notification.user.UserEntity;
import testTgbot.F1notification.user.UserRegistrationService;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.function.Function;

import static testTgbot.F1notification.bot.CallbackData.Action.*;
import static testTgbot.F1notification.bot.KeyboardFactory.*;
import static testTgbot.F1notification.bot.MessageTemplates.*;

@Component
public class PreferenceScreens {

    static final String SUGGESTED_ZONE = "Asia/Tashkent";

    private final UiText text;
    private final UserRegistrationService users;
    private final RaceInfoService races;

    public PreferenceScreens(UiText text, UserRegistrationService users, RaceInfoService races) {
        this.text = text;
        this.users = users;
        this.races = races;
    }

    Screen render(CallbackData route, UserEntity user, Language language) {
        long chat = user.getChatId();
        return switch (route.action()) {
            case LANGUAGES -> languages(language, route.arg(0));
            case SAVE_LANGUAGE -> {
                if (!Language.supports(route.arg(0))) {
                    throw new IllegalArgumentException("Unsupported language");
                }
                Language selected = Language.from(route.arg(0));
                users.setLanguage(chat, selected.code());
                yield route.is(1, "o") ? regions(user, selected, "o")
                        : settings(users.requireUser(chat), selected, "");
            }
            case PREFS -> settings(user, language, "");
            case TOGGLE, MUTE -> {
                var type = ReminderType.fromCode(route.arg(0));
                type.set(users, chat, route.action() != MUTE && !type.enabled(user));
                yield settings(users.requireUser(chat), language,
                        route.action() == MUTE ? text.get(language, "reminder.muted") : "");
            }
            case REGION -> regions(user, language, route.arg(0));
            case ZONE -> zones(user, language, route.arg(0), route.number(1), route.arg(2));
            case SAVE_ZONE -> {
                String selected = route.is(0, "suggested") ? SUGGESTED_ZONE : TimezoneCatalog.byId(route.number(0))
                        .map(TimezoneOption::zoneId).orElseThrow(() -> new IllegalArgumentException("Unknown timezone"));
                users.setTimezone(chat, selected);
                yield settings(users.requireUser(chat), language, "");
            }
            case REMINDER_TIME -> reminderTime(user, language);
            case SAVE_TIME -> {
                int minutes = route.number(0);
                if (!REMINDER_MINUTE_OPTIONS.contains(minutes)) {
                    throw new IllegalArgumentException("Unsupported reminder time");
                }
                users.setReminderMinutesBefore(chat, minutes);
                yield settings(users.requireUser(chat), language, "");
            }
            case FAVORITES -> favorites(user, language, route.is(0, "t"), route.number(1));
            case SAVE_DRIVER -> {
                int number = route.number(0);
                if (races.listDriversForFavorites().stream().noneMatch(driver -> driver.driverNumber() == number)) {
                    yield settings(user, language, text.get(language, "settings.stale"));
                }
                users.setFavoriteDriver(chat, number);
                yield settings(users.requireUser(chat), language, "");
            }
            case SAVE_TEAM -> {
                var team = races.listTeamsForFavorites().stream().filter(name -> teamKey(name).equals(route.arg(0))).findFirst();
                if (team.isEmpty()) {
                    yield settings(user, language, text.get(language, "settings.stale"));
                }
                users.setFavoriteTeam(chat, team.get());
                yield settings(users.requireUser(chat), language, "");
            }
            case CLEAR -> {
                users.clearFavorites(chat);
                yield settings(users.requireUser(chat), language, "");
            }
            default -> throw new IllegalArgumentException("Unsupported preference action");
        };
    }

    private Screen languages(Language language, String flow) {
        var rows = new ArrayList<InlineKeyboardRow>();
        for (Language choice : Language.values()) {
            rows.add(row(button(text.get(language, "lang." + choice.code()), SAVE_LANGUAGE, choice.code(), flow)));
        }
        boolean onboarding = "o".equals(flow);
        rows.add(back(language, onboarding ? HOME : PREFS));
        String body = text.get(language, onboarding ? "welcome" : "language.body");
        return new Screen(card(text.get(language, "language"), body, ""), markup(rows));
    }

    private Screen settings(UserEntity user, Language language, String status) {
        String driver = user.getFavoriteDriverNumber() == null ? text.get(language, "settings.none")
                : "#" + user.getFavoriteDriverNumber();
        String team = user.getFavoriteTeam() == null ? text.get(language, "settings.none") : user.getFavoriteTeam();
        String body = field(language, "timezone", user.getTimezone())
                + "\n" + field(language, "settings.reminder", text.get(language, "settings.minutes",
                        user.getReminderMinutesBefore()))
                + "\n" + field(language, "settings.favorite.driver", driver)
                + "\n" + field(language, "settings.favorite.team", team);

        var toggles = new InlineKeyboardRow();
        for (var type : ReminderType.values()) {
            toggles.add(button((type.enabled(user) ? YES : NO) + " "
                    + text.get(language, "session." + type.code()), TOGGLE, type.code()));
        }
        var rows = new ArrayList<InlineKeyboardRow>();
        rows.add(toggles);
        rows.add(row(button(text.get(language, "timezone"), REGION, "s"),
                button(text.get(language, "settings.reminder"), REMINDER_TIME)));
        rows.add(row(button(text.get(language, "settings.favorite.driver"), FAVORITES, "d", 0),
                button(text.get(language, "settings.favorite.team"), FAVORITES, "t", 0)));
        rows.add(row(button(text.get(language, "language"), LANGUAGES, "s"),
                button(text.get(language, "settings.clear"), CLEAR)));
        rows.add(back(language, HOME));
        return new Screen(card(SETTINGS + " " + text.get(language, "settings"), body, status), markup(rows));
    }

    private Screen regions(UserEntity user, Language language, String flow) {
        var rows = grid(TimezoneCatalog.REGIONS, region -> button(text.get(language, "timezone." + region.code()),
                ZONE, region.code(), 0, flow));
        rows.add(0, row(button(text.get(language, "timezone.suggest") + " · " + SUGGESTED_ZONE,
                SAVE_ZONE, "suggested", flow)));
        rows.add("o".equals(flow) ? back(language, LANGUAGES, "o") : back(language, PREFS));
        return new Screen(card(text.get(language, "timezone"), text.get(language, "timezone.choose"),
                text.get(language, "timezone.current", user.getTimezone())), markup(rows));
    }

    private Screen zones(UserEntity user, Language language, String region, int requested, String flow) {
        var page = page(TimezoneCatalog.byRegion(region), requested);
        var rows = grid(page.items(), option -> button((option.zoneId().equals(user.getTimezone()) ? YES + " " : "")
                + CountryFlags.displayName(option.country(), language)
                + (option.city().isBlank() ? "" : " · " + option.city()), SAVE_ZONE, option.id(), flow));
        if (page.count() > 1) {
            rows.add(pager(page, language, text, index -> CallbackData.of(ZONE, region, index, flow)));
        }
        rows.add(back(language, REGION, flow));
        String title = text.get(language, "timezone." + region);
        return new Screen(card(title, "", text.get(language, "timezone.current", user.getTimezone())), markup(rows));
    }

    private Screen reminderTime(UserEntity user, Language language) {
        var chips = new InlineKeyboardRow();
        for (int minutes : REMINDER_MINUTE_OPTIONS) {
            chips.add(button((minutes == user.getReminderMinutesBefore() ? YES : "") + minutes, SAVE_TIME, minutes));
        }
        return BotScreens.screen(card(REMINDER + " " + text.get(language, "settings.reminder"),
                text.get(language, "settings.minutes", user.getReminderMinutesBefore()), ""), chips, back(language, PREFS));
    }

    private Screen favorites(UserEntity user, Language language, boolean teams, int requested) {
        String group = teams ? "t" : "d";
        if (teams) {
            var page = page(races.listTeamsForFavorites(), requested);
            return favoritesPage(language, group, page, team -> button(
                    (team.equals(user.getFavoriteTeam()) ? FAVORITE + " " : "") + team, SAVE_TEAM, teamKey(team)));
        }
        var page = page(races.listDriversForFavorites(), requested);
        return favoritesPage(language, group, page, driver -> {
            String name = driver.fullName() == null ? "#" + driver.driverNumber() : driver.fullName();
            return button((driver.driverNumber().equals(user.getFavoriteDriverNumber()) ? FAVORITE + " " : "")
                    + name, SAVE_DRIVER, driver.driverNumber());
        });
    }

    private <T> Screen favoritesPage(Language language, String group, Page<T> page,
                                     Function<T, InlineKeyboardButton> label) {
        var rows = grid(page.items(), label);
        if (page.count() > 1) {
            rows.add(pager(page, language, text, index -> CallbackData.of(FAVORITES, group, index)));
        }
        rows.add(row(button(text.get(language, "settings.clear"), CLEAR)));
        rows.add(back(language, PREFS));
        String title = text.get(language, "t".equals(group) ? "settings.favorite.team" : "settings.favorite.driver");
        return new Screen(card(FAVORITE + " " + title, page.items().isEmpty() ? text.get(language, "empty") : "", ""),
                markup(rows));
    }

    private static <T> List<InlineKeyboardRow> grid(List<T> items, Function<T, InlineKeyboardButton> label) {
        List<InlineKeyboardRow> rows = new ArrayList<>();
        for (int index = 0; index < items.size(); index += 2) {
            var row = row(label.apply(items.get(index)));
            if (index + 1 < items.size()) {
                row.add(label.apply(items.get(index + 1)));
            }
            rows.add(row);
        }
        return rows;
    }

    private static String teamKey(String name) {
        try {
            byte[] bytes = MessageDigest.getInstance("SHA-256").digest(name.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(bytes, 0, 12);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private String field(Language language, String key, String value) {
        return text.get(language, key) + " · " + value;
    }

    private InlineKeyboardRow back(Language language, CallbackData.Action action, Object... arguments) {
        return row(button(BACK + " " + text.get(language, "back"), action, arguments));
    }
}
