package testTgbot.F1notification.openf1;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import testTgbot.F1notification.openf1.dto.ChampionshipDriverDto;
import testTgbot.F1notification.openf1.dto.ChampionshipTeamDto;
import testTgbot.F1notification.openf1.dto.DriverDto;
import testTgbot.F1notification.openf1.dto.MeetingDto;
import testTgbot.F1notification.openf1.dto.SessionDto;
import testTgbot.F1notification.openf1.dto.SessionResultDto;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.stream.IntStream;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Component
public class OpenF1Client {

    private static final Set<String> REMINDER_SESSIONS = Set.of(
            "Race", "Qualifying", "Sprint", "Sprint Qualifying", "Sprint Shootout"
    );

    private final RestClient restClient;

    private final Cache<Integer, List<SessionDto>> yearlySessions;
    private final Cache<Integer, List<MeetingDto>> yearlyMeetings;
    private final Cache<Long, List<SessionDto>> meetingSessions;
    private final Cache<Long, List<SessionDto>> sessionsByKey;
    private final Cache<Long, List<MeetingDto>> meetings;
    private final Cache<String, List<DriverDto>> drivers;
    private final Cache<String, List<ChampionshipDriverDto>> driverStandings;
    private final Cache<String, List<ChampionshipTeamDto>> teamStandings;
    private final Cache<Long, List<SessionResultDto>> sessionResults;

    public OpenF1Client(RestClient openF1RestClient, OpenF1Properties properties) {
        this.restClient = openF1RestClient;
        var settings = properties.cache();
        yearlySessions = newCache(settings.scheduleTtl(), 16);
        yearlyMeetings = newCache(settings.scheduleTtl(), 16);
        meetingSessions = newCache(settings.scheduleTtl(), 256);
        sessionsByKey = newCache(settings.scheduleTtl(), 256);
        meetings = newCache(settings.scheduleTtl(), 256);
        drivers = newCache(settings.standingsTtl(), 512);
        driverStandings = newCache(settings.standingsTtl(), 1);
        teamStandings = newCache(settings.standingsTtl(), 1);
        sessionResults = newCache(settings.resultsTtl(), 512);
    }

    private static <K, T> Cache<K, List<T>> newCache(Duration ttl, long maximumSize) {
        return Caffeine.newBuilder().expireAfterWrite(ttl).maximumSize(maximumSize).build();
    }

    public List<MeetingDto> getRaceMeetings(int year) {
        List<MeetingDto> meetings = fetchMeetings(year);
        Set<Long> raceMeetingKeys = fetchSessions(year).stream()
                .filter(s -> "Race".equalsIgnoreCase(s.sessionName()))
                .map(SessionDto::meetingKey)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        return meetings.stream()
                .filter(m -> m.meetingKey() != null && raceMeetingKeys.contains(m.meetingKey()))
                .sorted(Comparator.comparing(MeetingDto::dateStart, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
    }

    public List<MeetingDto> getFinishedRaceMeetings(int year) {
        OffsetDateTime now = OffsetDateTime.now();
        Map<Long, SessionDto> raceByMeeting = fetchSessions(year).stream()
                .filter(s -> "Race".equalsIgnoreCase(s.sessionName()))
                .filter(s -> s.meetingKey() != null)
                .collect(Collectors.toMap(SessionDto::meetingKey, s -> s, (a, b) -> a));

        return fetchMeetings(year).stream()
                .filter(m -> m.meetingKey() != null && raceByMeeting.containsKey(m.meetingKey()))
                .filter(m -> {
                    SessionDto race = raceByMeeting.get(m.meetingKey());
                    return race.dateEnd() != null && race.dateEnd().isBefore(now);
                })
                .sorted(Comparator.comparing(MeetingDto::dateStart, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
    }

    public Optional<MeetingDto> getNextRaceMeeting(int year) {
        OffsetDateTime now = OffsetDateTime.now();
        Map<Long, SessionDto> raceByMeeting = fetchSessions(year).stream()
                .filter(s -> "Race".equalsIgnoreCase(s.sessionName()))
                .filter(s -> s.meetingKey() != null)
                .collect(Collectors.toMap(SessionDto::meetingKey, s -> s, (a, b) -> a));

        return fetchMeetings(year).stream()
                .filter(m -> m.meetingKey() != null && raceByMeeting.containsKey(m.meetingKey()))
                .filter(m -> {
                    SessionDto race = raceByMeeting.get(m.meetingKey());
                    return race.dateEnd() == null || race.dateEnd().isAfter(now);
                })
                .min(Comparator.comparing(MeetingDto::dateStart, Comparator.nullsLast(Comparator.naturalOrder())));
    }

    public Optional<MeetingDto> getLiveWeekendMeeting(int year) {
        OffsetDateTime now = OffsetDateTime.now();
        List<SessionDto> sessions = fetchSessions(year);
        Map<Long, List<SessionDto>> byMeeting = sessions.stream()
                .filter(s -> s.meetingKey() != null)
                .collect(Collectors.groupingBy(SessionDto::meetingKey));

        for (MeetingDto meeting : getRaceMeetings(year)) {
            List<SessionDto> weekend = byMeeting.getOrDefault(meeting.meetingKey(), List.of()).stream()
                    .filter(s -> s.dateStart() != null)
                    .sorted(Comparator.comparing(SessionDto::dateStart))
                    .toList();
            if (weekend.isEmpty()) {
                continue;
            }
            OffsetDateTime start = weekend.get(0).dateStart().minusHours(6);
            OffsetDateTime end = weekend.stream()
                    .map(s -> s.dateEnd() != null ? s.dateEnd() : s.dateStart().plusHours(3))
                    .max(OffsetDateTime::compareTo)
                    .orElse(weekend.get(weekend.size() - 1).dateStart())
                    .plusHours(2);
            if (!now.isBefore(start) && !now.isAfter(end)) {
                return Optional.of(meeting);
            }
        }
        return Optional.empty();
    }

    public Optional<MeetingDto> getMeeting(long meetingKey) {
        return fetchMeetingsByKey(meetingKey).stream().findFirst();
    }

    public List<SessionDto> getSessionsByMeeting(long meetingKey) {
        return fetch(meetingSessions, meetingKey, "sessions", "meeting_key", SessionDto[].class);
    }

    public Optional<SessionDto> getSession(long sessionKey) {
        return fetch(sessionsByKey, sessionKey, "sessions", "session_key", SessionDto[].class).stream().findFirst();
    }

    public Optional<SessionDto> getRaceSession(long meetingKey) {
        return findSessionByName(meetingKey, "Race");
    }

    public Optional<SessionDto> getQualifyingSession(long meetingKey) {
        return findSessionByName(meetingKey, "Qualifying");
    }

    public Optional<SessionDto> findSessionByName(long meetingKey, String sessionName) {
        return getSessionsByMeeting(meetingKey).stream()
                .filter(s -> sessionName.equalsIgnoreCase(s.sessionName()))
                .findFirst();
    }

    public boolean isRaceFinished(long meetingKey) {
        OffsetDateTime now = OffsetDateTime.now();
        return getRaceSession(meetingKey)
                .map(race -> race.dateEnd() != null && race.dateEnd().isBefore(now))
                .orElse(false);
    }

    /** Sessions that should trigger reminders, starting within the given window. */
    public List<SessionDto> getReminderCandidateSessions(int year, OffsetDateTime windowStart, OffsetDateTime windowEnd) {
        return fetchSessions(year).stream()
                .filter(s -> s.sessionKey() != null && s.sessionName() != null)
                .filter(s -> REMINDER_SESSIONS.contains(s.sessionName()))
                .filter(s -> s.dateStart() != null)
                .filter(s -> !Boolean.TRUE.equals(s.isCancelled()))
                .filter(s -> !s.dateStart().isBefore(windowStart) && !s.dateStart().isAfter(windowEnd))
                .toList();
    }

    /** Recently finished sessions that may have results. */
    public List<SessionDto> getRecentlyFinishedResultSessions(OffsetDateTime now, Duration lookback) {
        OffsetDateTime since = now.minus(lookback);
        return IntStream.rangeClosed(since.getYear(), now.getYear())
                .boxed()
                .flatMap(year -> fetchSessions(year).stream())
                .filter(s -> s.sessionKey() != null && s.sessionName() != null)
                .filter(s -> REMINDER_SESSIONS.stream().anyMatch(name -> name.equalsIgnoreCase(s.sessionName())))
                .filter(s -> !Boolean.TRUE.equals(s.isCancelled()))
                .filter(s -> s.dateEnd() != null && !s.dateEnd().isAfter(now) && !s.dateEnd().isBefore(since))
                .toList();
    }

    public List<SessionResultDto> getSessionResults(long sessionKey) {
        return fetch(sessionResults, sessionKey, "session_result", "session_key", SessionResultDto[].class);
    }

    public List<DriverDto> getDrivers(long sessionKey) {
        return fetchDrivers(String.valueOf(sessionKey));
    }

    public List<DriverDto> getLatestDrivers() {
        return fetchDrivers("latest");
    }

    public List<ChampionshipDriverDto> getChampionshipDriversLatest() {
        return fetch(driverStandings, "latest", "championship_drivers", "session_key", ChampionshipDriverDto[].class);
    }

    public List<ChampionshipTeamDto> getChampionshipTeamsLatest() {
        return fetch(teamStandings, "latest", "championship_teams", "session_key", ChampionshipTeamDto[].class);
    }

    private List<DriverDto> fetchDrivers(String sessionKey) {
        return fetch(drivers, sessionKey, "drivers", "session_key", DriverDto[].class);
    }

    private List<MeetingDto> fetchMeetings(int year) {
        return fetch(yearlyMeetings, year, "meetings", "year", MeetingDto[].class);
    }

    private List<MeetingDto> fetchMeetingsByKey(long meetingKey) {
        return fetch(meetings, meetingKey, "meetings", "meeting_key", MeetingDto[].class);
    }

    private List<SessionDto> fetchSessions(int year) {
        return fetch(yearlySessions, year, "sessions", "year", SessionDto[].class);
    }

    private <K, T> List<T> fetch(Cache<K, List<T>> cache, K key, String endpoint,
                                  String parameter, Class<T[]> type) {
        List<T> cached = cache.get(key, value -> {
            try {
                T[] response = restClient.get()
                        .uri(builder -> builder.pathSegment(endpoint).queryParam(parameter, value).build())
                        .retrieve()
                        .body(type);
                // Empty results may not have been published yet. Retry rather than caching them.
                return response == null || response.length == 0 ? null : List.of(response);
            } catch (RuntimeException e) {
                log.warn("OpenF1 {} request failed ({}={}): {}", endpoint, parameter, value, e.toString());
                return null;
            }
        });
        return cached == null ? List.of() : cached;
    }
}
