package testTgbot.F1notification.openf1;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import testTgbot.F1notification.openf1.dto.ChampionshipDriverDto;
import testTgbot.F1notification.openf1.dto.ChampionshipTeamDto;
import testTgbot.F1notification.openf1.dto.DriverDto;
import testTgbot.F1notification.openf1.dto.MeetingDto;
import testTgbot.F1notification.openf1.dto.SessionDto;
import testTgbot.F1notification.openf1.dto.SessionResultDto;

import java.time.Duration;
import java.time.OffsetDateTime;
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

    private static final Duration TIMEOUT = Duration.ofSeconds(15);
    private static final Set<String> REMINDER_SESSIONS = Set.of(
            "Race", "Qualifying", "Sprint", "Sprint Qualifying"
    );

    private final WebClient webClient;

    public OpenF1Client(WebClient openF1WebClient) {
        this.webClient = openF1WebClient;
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
        return webClient.get()
                .uri(uriBuilder -> uriBuilder
                        .pathSegment("sessions")
                        .queryParam("meeting_key", meetingKey)
                        .build())
                .retrieve()
                .bodyToFlux(SessionDto.class)
                .collectList()
                .timeout(TIMEOUT)
                .onErrorResume(this::logAndReturnEmpty)
                .block();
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

    /** Recently finished Race / Qualifying / Sprint sessions that may have results. */
    public List<SessionDto> getRecentlyFinishedResultSessions(int year, Duration lookback) {
        OffsetDateTime now = OffsetDateTime.now();
        OffsetDateTime since = now.minus(lookback);
        return fetchSessions(year).stream()
                .filter(s -> s.sessionKey() != null)
                .filter(s -> {
                    String name = s.sessionName();
                    return "Race".equalsIgnoreCase(name)
                            || "Qualifying".equalsIgnoreCase(name)
                            || "Sprint".equalsIgnoreCase(name);
                })
                .filter(s -> s.dateEnd() != null && s.dateEnd().isBefore(now) && s.dateEnd().isAfter(since))
                .toList();
    }

    public List<SessionResultDto> getSessionResults(long sessionKey) {
        return webClient.get()
                .uri(uriBuilder -> uriBuilder
                        .pathSegment("session_result")
                        .queryParam("session_key", sessionKey)
                        .build())
                .retrieve()
                .bodyToFlux(SessionResultDto.class)
                .collectList()
                .timeout(TIMEOUT)
                .onErrorResume(this::logAndReturnEmpty)
                .block();
    }

    public List<DriverDto> getDrivers(long sessionKey) {
        return fetchDrivers(String.valueOf(sessionKey));
    }

    public List<DriverDto> getLatestDrivers() {
        return fetchDrivers("latest");
    }

    public List<ChampionshipDriverDto> getChampionshipDriversLatest() {
        return webClient.get()
                .uri(uriBuilder -> uriBuilder
                        .pathSegment("championship_drivers")
                        .queryParam("session_key", "latest")
                        .build())
                .retrieve()
                .bodyToFlux(ChampionshipDriverDto.class)
                .collectList()
                .timeout(TIMEOUT)
                .onErrorResume(this::logAndReturnEmpty)
                .block();
    }

    public List<ChampionshipTeamDto> getChampionshipTeamsLatest() {
        return webClient.get()
                .uri(uriBuilder -> uriBuilder
                        .pathSegment("championship_teams")
                        .queryParam("session_key", "latest")
                        .build())
                .retrieve()
                .bodyToFlux(ChampionshipTeamDto.class)
                .collectList()
                .timeout(TIMEOUT)
                .onErrorResume(this::logAndReturnEmpty)
                .block();
    }

    private List<DriverDto> fetchDrivers(String sessionKey) {
        return webClient.get()
                .uri(uriBuilder -> uriBuilder
                        .pathSegment("drivers")
                        .queryParam("session_key", sessionKey)
                        .build())
                .retrieve()
                .bodyToFlux(DriverDto.class)
                .collectList()
                .timeout(TIMEOUT)
                .onErrorResume(this::logAndReturnEmpty)
                .block();
    }

    private List<MeetingDto> fetchMeetings(int year) {
        return webClient.get()
                .uri(uriBuilder -> uriBuilder
                        .pathSegment("meetings")
                        .queryParam("year", year)
                        .build())
                .retrieve()
                .bodyToFlux(MeetingDto.class)
                .collectList()
                .timeout(TIMEOUT)
                .onErrorResume(ex -> {
                    log.warn("OpenF1 meetings request failed (year={}): {}", year, ex.toString());
                    return Mono.just(List.of());
                })
                .block();
    }

    private List<MeetingDto> fetchMeetingsByKey(long meetingKey) {
        return webClient.get()
                .uri(uriBuilder -> uriBuilder
                        .pathSegment("meetings")
                        .queryParam("meeting_key", meetingKey)
                        .build())
                .retrieve()
                .bodyToFlux(MeetingDto.class)
                .collectList()
                .timeout(TIMEOUT)
                .onErrorResume(this::logAndReturnEmpty)
                .block();
    }

    private List<SessionDto> fetchSessions(int year) {
        return webClient.get()
                .uri(uriBuilder -> uriBuilder
                        .pathSegment("sessions")
                        .queryParam("year", year)
                        .build())
                .retrieve()
                .bodyToFlux(SessionDto.class)
                .collectList()
                .timeout(TIMEOUT)
                .onErrorResume(ex -> {
                    log.warn("OpenF1 sessions request failed (year={}): {}", year, ex.toString());
                    return Mono.just(List.of());
                })
                .block();
    }

    private <T> Mono<List<T>> logAndReturnEmpty(Throwable error) {
        log.warn("OpenF1 API request failed: {}", error.toString());
        return Mono.just(List.of());
    }
}
