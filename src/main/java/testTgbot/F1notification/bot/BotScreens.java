package testTgbot.F1notification.bot;

import org.springframework.stereotype.Component;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardRow;
import testTgbot.F1notification.circuit.CircuitCatalog;
import testTgbot.F1notification.circuit.CircuitService;
import testTgbot.F1notification.openf1.OpenF1Client;
import testTgbot.F1notification.openf1.dto.DriverDto;
import testTgbot.F1notification.openf1.dto.MeetingDto;
import testTgbot.F1notification.openf1.dto.SessionDto;
import testTgbot.F1notification.user.DisplayOptions;
import testTgbot.F1notification.user.UserEntity;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static testTgbot.F1notification.bot.CallbackData.Action.*;
import static testTgbot.F1notification.bot.KeyboardFactory.*;
import static testTgbot.F1notification.bot.MessageTemplates.BACK;
import static testTgbot.F1notification.bot.MessageTemplates.RACE;
import static testTgbot.F1notification.bot.MessageTemplates.REMINDER;
import static testTgbot.F1notification.bot.MessageTemplates.RESULTS;
import static testTgbot.F1notification.bot.MessageTemplates.SCHEDULE;
import static testTgbot.F1notification.bot.MessageTemplates.SETTINGS;
import static testTgbot.F1notification.bot.MessageTemplates.YES;
import static testTgbot.F1notification.bot.MessageTemplates.card;

@Component
public class BotScreens {

    private static final Set<String> CLASSIFIED = Set.of("Race", "Qualifying", "Sprint", "Sprint Qualifying",
            "Sprint Shootout");

    private final UiText text;
    private final OpenF1Client openF1;
    private final RaceTables tables;
    private final RaceCards cards;
    private final CircuitService circuits;

    public BotScreens(UiText text, OpenF1Client openF1, RaceTables tables, RaceCards cards, CircuitService circuits) {
        this.text = text;
        this.openF1 = openF1;
        this.tables = tables;
        this.cards = cards;
        this.circuits = circuits;
    }

    public record Screen(String html, InlineKeyboardMarkup keyboard) { }

    public Screen render(CallbackData route, UserEntity user, Language language) {
        var options = DisplayOptions.from(user);
        var now = OffsetDateTime.now(ZoneOffset.UTC);
        return switch (route.action()) {
            case HOME -> home(language);
            case HELP -> screen(card(text.get(language, "help"), text.get(language, "help.body"), ""),
                    back(language, HOME));
            case NEXT -> next(options, language, now);
            case LIVE -> live(options, language, now);
            case LIST -> meetings(route.is(0, "r"), route.number(1), options, language, now.getYear());
            case MEETING -> meeting(route.arg(0), route.number(1), route.key(2), options, language, now);
            case CLASSIFY -> classification(route, options, language);
            case STANDINGS -> standings(route.is(0, "t"), route.is(1, "1"), options, language);
            case CIRCUITS -> circuitList(route.number(0), language);
            case CIRCUIT -> circuit(route.number(0), route.arg(1), route.number(2), language);
            default -> error(language, "error.action");
        };
    }

    Screen home(Language language) {
        return screen(card(text.get(language, "menu"), text.get(language, "settings.choose"), ""),
                row(button(RACE + " " + text.get(language, "next"), NEXT), button(text.get(language, "live"), LIVE)),
                row(button(SCHEDULE + " " + text.get(language, "schedule"), LIST, "s", 0),
                        button(RESULTS + " " + text.get(language, "results"), LIST, "r", 0)),
                row(button(MessageTemplates.STANDINGS + " " + text.get(language, "standings"), STANDINGS, "d", 0),
                        button(MessageTemplates.CIRCUIT + " " + text.get(language, "circuits"), CIRCUITS, 0)),
                row(button(SETTINGS + " " + text.get(language, "settings"), PREFS),
                        button(text.get(language, "help"), HELP)));
    }

    Screen error(Language language, String key) {
        return screen(card(text.get(language, "menu"), text.get(language, key), ""), back(language, HOME));
    }

    static Screen screen(String html, InlineKeyboardRow... rows) {
        return new Screen(html, markup(List.of(rows)));
    }

    private Screen next(DisplayOptions options, Language language, OffsetDateTime now) {
        var meeting = openF1.getNextRaceMeeting(now.getYear());
        if (meeting.isEmpty()) {
            return screen(card(text.get(language, "next"), text.get(language, "next.empty"), ""), back(language, HOME));
        }
        MeetingDto gp = meeting.get();
        return nextCard(gp, cards.weekend(gp, openF1.getSessionsByMeeting(gp.meetingKey()), options, language, now, true),
                language);
    }

    private Screen nextCard(MeetingDto gp, String html, Language language) {
        var actions = new InlineKeyboardRow();
        actions.add(button(REMINDER + " " + text.get(language, "reminders"), PREFS));
        if (gp.circuitKey() != null) {
            actions.add(button(MessageTemplates.CIRCUIT + " " + text.get(language, "circuit.info"), CIRCUIT, gp.circuitKey(), "n", 0));
        }
        return screen(html, actions,
                row(button(SCHEDULE + " " + text.get(language, "schedule.full"), LIST, "s", 0)),
                back(language, HOME));
    }

    private Screen live(DisplayOptions options, Language language, OffsetDateTime now) {
        var meeting = openF1.getLiveWeekendMeeting(now.getYear());
        if (meeting.isEmpty()) {
            var upcoming = openF1.getNextRaceMeeting(now.getYear());
            if (upcoming.isPresent()) {
                var gp = upcoming.get();
                return nextCard(gp, card(text.get(language, "live"), text.get(language, "live.none"), "")
                        + "\n\n" + cards.weekend(gp, openF1.getSessionsByMeeting(gp.meetingKey()), options, language, now, true), language);
            }
            return screen(card(text.get(language, "live"), text.get(language, "live.none"), ""), back(language, HOME));
        }
        var gp = meeting.get();
        return screen(cards.live(gp, openF1.getSessionsByMeeting(gp.meetingKey()), options, language, now),
                back(language, HOME));
    }

    private Screen meetings(boolean results, int requested, DisplayOptions options, Language language, int year) {
        var meetings = (results ? openF1.getFinishedRaceMeetings(year) : openF1.getRaceMeetings(year)).stream()
                .filter(gp -> gp.meetingKey() != null).toList();
        var page = page(meetings, requested);
        String mode = results ? "r" : "s";
        var rows = new ArrayList<InlineKeyboardRow>();
        for (MeetingDto meeting : page.items()) {
            String date = meeting.dateStart() == null ? "" : " · " + meeting.dateStart()
                    .atZoneSameInstant(options.zoneId()).format(java.time.format.DateTimeFormatter.ofPattern("dd.MM"));
            rows.add(row(button(cards.title(meeting) + date, MEETING, mode, page.index(), meeting.meetingKey())));
        }
        if (page.count() > 1) {
            rows.add(pager(page, language, text, index -> CallbackData.of(LIST, mode, index)));
        }
        rows.add(back(language, HOME));
        String body = meetings.isEmpty() ? text.get(language, results ? "results.empty" : "schedule.empty") : "";
        String title = (results ? RESULTS : SCHEDULE) + " " + text.get(language, results ? "results" : "schedule");
        return new Screen(card(title, body, ""), markup(rows));
    }

    private Screen meeting(String mode, int page, long meetingKey, DisplayOptions options,
                           Language language, OffsetDateTime now) {
        var found = openF1.getMeeting(meetingKey);
        if (found.isEmpty()) {
            return screen(card(text.get(language, "weekend"), text.get(language, "empty"), ""),
                    back(language, LIST, mode, page));
        }
        MeetingDto gp = found.get();
        List<SessionDto> sessions = openF1.getSessionsByMeeting(meetingKey);
        var available = sessions.stream().filter(session -> session.sessionName() != null
                        && CLASSIFIED.contains(session.sessionName()) && session.sessionKey() != null
                        && !Boolean.TRUE.equals(session.isCancelled()))
                .filter(session -> session.dateEnd() != null && !session.dateEnd().isAfter(now)).toList();
        var rows = new ArrayList<InlineKeyboardRow>();
        String html = cards.weekend(gp, sessions, options, language, now, false);
        SessionDto featured = "r".equals(mode)
                ? available.stream().filter(session -> "Race".equals(session.sessionName())).findFirst().orElse(null)
                : null;
        if (featured != null) {
            var results = openF1.getSessionResults(featured.sessionKey());
            var drivers = results.isEmpty() ? List.<DriverDto>of() : openF1.getDrivers(featured.sessionKey());
            html = tables.classification(gp, featured, results, drivers, options, language, false, false);
            if (results.size() > 10) {
                rows.add(row(button(text.get(language, "results.full"), CLASSIFY,
                        mode, page, meetingKey, featured.sessionKey(), 1)));
            }
        }
        for (SessionDto session : available) {
            if (session == featured) {
                continue;
            }
            rows.add(row(button(RaceCards.icon(session.sessionName()) + " " + text.session(language, session.sessionName(), false),
                    CLASSIFY, mode, page, meetingKey, session.sessionKey(), 0)));
        }
        rows.add(back(language, LIST, mode, page));
        return new Screen(html, markup(rows));
    }

    private Screen classification(CallbackData route, DisplayOptions options, Language language) {
        long meetingKey = route.key(2);
        long sessionKey = route.key(3);
        boolean full = route.is(4, "1");
        boolean broadcast = route.is(0, "b");
        var back = broadcast ? back(language, LIST, "r", 0)
                : back(language, MEETING, route.arg(0), route.arg(1), meetingKey);
        var meeting = meetingKey > 0 ? openF1.getMeeting(meetingKey).orElse(null) : null;
        var session = meetingKey > 0 ? openF1.getSessionsByMeeting(meetingKey).stream()
                .filter(s -> s.sessionKey() != null && s.sessionKey() == sessionKey).findFirst() : openF1.getSession(sessionKey);
        if (session.isEmpty()) {
            return screen(card(text.get(language, "results"), text.get(language, "results.empty"), ""), back);
        }
        var results = openF1.getSessionResults(sessionKey);
        var drivers = results.isEmpty() ? List.<DriverDto>of()
                : openF1.getDrivers(sessionKey);
        String html = tables.classification(meeting, session.get(), results, drivers, options, language, full, false);
        if (results.size() <= 10) {
            return screen(html, back);
        }
        String label = text.get(language, full ? "results.top" : "results.full");
        return screen(html, row(button(label, CLASSIFY, route.arg(0), route.arg(1), meetingKey, sessionKey, full ? 0 : 1)), back);
    }

    private Screen standings(boolean constructors, boolean full, DisplayOptions options, Language language) {
        var tabs = row(button((constructors ? "" : YES + " ") + text.get(language, "standings.drivers"),
                        STANDINGS, "d", 0),
                button((constructors ? YES + " " : "") + text.get(language, "standings.teams"), STANDINGS, "t", 0));
        var more = row(button(text.get(language, full ? "results.top" : "standings.show"),
                STANDINGS, constructors ? "t" : "d", full ? 0 : 1));
        return screen(tables.standings(constructors, full, options, language), tabs, more, back(language, HOME));
    }

    private Screen circuitList(int requested, Language language) {
        var page = page(circuits.getSeasonCircuits(), requested);
        var rows = new ArrayList<InlineKeyboardRow>();
        for (var circuit : page.items()) {
            rows.add(row(button(CountryFlags.from(circuit.country()) + " " + circuit.shortName(),
                    CIRCUIT, circuit.circuitKey(), "c", page.index())));
        }
        if (page.count() > 1) {
            rows.add(pager(page, language, text, index -> CallbackData.of(CIRCUITS, index)));
        }
        rows.add(back(language, HOME));
        return new Screen(card(text.get(language, "circuits"), page.items().isEmpty() ? text.get(language, "empty") : "",
                ""), markup(rows));
    }

    private Screen circuit(int key, String from, int page, Language language) {
        var summary = circuits.getSeasonCircuits().stream().filter(value -> value.circuitKey() == key).findFirst();
        var profile = CircuitCatalog.findByKey(key);
        var back = "n".equals(from) ? back(language, NEXT) : back(language, CIRCUITS, page);
        if (summary.isEmpty() && profile.isEmpty()) {
            return screen(card(text.get(language, "circuits"), text.get(language, "empty"), ""), back);
        }
        String name = summary.map(CircuitService.CircuitSummary::shortName)
                .orElseGet(() -> profile.map(p -> p.name()).orElse(""));
        String country = profile.map(p -> p.country()).orElseGet(() -> summary.orElseThrow().country());
        String location = profile.map(p -> p.location()).orElseGet(() -> summary.map(CircuitService.CircuitSummary::location).orElse("—"));
        String type = profile.map(p -> p.circuitType()).orElseGet(() -> summary.map(CircuitService.CircuitSummary::circuitType).orElse("—"));
        String body = field(language, "circuit.country", CountryFlags.displayName(country, language)) + "\n" + field(language, "circuit.location", location)
                + "\n" + field(language, "circuit.type", localizedCircuitType(language, type));
        if (profile.isPresent()) {
            var value = profile.get();
            body += "\n" + field(language, "circuit.length", value.lengthKm() > 0 ? value.lengthKm() + " km" : "—");
            body += "\n" + field(language, "circuit.year", value.yearBuilt() == null ? "—" : value.yearBuilt().toString());
            if (value.lapRecordTime() != null) {
                body += "\n\n" + field(language, "circuit.record", value.lapRecordTime()) + "\n"
                        + value.lapRecordDriver() + (value.lapRecordDate() == null ? "" : " · " + value.lapRecordDate());
            }
        }
        return screen(card(CountryFlags.from(country) + " " + name, body, ""), back);
    }

    private String localizedCircuitType(Language language, String type) {
        String normalized = type.toLowerCase(java.util.Locale.ROOT);
        if (normalized.contains("street")) {
            return text.get(language, "circuit.type.street");
        }
        if (normalized.contains("permanent")) {
            return text.get(language, "circuit.type.permanent");
        }
        return type;
    }

    private String field(Language language, String key, String value) {
        return text.get(language, key) + " · " + value;
    }

    private InlineKeyboardRow back(Language language, CallbackData.Action action, Object... values) {
        return row(button(BACK + " " + text.get(language, "back"), action, values));
    }
}
