package testTgbot.F1notification.notify;

import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Value;

import testTgbot.F1notification.openf1.OpenF1Client;
import testTgbot.F1notification.openf1.dto.DriverDto;
import testTgbot.F1notification.openf1.dto.MeetingDto;
import testTgbot.F1notification.openf1.dto.RaceInfoService;
import testTgbot.F1notification.openf1.dto.SessionDto;
import testTgbot.F1notification.openf1.dto.SessionResultDto;
import testTgbot.F1notification.user.DisplayOptions;
import testTgbot.F1notification.user.UserEntity;
import testTgbot.F1notification.user.UserRegistrationService;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

@Slf4j
@Component
public class ResultsBroadcastScheduler {

    private final OpenF1Client openF1Client;
    private final RaceInfoService raceInfoService;
    private final UserRegistrationService userRegistrationService;
    private final NotificationDelivery notificationDelivery;
    private final NotificationLogRepository notificationLogRepository;
    private final Duration lookback;

    public ResultsBroadcastScheduler(OpenF1Client openF1Client,
                                     RaceInfoService raceInfoService,
                                     UserRegistrationService userRegistrationService,
                                     NotificationDelivery notificationDelivery,
                                     NotificationLogRepository notificationLogRepository,
                                     @Value("${bot.results-lookback:6h}") Duration lookback) {
        this.openF1Client = openF1Client;
        this.raceInfoService = raceInfoService;
        this.userRegistrationService = userRegistrationService;
        this.notificationDelivery = notificationDelivery;
        this.notificationLogRepository = notificationLogRepository;
        if (lookback.compareTo(Duration.ofHours(6)) < 0) {
            throw new IllegalArgumentException("bot.results-lookback must be at least 6 hours");
        }
        this.lookback = lookback;
    }

    @Scheduled(fixedDelayString = "120000")
    public void broadcastNewResults() {
        List<SessionDto> sessions = openF1Client.getRecentlyFinishedResultSessions(
                OffsetDateTime.now(ZoneOffset.UTC), lookback);

        for (SessionDto session : sessions) {
            if (notificationLogRepository.existsBySessionKeyAndKindAndChatId(
                    session.sessionKey(),
                    NotificationLogEntity.Kind.RESULTS,
                    NotificationLogEntity.GLOBAL_CHAT_ID)) {
                continue;
            }

            List<UserEntity> recipients = userRegistrationService.findAllActive().stream()
                    .filter(user -> !notificationLogRepository.existsBySessionKeyAndKindAndChatId(
                            session.sessionKey(), NotificationLogEntity.Kind.RESULTS, user.getChatId()))
                    .toList();
            if (recipients.isEmpty()) {
                continue;
            }

            List<SessionResultDto> results = openF1Client.getSessionResults(session.sessionKey());
            if (results.isEmpty()) {
                continue;
            }

            List<DriverDto> drivers = openF1Client.getDrivers(session.sessionKey());
            MeetingDto meeting = session.meetingKey() != null
                    ? openF1Client.getMeeting(session.meetingKey()).orElse(null)
                    : null;

            int sent = 0;
            for (UserEntity user : recipients) {
                String text = raceInfoService.buildSessionResultsBroadcast(
                        session, meeting, DisplayOptions.from(user), results, drivers);
                if (notificationDelivery.send(session.sessionKey(), NotificationLogEntity.Kind.RESULTS,
                        user.getChatId(), text)) {
                    sent++;
                }
            }
            if (sent > 0) {
                log.info("Broadcast results for sessionKey={} name={} to {} users",
                        session.sessionKey(), session.sessionName(), sent);
            }
        }
    }
}
