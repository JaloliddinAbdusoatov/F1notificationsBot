package testTgbot.F1notification.bot;

import org.springframework.stereotype.Component;
import testTgbot.F1notification.openf1.dto.MeetingDto;
import testTgbot.F1notification.openf1.dto.SessionDto;
import testTgbot.F1notification.user.DisplayOptions;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static testTgbot.F1notification.bot.MessageTemplates.*;

@Component
public class RaceCards {

    private static final Set<String> WEEKEND = Set.of("Practice 1", "Practice 2", "Practice 3",
            "Sprint Qualifying", "Sprint Shootout", "Sprint", "Qualifying", "Race");

    private final UiText text;

    public RaceCards(UiText text) {
        this.text = text;
    }

    public String weekend(MeetingDto meeting, List<SessionDto> all, DisplayOptions options,
                          Language language, OffsetDateTime now, boolean next) {
        String title = title(meeting);
        List<SessionDto> sessions = sessions(all);
        String circuit = meeting.circuitShortName() == null ? "" : RaceTables.oneLine(meeting.circuitShortName());
        if (sessions.isEmpty()) {
            return card(title, circuit + "\n" + text.get(language, "empty"), options.zoneId().getId());
        }

        String footer = options.zoneId().getId();
        if (next) {
            var upcoming = sessions.stream().filter(s -> !Boolean.TRUE.equals(s.isCancelled()))
                    .filter(s -> s.dateStart().isAfter(now)).findFirst();
            if (upcoming.isPresent()) {
                footer += "\n" + LOADING + " " + text.get(language, "weekend.next",
                        countdown(now, upcoming.get().dateStart(), language));
            }
        }
        return table(title, circuit, sessions.stream().map(s -> row(s, options, language))
                .collect(Collectors.joining("\n")), footer);
    }

    public String live(MeetingDto meeting, List<SessionDto> all, DisplayOptions options,
                       Language language, OffsetDateTime now) {
        List<SessionDto> sessions = sessions(all);
        var today = now.atZoneSameInstant(options.zoneId()).toLocalDate();
        String todayRows = sessions.stream()
                .filter(s -> s.dateStart().atZoneSameInstant(options.zoneId()).toLocalDate().equals(today))
                .map(s -> liveRow(s, options, language, now)).collect(Collectors.joining("\n"));
        String weekendRows = sessions.stream().map(s -> liveRow(s, options, language, now))
                .collect(Collectors.joining("\n"));
        return card(title(meeting),
                text.get(language, "live.today") + "\n"
                        + (todayRows.isBlank() ? text.get(language, "live.today.empty") : todayRows)
                        + "\n\n" + text.get(language, "live.weekend") + "\n"
                        + (weekendRows.isBlank() ? text.get(language, "empty") : weekendRows), options.zoneId().getId());
    }

    public String title(MeetingDto meeting) {
        return CountryFlags.from(meeting.countryName()) + " " + RaceTables.gp(meeting);
    }

    public String countdown(OffsetDateTime now, OffsetDateTime start, Language language) {
        Duration wait = Duration.between(now, start);
        if (wait.isNegative() || wait.toMinutes() == 0) {
            return text.get(language, "time.now");
        }
        if (wait.toDays() > 0) {
            return text.get(language, "time.days", wait.toDays(), wait.toHoursPart(), wait.toMinutesPart());
        }
        if (wait.toHours() > 0) {
            return text.get(language, "time.hours", wait.toHours(), wait.toMinutesPart());
        }
        return text.get(language, "time.minutes", wait.toMinutes());
    }

    public String localTime(OffsetDateTime start, DisplayOptions options, Language language) {
        return DateTimeFormatter.ofPattern("EEE dd.MM HH:mm", language.locale())
                .format(start.atZoneSameInstant(options.zoneId()));
    }

    public static String icon(String session) {
        if (session == null) { return RACE; }
        return switch (session) {
            case "Qualifying", "Sprint Qualifying", "Sprint Shootout" -> QUALIFYING;
            case "Sprint" -> SPRINT;
            default -> RACE;
        };
    }

    private static List<SessionDto> sessions(List<SessionDto> all) {
        return all.stream().filter(s -> s.sessionName() != null && WEEKEND.contains(s.sessionName()))
                .filter(s -> s.dateStart() != null).sorted(Comparator.comparing(SessionDto::dateStart)).toList();
    }

    private String row(SessionDto session, DisplayOptions options, Language language) {
        return RaceTables.cell(text.session(language, session.sessionName(), true), 14) + " "
                + localTime(session.dateStart(), options, language)
                + (Boolean.TRUE.equals(session.isCancelled()) ? " " + NO : "");
    }

    private String liveRow(SessionDto session, DisplayOptions options, Language language, OffsetDateTime now) {
        String status = Boolean.TRUE.equals(session.isCancelled()) ? "cancelled"
                : session.dateEnd() != null && !session.dateEnd().isAfter(now) ? "done"
                : !session.dateStart().isAfter(now) ? "live" : "upcoming";
        return text.session(language, session.sessionName(), true) + " · "
                + localTime(session.dateStart(), options, language) + " · " + text.get(language, "status." + status);
    }
}
