package testTgbot.F1notification.openf1;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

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

    private final WebClient webClient;

    public OpenF1Client(WebClient openF1WebClient) {
        this.webClient = openF1WebClient;
    }

    /** All Grand Prix weekends for the year that include a Race session. */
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

    /** Grand Prix weekends whose Race session has already finished. */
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
        return getSessionsByMeeting(meetingKey).stream()
                .filter(s -> "Race".equalsIgnoreCase(s.sessionName()))
                .findFirst();
    }

    public boolean isRaceFinished(long meetingKey) {
        OffsetDateTime now = OffsetDateTime.now();
        return getRaceSession(meetingKey)
                .map(race -> race.dateEnd() != null && race.dateEnd().isBefore(now))
                .orElse(false);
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
