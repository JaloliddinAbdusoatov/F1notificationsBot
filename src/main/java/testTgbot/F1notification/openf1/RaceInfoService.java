package testTgbot.F1notification.openf1;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import testTgbot.F1notification.openf1.dto.ChampionshipDriverDto;
import testTgbot.F1notification.openf1.dto.ChampionshipTeamDto;
import testTgbot.F1notification.openf1.dto.DriverDto;
import testTgbot.F1notification.openf1.dto.MeetingDto;
import testTgbot.F1notification.openf1.dto.SessionDto;
import testTgbot.F1notification.openf1.dto.SessionResultDto;
import testTgbot.F1notification.user.DisplayOptions;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
public class RaceInfoService {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final DateTimeFormatter DATE_TIME_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");
    private static final List<String> WEEKEND_SESSION_ORDER = List.of(
            "Practice 1", "Practice 2", "Practice 3",
            "Sprint Qualifying", "Sprint",
            "Qualifying", "Race"
    );

    private final OpenF1Client openF1Client;

    public RaceInfoService(OpenF1Client openF1Client) {
        this.openF1Client = openF1Client;
    }

    public List<MeetingDto> getCurrentSeasonMeetings() {
        return openF1Client.getRaceMeetings(currentYear());
    }

    public List<MeetingDto> getFinishedMeetings() {
        return openF1Client.getFinishedRaceMeetings(currentYear());
    }

    public String buildScheduleMessage(List<MeetingDto> meetings, DisplayOptions opts) {
        if (meetings.isEmpty()) {
            return "📅 Season schedule not found. Please try again later.";
        }

        StringBuilder sb = new StringBuilder("📅 ").append(currentYear())
                .append(" season schedule\n\n")
                .append("Country · Circuit · Date\n")
                .append("Select a race from the menu below 👇\n\n");

        int i = 1;
        for (MeetingDto m : meetings) {
            sb.append(i++).append(". ")
                    .append(safe(m.countryName(), "Unknown"))
                    .append(" · ")
                    .append(safe(m.circuitShortName(), "—"))
                    .append(" · ")
                    .append(formatDate(m.dateStart(), opts.zoneId()))
                    .append("\n");
        }
        return sb.toString().trim();
    }

    public String buildResultsListMessage(List<MeetingDto> meetings, DisplayOptions opts) {
        if (meetings.isEmpty()) {
            return "🏆 No finished race results yet.";
        }

        StringBuilder sb = new StringBuilder("🏆 Finished races\n\n")
                .append("Select a race from the menu below for results 👇\n\n");

        int i = 1;
        for (MeetingDto m : meetings) {
            sb.append(i++).append(". ")
                    .append(safe(m.countryName(), "Unknown"))
                    .append(" · ")
                    .append(safe(m.circuitShortName(), "—"))
                    .append(" · ")
                    .append(formatDate(m.dateStart(), opts.zoneId()))
                    .append("\n");
        }
        return sb.toString().trim();
    }

    public String buildMeetingDetailMessage(long meetingKey, boolean resultsOnly, DisplayOptions opts) {
        Optional<MeetingDto> meetingOpt = openF1Client.getMeeting(meetingKey);
        if (meetingOpt.isEmpty()) {
            return "⚠️ Race not found.";
        }
        MeetingDto meeting = meetingOpt.get();
        String title = meetingTitle(meeting);

        Optional<SessionDto> raceOpt = openF1Client.getRaceSession(meetingKey);
        if (raceOpt.isEmpty()) {
            return "🏁 " + title + "\n\nNo Race session found for this weekend.";
        }

        SessionDto race = raceOpt.get();
        boolean finished = race.dateEnd() != null && race.dateEnd().isBefore(OffsetDateTime.now());

        if (resultsOnly || finished) {
            return buildResultsForSession(title, race, "Race", opts);
        }
        return buildUpcomingWeekendSchedule(title, meetingKey, opts);
    }

    public String buildQualifyingResultsMessage(long meetingKey, DisplayOptions opts) {
        Optional<MeetingDto> meetingOpt = openF1Client.getMeeting(meetingKey);
        if (meetingOpt.isEmpty()) {
            return "⚠️ Race not found.";
        }
        String title = meetingTitle(meetingOpt.get());
        Optional<SessionDto> quali = openF1Client.getQualifyingSession(meetingKey);
        if (quali.isEmpty()) {
            return "⏱ " + title + "\n\nQualifying session not found.";
        }
        return buildResultsForSession(title, quali.get(), "Qualifying", opts);
    }

    public String buildNextRaceMessage(DisplayOptions opts) {
        Optional<MeetingDto> next = openF1Client.getNextRaceMeeting(currentYear());
        if (next.isEmpty()) {
            return "🏁 No upcoming race found for this season.";
        }
        MeetingDto meeting = next.get();
        String title = meetingTitle(meeting);
        Optional<SessionDto> race = openF1Client.getRaceSession(meeting.meetingKey());

        StringBuilder sb = new StringBuilder("⏭ Next race\n\n")
                .append("🏁 ").append(title).append("\n");

        if (meeting.dateStart() != null) {
            sb.append("🗓 Weekend start: ").append(formatDateTime(meeting.dateStart(), opts.zoneId())).append("\n");
        }
        race.ifPresent(r -> {
            sb.append("🏎 Race start: ").append(formatDateTime(r.dateStart(), opts.zoneId())).append("\n");
            if (r.dateStart() != null) {
                sb.append("⏳ ").append(countdown(r.dateStart())).append("\n");
            }
        });

        sb.append("\n").append(buildUpcomingWeekendSchedule(title, meeting.meetingKey(), opts)
                .replaceFirst("^🏁 .*\\n", ""));
        return sb.toString().trim();
    }

    public String buildLiveWeekendMessage(DisplayOptions opts) {
        Optional<MeetingDto> live = openF1Client.getLiveWeekendMeeting(currentYear());
        if (live.isEmpty()) {
            Optional<MeetingDto> next = openF1Client.getNextRaceMeeting(currentYear());
            if (next.isEmpty()) {
                return "📡 No live weekend right now, and no upcoming race found.";
            }
            return "📡 No live GP weekend right now.\n\n" + buildNextRaceMessage(opts);
        }

        MeetingDto meeting = live.get();
        String title = meetingTitle(meeting);
        OffsetDateTime now = OffsetDateTime.now();
        List<SessionDto> sessions = openF1Client.getSessionsByMeeting(meeting.meetingKey()).stream()
                .filter(s -> s.sessionName() != null && WEEKEND_SESSION_ORDER.contains(s.sessionName()))
                .sorted(Comparator.comparing(SessionDto::dateStart, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();

        StringBuilder sb = new StringBuilder("📡 Live weekend\n\n🏁 ").append(title).append("\n\n");

        List<SessionDto> today = sessions.stream()
                .filter(s -> s.dateStart() != null)
                .filter(s -> s.dateStart().atZoneSameInstant(opts.zoneId()).toLocalDate()
                        .equals(now.atZoneSameInstant(opts.zoneId()).toLocalDate()))
                .toList();

        sb.append("📅 Today (").append(opts.zoneId()).append("):\n");
        if (today.isEmpty()) {
            sb.append("• No sessions scheduled for today\n");
        } else {
            for (SessionDto s : today) {
                sb.append(sessionStatusLine(s, now, opts.zoneId()));
            }
        }

        sb.append("\nFull weekend:\n");
        for (SessionDto s : sessions) {
            sb.append(sessionStatusLine(s, now, opts.zoneId()));
        }
        return sb.toString().trim();
    }

    public String buildStandingsMessage(DisplayOptions opts) {
        List<ChampionshipDriverDto> drivers = openF1Client.getChampionshipDriversLatest();
        List<ChampionshipTeamDto> teams = openF1Client.getChampionshipTeamsLatest();
        Map<Integer, DriverDto> driverMap = openF1Client.getLatestDrivers().stream()
                .filter(d -> d.driverNumber() != null)
                .collect(Collectors.toMap(DriverDto::driverNumber, d -> d, (a, b) -> a));

        if (drivers.isEmpty() && teams.isEmpty()) {
            return "📊 Championship standings are not available yet.";
        }

        StringBuilder sb = new StringBuilder("📊 Championship standings\n");

        if (!drivers.isEmpty()) {
            sb.append("\n👤 Drivers\n");
            drivers.stream()
                    .sorted(Comparator.comparing(d -> d.positionCurrent() == null ? 999 : d.positionCurrent()))
                    .forEach(d -> {
                        DriverDto info = driverMap.get(d.driverNumber());
                        String name = info != null ? resolveDriverName(info, d.driverNumber()) : "Driver #" + d.driverNumber();
                        boolean fav = Objects.equals(opts.favoriteDriverNumber(), d.driverNumber());
                        sb.append(d.positionCurrent()).append(". ")
                                .append(fav ? "⭐ " : "")
                                .append(name)
                                .append(" — ")
                                .append(formatPoints(d.pointsCurrent()))
                                .append(" pts\n");
                    });
        }

        if (!teams.isEmpty()) {
            sb.append("\n🛠 Constructors\n");
            teams.stream()
                    .sorted(Comparator.comparing(t -> t.positionCurrent() == null ? 999 : t.positionCurrent()))
                    .forEach(t -> {
                        boolean fav = opts.favoriteTeam() != null
                                && opts.favoriteTeam().equalsIgnoreCase(t.teamName());
                        sb.append(t.positionCurrent()).append(". ")
                                .append(fav ? "⭐ " : "")
                                .append(safe(t.teamName(), "Team"))
                                .append(" — ")
                                .append(formatPoints(t.pointsCurrent()))
                                .append(" pts\n");
                    });
        }

        return sb.toString().trim();
    }

    public String buildReminderMessage(SessionDto session, MeetingDto meeting, DisplayOptions opts) {
        String title = meeting != null ? meetingTitle(meeting) : "F1 weekend";
        return "🔔 Reminder\n\n"
                + "🏁 " + title + "\n"
                + "⏱ " + session.sessionName() + " starts at "
                + formatDateTime(session.dateStart(), opts.zoneId()) + "\n"
                + "⏳ " + countdown(session.dateStart());
    }

    public String buildSessionResultsBroadcast(SessionDto session, MeetingDto meeting, DisplayOptions opts,
                                               List<SessionResultDto> results, List<DriverDto> drivers) {
        String title = meeting != null ? meetingTitle(meeting) : "F1 weekend";
        String kind = session.sessionName() != null ? session.sessionName() : "Session";
        return "📢 " + kind + " results are in!\n\n"
                + buildResultsForSession(title, session, kind, opts, results, drivers);
    }

    public List<DriverDto> listDriversForFavorites() {
        return openF1Client.getLatestDrivers().stream()
                .filter(d -> d.driverNumber() != null)
                .sorted(Comparator.comparing(d -> safe(d.fullName(), ""), String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    public List<String> listTeamsForFavorites() {
        return openF1Client.getLatestDrivers().stream()
                .map(DriverDto::teamName)
                .filter(Objects::nonNull)
                .filter(t -> !t.isBlank())
                .collect(Collectors.toCollection(LinkedHashSet::new))
                .stream()
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .toList();
    }

    public Optional<MeetingDto> getMeeting(long meetingKey) {
        return openF1Client.getMeeting(meetingKey);
    }

    public boolean isRaceFinished(long meetingKey) {
        return openF1Client.isRaceFinished(meetingKey);
    }

    private String buildUpcomingWeekendSchedule(String title, long meetingKey, DisplayOptions opts) {
        List<SessionDto> sessions = openF1Client.getSessionsByMeeting(meetingKey).stream()
                .filter(s -> s.sessionName() != null && WEEKEND_SESSION_ORDER.contains(s.sessionName()))
                .sorted(Comparator.comparing(SessionDto::dateStart, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();

        if (sessions.isEmpty()) {
            return "🏁 " + title + "\n\nSession times have not been published yet.";
        }

        StringBuilder sb = new StringBuilder("🏁 ").append(title).append("\n")
                .append("🗓 Weekend schedule (").append(opts.zoneId()).append("):\n\n");

        for (SessionDto s : sessions) {
            String cancelled = Boolean.TRUE.equals(s.isCancelled()) ? " ❌ cancelled" : "";
            sb.append("• ").append(s.sessionName())
                    .append(": ")
                    .append(formatDateTime(s.dateStart(), opts.zoneId()))
                    .append(cancelled)
                    .append("\n");
        }
        return sb.toString().trim();
    }

    private String buildResultsForSession(String title, SessionDto session, String label, DisplayOptions opts) {
        List<SessionResultDto> results = openF1Client.getSessionResults(session.sessionKey());
        List<DriverDto> drivers = results.isEmpty() ? List.of() : openF1Client.getDrivers(session.sessionKey());
        return buildResultsForSession(title, session, label, opts, results, drivers);
    }

    private String buildResultsForSession(String title, SessionDto session, String label, DisplayOptions opts,
                                          List<SessionResultDto> results, List<DriverDto> drivers) {
        String dateLine = "🗓 " + label + " date: " + formatDate(session.dateStart(), opts.zoneId()) + "\n\n";

        if (results.isEmpty()) {
            return "🏆 " + title + " — " + label + "\n" + dateLine + "Results have not been published yet.";
        }

        Map<Integer, DriverDto> driversByNumber = drivers.stream()
                .filter(d -> d.driverNumber() != null)
                .collect(Collectors.toMap(DriverDto::driverNumber, d -> d, (a, b) -> a));

        List<SessionResultDto> classified = results.stream()
                .filter(r -> r.position() != null)
                .sorted(Comparator.comparing(SessionResultDto::position))
                .toList();

        List<SessionResultDto> unclassified = results.stream()
                .filter(r -> r.position() == null)
                .toList();

        StringBuilder sb = new StringBuilder("🏆 ").append(title).append(" — ").append(label).append("\n")
                .append(dateLine);

        for (SessionResultDto r : classified) {
            appendResultLine(sb, r, driversByNumber, opts);
        }
        for (SessionResultDto r : unclassified) {
            appendResultLine(sb, r, driversByNumber, opts);
        }

        return sb.toString().trim();
    }

    private void appendResultLine(StringBuilder sb, SessionResultDto r,
                                  Map<Integer, DriverDto> driversByNumber, DisplayOptions opts) {
        DriverDto driver = driversByNumber.get(r.driverNumber());
        String name = resolveDriverName(driver, r.driverNumber());
        String pos = r.position() != null ? r.position() + "." : "—";
        String time = formatResultTime(r);

        boolean favDriver = Objects.equals(opts.favoriteDriverNumber(), r.driverNumber());
        boolean favTeam = driver != null && opts.favoriteTeam() != null
                && opts.favoriteTeam().equalsIgnoreCase(driver.teamName());
        String star = (favDriver || favTeam) ? "⭐ " : "";

        sb.append(pos).append(" ").append(star).append(name).append(" — ").append(time).append("\n");
    }

    private String sessionStatusLine(SessionDto s, OffsetDateTime now, ZoneId zoneId) {
        String status;
        if (Boolean.TRUE.equals(s.isCancelled())) {
            status = "cancelled";
        } else if (s.dateEnd() != null && s.dateEnd().isBefore(now)) {
            status = "done";
        } else if (s.dateStart() != null && !s.dateStart().isAfter(now)
                && (s.dateEnd() == null || !s.dateEnd().isBefore(now))) {
            status = "LIVE";
        } else {
            status = "upcoming";
        }
        return "• " + s.sessionName() + " [" + status + "]: "
                + formatDateTime(s.dateStart(), zoneId) + "\n";
    }

    private String formatResultTime(SessionResultDto r) {
        if (Boolean.TRUE.equals(r.dsq())) {
            return "DSQ";
        }
        if (Boolean.TRUE.equals(r.dnf())) {
            return "DNF";
        }
        if (Boolean.TRUE.equals(r.dns())) {
            return "DNS";
        }

        JsonNode gap = r.gapToLeader();
        if (gap != null && !gap.isNull()) {
            if (gap.isTextual()) {
                return gap.asText();
            }
            if (gap.isNumber() && r.position() != null && r.position() > 1) {
                return String.format(Locale.US, "+%.3fs", gap.asDouble());
            }
        }

        JsonNode duration = r.duration();
        if (duration != null && duration.isNumber()) {
            return formatSeconds(duration.asDouble());
        }
        return "—";
    }

    private String formatSeconds(double totalSeconds) {
        int hours = (int) (totalSeconds / 3600);
        int minutes = (int) ((totalSeconds % 3600) / 60);
        double seconds = totalSeconds % 60;
        if (hours > 0) {
            return String.format(Locale.US, "%d:%02d:%06.3f", hours, minutes, seconds);
        }
        return String.format(Locale.US, "%d:%06.3f", minutes, seconds);
    }

    private String resolveDriverName(DriverDto driver, Integer driverNumber) {
        if (driver != null && driver.fullName() != null && !driver.fullName().isBlank()) {
            return driver.fullName();
        }
        if (driver != null && driver.nameAcronym() != null && !driver.nameAcronym().isBlank()) {
            return driver.nameAcronym();
        }
        return "Driver #" + (driverNumber != null ? driverNumber : "?");
    }

    private String meetingTitle(MeetingDto meeting) {
        return safe(meeting.countryName(), "Race")
                + (meeting.circuitShortName() != null ? " — " + meeting.circuitShortName() : "");
    }

    private String countdown(OffsetDateTime start) {
        if (start == null) {
            return "time unknown";
        }
        Duration d = Duration.between(OffsetDateTime.now(), start);
        if (d.isNegative()) {
            return "already started / finished";
        }
        long days = d.toDays();
        long hours = d.toHoursPart();
        long minutes = d.toMinutesPart();
        if (days > 0) {
            return days + "d " + hours + "h " + minutes + "m remaining";
        }
        if (hours > 0) {
            return hours + "h " + minutes + "m remaining";
        }
        return minutes + "m remaining";
    }

    private String formatPoints(Double points) {
        if (points == null) {
            return "0";
        }
        if (points == Math.rint(points)) {
            return String.valueOf(points.intValue());
        }
        return String.format(Locale.US, "%.1f", points);
    }

    private String formatDate(OffsetDateTime dateTime, ZoneId zoneId) {
        if (dateTime == null) {
            return "date unknown";
        }
        return DATE_FORMAT.format(dateTime.atZoneSameInstant(zoneId));
    }

    private String formatDateTime(OffsetDateTime dateTime, ZoneId zoneId) {
        if (dateTime == null) {
            return "time unknown";
        }
        return DATE_TIME_FORMAT.format(dateTime.atZoneSameInstant(zoneId)) + " " + zoneId;
    }

    private String safe(String value, String fallback) {
        return value != null && !value.isBlank() ? value : fallback;
    }

    private int currentYear() {
        return OffsetDateTime.now().getYear();
    }
}
