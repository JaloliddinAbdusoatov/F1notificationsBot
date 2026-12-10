package testTgbot.F1notification.bot;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Component;
import testTgbot.F1notification.openf1.OpenF1Client;
import testTgbot.F1notification.openf1.dto.*;
import testTgbot.F1notification.user.DisplayOptions;

import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

import static testTgbot.F1notification.bot.MessageTemplates.*;

@Component
public class RaceTables {

    private final OpenF1Client openF1;
    private final UiText text;

    public RaceTables(OpenF1Client openF1, UiText text) {
        this.openF1 = openF1;
        this.text = text;
    }

    public String classification(MeetingDto meeting, SessionDto session, List<SessionResultDto> results,
                                 List<DriverDto> drivers, DisplayOptions options, Language language,
                                 boolean full, boolean broadcast) {
        String gp = meeting == null ? text.get(language, "weekend")
                : CountryFlags.from(meeting.countryName()) + " " + gp(meeting);
        String title = gp + " · " + text.session(language, session.sessionName(), false);
        if (results.isEmpty()) {
            return card(title, text.get(language, "results.empty"), "");
        }

        var byNumber = driversByNumber(drivers);
        boolean qualifying = session.sessionName() != null && (session.sessionName().contains("Qualifying")
                || session.sessionName().contains("Shootout"));
        List<SessionResultDto> sorted = results.stream()
                .sorted(Comparator.comparing(SessionResultDto::position, Comparator.nullsLast(Integer::compareTo)))
                .toList();
        String date = session.dateStart() == null ? "" : DateTimeFormatter.ofPattern("EEE dd.MM HH:mm", language.locale())
                .format(session.dateStart().atZoneSameInstant(options.zoneId()));
        String intro = date;
        if (broadcast) {
            String podium = sorted.stream().filter(row -> medal(row.position()) != null)
                    .map(row -> medal(row.position()) + " " + driverCode(byNumber.get(row.driverNumber()), row.driverNumber()))
                    .collect(Collectors.joining("  "));
            if (!podium.isBlank()) {
                intro = text.get(language, "broadcast.podium") + "\n" + podium + (date.isBlank() ? "" : "\n" + date);
            }
        }

        String header = cell(text.get(language, "table.pos"), 4) + " " + cell(text.get(language, "table.code"), 3)
                + " " + cell(text.get(language, "table.team"), 10)
                + " " + text.get(language, "table.pace");
        String rows = sorted.stream().limit(full ? sorted.size() : 10)
                .map(row -> resultRow(row, byNumber.get(row.driverNumber()), options, qualifying))
                .collect(Collectors.joining("\n"));
        return table(title, intro, header + "\n" + rows, options.zoneId().getId());
    }

    public String standings(boolean constructors, boolean full, DisplayOptions options, Language language) {
        String title = STANDINGS + " " + text.get(language, "standings") + " · "
                + text.get(language, constructors ? "standings.teams" : "standings.drivers");
        String rows = constructors ? teams(full, options) : drivers(full, options);
        if (rows.isBlank()) {
            return card(title, text.get(language, "standings.empty"), "");
        }
        return table(title, "", "   " + cell(text.get(language, constructors ? "table.team" : "table.driver"), 21)
                + " " + text.get(language, "table.points") + "\n" + rows, "");
    }

    private String teams(boolean full, DisplayOptions options) {
        return openF1.getChampionshipTeamsLatest().stream()
                .sorted(Comparator.comparing(ChampionshipTeamDto::positionCurrent, Comparator.nullsLast(Integer::compareTo)))
                .limit(full ? Long.MAX_VALUE : 10)
                .map(team -> standingsRow(team.positionCurrent(), team.teamName(), team.pointsCurrent(),
                        favoriteTeam(options, team.teamName())))
                .collect(Collectors.joining("\n"));
    }

    private String drivers(boolean full, DisplayOptions options) {
        var byNumber = driversByNumber(openF1.getLatestDrivers());
        return openF1.getChampionshipDriversLatest().stream()
                .sorted(Comparator.comparing(ChampionshipDriverDto::positionCurrent, Comparator.nullsLast(Integer::compareTo)))
                .limit(full ? Long.MAX_VALUE : 10)
                .map(row -> {
                    DriverDto driver = byNumber.get(row.driverNumber());
                    String name = driver == null || driver.fullName() == null
                            ? driverCode(driver, row.driverNumber()) : driver.fullName();
                    return standingsRow(row.positionCurrent(), name, row.pointsCurrent(),
                            row.driverNumber() != null && row.driverNumber().equals(options.favoriteDriverNumber())
                                    || driver != null && favoriteTeam(options, driver.teamName()));
                })
                .collect(Collectors.joining("\n"));
    }

    static String resultRow(SessionResultDto row, DriverDto driver, DisplayOptions options, boolean qualifying) {
        boolean favorite = row.driverNumber() != null && row.driverNumber().equals(options.favoriteDriverNumber())
                || driver != null && favoriteTeam(options, driver.teamName());
        String marker = medal(row.position());
        return position(row.position()) + (marker == null ? "  " : marker)
                + " " + cell(driverCode(driver, row.driverNumber()), 3)
                + " " + cell(driver == null ? null : driver.teamName(), 10)
                + " " + pace(row, qualifying) + (favorite ? " " + FAVORITE : "");
    }

    static String pace(SessionResultDto row, boolean qualifying) {
        String status = Boolean.TRUE.equals(row.dsq()) ? "DSQ"
                : Boolean.TRUE.equals(row.dnf()) ? "DNF"
                : Boolean.TRUE.equals(row.dns()) ? "DNS" : null;

        if (qualifying) {
            JsonNode duration = row.duration();
            double best = duration != null && duration.isNumber() && duration.asDouble() > 0
                    ? duration.asDouble() : Double.POSITIVE_INFINITY;
            int reached = 0;
            for (int index = 0; index < 3; index++) {
                JsonNode lap = duration != null && duration.isArray() ? duration.get(index) : null;
                JsonNode gap = row.gapToLeader() != null && row.gapToLeader().isArray()
                        ? row.gapToLeader().get(index) : null;
                if (lap != null && lap.isNumber() && lap.asDouble() > 0) {
                    best = Math.min(best, lap.asDouble());
                    reached = index + 1;
                } else if (gap != null && gap.isNumber()) {
                    reached = index + 1;
                }
            }
            String value = Double.isFinite(best) ? time(best) : status != null ? status : "—";
            if (reached != 0) {
                value += " Q" + reached;
            }
            return Double.isFinite(best) && status != null ? value + " " + status : value;
        }
        if (status != null) { return status; }
        JsonNode gap = row.gapToLeader();
        if (gap != null && gap.isTextual()) { return oneLine(gap.asText()); }
        if (gap != null && gap.isNumber() && row.position() != null && row.position() > 1) {
            return String.format(Locale.ROOT, "+%.3f", gap.asDouble());
        }
        return row.duration() != null && row.duration().isNumber() ? time(row.duration().asDouble()) : "—";
    }

    private static String standingsRow(Integer place, String name, Double points, boolean favorite) {
        String score = points == null ? "—" : java.math.BigDecimal.valueOf(points).stripTrailingZeros().toPlainString();
        return position(place) + " " + cell(name, 21) + " " + score + (favorite ? " " + FAVORITE : "");
    }

    static String cell(String value, int width) {
        String line = value == null || value.isBlank() ? "—" : oneLine(value);
        int length = line.codePointCount(0, line.length());
        if (length > width) {
            return line.substring(0, line.offsetByCodePoints(0, width - 1)) + "…";
        }
        return line + " ".repeat(width - length);
    }

    static String oneLine(String value) {
        return value.replaceAll("\\s+", " ").strip();
    }

    static String gp(MeetingDto meeting) {
        if (meeting.meetingName() != null && !meeting.meetingName().isBlank()) {
            return oneLine(meeting.meetingName());
        }
        return meeting.countryName() == null ? "F1" : oneLine(meeting.countryName());
    }

    private static String position(Integer position) {
        return position == null ? " —" : String.format(Locale.ROOT, "%2d", position);
    }

    private static String medal(Integer position) {
        return position == null ? null : switch (position) {
            case 1 -> GOLD;
            case 2 -> SILVER;
            case 3 -> BRONZE;
            default -> null;
        };
    }

    private static boolean favoriteTeam(DisplayOptions options, String team) {
        return options.favoriteTeam() != null && options.favoriteTeam().equalsIgnoreCase(team);
    }

    private static String driverCode(DriverDto driver, Integer number) {
        if (driver != null && driver.nameAcronym() != null && !driver.nameAcronym().isBlank()) {
            return driver.nameAcronym();
        }
        return number == null ? "—" : "#" + number;
    }

    private static Map<Integer, DriverDto> driversByNumber(List<DriverDto> drivers) {
        return drivers.stream().filter(driver -> driver.driverNumber() != null)
                .collect(Collectors.toMap(DriverDto::driverNumber, Function.identity(), (first, second) -> first));
    }

    private static String time(double seconds) {
        long millis = Math.round(seconds * 1000);
        long minutes = millis / 60_000;
        String tail = String.format(Locale.ROOT, "%02d.%03d", (millis / 1000) % 60, millis % 1000);
        return minutes < 60 ? minutes + ":" + tail : minutes / 60 + ":" + String.format(Locale.ROOT, "%02d", minutes % 60) + ":" + tail;
    }
}
