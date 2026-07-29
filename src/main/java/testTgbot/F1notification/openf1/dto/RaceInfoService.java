package testTgbot.F1notification.openf1.dto;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import testTgbot.F1notification.openf1.OpenF1Client;

import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
public class RaceInfoService {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final DateTimeFormatter DATE_TIME_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");
    private static final Set<String> WEEKEND_SESSION_ORDER = Set.of(
            "Practice 1", "Practice 2", "Practice 3",
            "Sprint Qualifying", "Sprint",
            "Qualifying", "Race"
    );

    private final OpenF1Client openF1Client;

    public RaceInfoService(OpenF1Client openF1Client) {
        this.openF1Client = openF1Client;
    }

    public List<MeetingDto> getCurrentSeasonMeetings() {
        return openF1Client.getRaceMeetings(OffsetDateTime.now().getYear());
    }

    public List<MeetingDto> getFinishedMeetings() {
        return openF1Client.getFinishedRaceMeetings(OffsetDateTime.now().getYear());
    }

    public String buildScheduleMessage(List<MeetingDto> meetings) {
        if (meetings.isEmpty()) {
            return "📅 Season schedule not found. Please try again later.";
        }

        StringBuilder sb = new StringBuilder("📅 ").append(OffsetDateTime.now().getYear())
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
                    .append(formatDate(m.dateStart()))
                    .append("\n");
        }
        return sb.toString().trim();
    }

    public String buildResultsListMessage(List<MeetingDto> meetings) {
        if (meetings.isEmpty()) {
            return "🏆 No finished race results yet.";
        }

        StringBuilder sb = new StringBuilder("🏆 Finished races\n\n")
                .append("Select a race from the menu below to see results 👇\n\n");

        int i = 1;
        for (MeetingDto m : meetings) {
            sb.append(i++).append(". ")
                    .append(safe(m.countryName(), "Unknown"))
                    .append(" · ")
                    .append(safe(m.circuitShortName(), "—"))
                    .append(" · ")
                    .append(formatDate(m.dateStart()))
                    .append("\n");
        }
        return sb.toString().trim();
    }

    /**
     * @param resultsOnly if true, always show Results (from Results menu); otherwise Schedule logic
     */
    public String buildMeetingDetailMessage(long meetingKey, boolean resultsOnly) {
        Optional<MeetingDto> meetingOpt = openF1Client.getMeeting(meetingKey);
        if (meetingOpt.isEmpty()) {
            return "⚠️ Race not found.";
        }
        MeetingDto meeting = meetingOpt.get();
        String title = safe(meeting.countryName(), "Race")
                + (meeting.circuitShortName() != null ? " — " + meeting.circuitShortName() : "");

        Optional<SessionDto> raceOpt = openF1Client.getRaceSession(meetingKey);
        if (raceOpt.isEmpty()) {
            return "🏁 " + title + "\n\nNo Race session found for this weekend.";
        }

        SessionDto race = raceOpt.get();
        OffsetDateTime now = OffsetDateTime.now();
        boolean finished = race.dateEnd() != null && race.dateEnd().isBefore(now);

        if (resultsOnly || finished) {
            return buildResultsForSession(title, race);
        }
        return buildUpcomingWeekendSchedule(title, meetingKey);
    }

    private String buildUpcomingWeekendSchedule(String title, long meetingKey) {
        List<SessionDto> sessions = openF1Client.getSessionsByMeeting(meetingKey).stream()
                .filter(s -> s.sessionName() != null && WEEKEND_SESSION_ORDER.contains(s.sessionName()))
                .sorted(Comparator.comparing(SessionDto::dateStart, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();

        if (sessions.isEmpty()) {
            return "🏁 " + title + "\n\nSession times have not been published yet.";
        }

        StringBuilder sb = new StringBuilder("🏁 ").append(title).append("\n")
                .append("🗓 Upcoming weekend schedule (UTC):\n\n");

        for (SessionDto s : sessions) {
            String cancelled = Boolean.TRUE.equals(s.isCancelled()) ? " ❌ cancelled" : "";
            sb.append("• ").append(s.sessionName())
                    .append(": ")
                    .append(formatDateTime(s.dateStart()))
                    .append(cancelled)
                    .append("\n");
        }
        return sb.toString().trim();
    }

    private String buildResultsForSession(String title, SessionDto race) {
        String raceDateLine = "🗓 Race date: " + formatDate(race.dateStart()) + "\n\n";

        List<SessionResultDto> results = openF1Client.getSessionResults(race.sessionKey());
        if (results.isEmpty()) {
            return "🏆 " + title + "\n" + raceDateLine + "Results have not been published yet.";
        }

        Map<Integer, DriverDto> driversByNumber = openF1Client.getDrivers(race.sessionKey()).stream()
                .filter(d -> d.driverNumber() != null)
                .collect(Collectors.toMap(DriverDto::driverNumber, d -> d, (a, b) -> a));

        List<SessionResultDto> classified = results.stream()
                .filter(r -> r.position() != null)
                .sorted(Comparator.comparing(SessionResultDto::position))
                .toList();

        List<SessionResultDto> unclassified = results.stream()
                .filter(r -> r.position() == null)
                .toList();

        StringBuilder sb = new StringBuilder("🏆 ").append(title).append(" — Results\n")
                .append(raceDateLine);

        for (SessionResultDto r : classified) {
            appendResultLine(sb, r, driversByNumber);
        }
        for (SessionResultDto r : unclassified) {
            appendResultLine(sb, r, driversByNumber);
        }

        return sb.toString().trim();
    }

    private void appendResultLine(StringBuilder sb, SessionResultDto r, Map<Integer, DriverDto> driversByNumber) {
        DriverDto driver = driversByNumber.get(r.driverNumber());
        String name = resolveDriverName(driver, r.driverNumber());
        String pos = r.position() != null ? r.position() + "." : "—";
        String time = formatResultTime(r);

        sb.append(pos).append(" ").append(name).append(" — ").append(time).append("\n");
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

    private String formatDate(OffsetDateTime dateTime) {
        return dateTime != null ? DATE_FORMAT.format(dateTime) : "date unknown";
    }

    private String formatDateTime(OffsetDateTime dateTime) {
        return dateTime != null ? DATE_TIME_FORMAT.format(dateTime) + " UTC" : "time unknown";
    }

    private String safe(String value, String fallback) {
        return value != null && !value.isBlank() ? value : fallback;
    }
}
