package testTgbot.F1notification.notify;

import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import testTgbot.F1notification.openf1.OpenF1Client;
import testTgbot.F1notification.openf1.dto.MeetingDto;
import testTgbot.F1notification.openf1.dto.RaceInfoService;
import testTgbot.F1notification.openf1.dto.SessionDto;
import testTgbot.F1notification.openf1.dto.SessionResultDto;
import testTgbot.F1notification.user.DisplayOptions;
import testTgbot.F1notification.user.UserEntity;
import testTgbot.F1notification.user.UserRegistrationService;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;

@Slf4j
@Component
public class ResultsBroadcastScheduler {

    private final OpenF1Client openF1Client;
    private final RaceInfoService raceInfoService;
    private final UserRegistrationService userRegistrationService;
    private final TelegramNotifier telegramNotifier;
    private final NotificationLogRepository notificationLogRepository;

    public ResultsBroadcastScheduler(OpenF1Client openF1Client,
                                     RaceInfoService raceInfoService,
                                     UserRegistrationService userRegistrationService,
                                     TelegramNotifier telegramNotifier,
                                     NotificationLogRepository notificationLogRepository) {
        this.openF1Client = openF1Client;
        this.raceInfoService = raceInfoService;
        this.userRegistrationService = userRegistrationService;
        this.telegramNotifier = telegramNotifier;
        this.notificationLogRepository = notificationLogRepository;
    }

    @Scheduled(fixedDelayString = "120000")
    @Transactional
    public void broadcastNewResults() {
        List<SessionDto> sessions = openF1Client.getRecentlyFinishedResultSessions(
                OffsetDateTime.now().getYear(), Duration.ofMinutes(45));

        for (SessionDto session : sessions) {
            if (notificationLogRepository.existsBySessionKeyAndKindAndChatId(
                    session.sessionKey(),
                    NotificationLogEntity.Kind.RESULTS,
                    NotificationLogEntity.GLOBAL_CHAT_ID)) {
                continue;
            }

            List<SessionResultDto> results = openF1Client.getSessionResults(session.sessionKey());
            if (results.isEmpty()) {
                continue;
            }

            MeetingDto meeting = session.meetingKey() != null
                    ? openF1Client.getMeeting(session.meetingKey()).orElse(null)
                    : null;

            List<UserEntity> users = userRegistrationService.findAllActive();
            for (UserEntity user : users) {
                DisplayOptions opts = DisplayOptions.from(user);
                String text = raceInfoService.buildSessionResultsBroadcast(session, meeting, opts);
                telegramNotifier.send(user.getChatId(), text);
            }

            notificationLogRepository.save(new NotificationLogEntity(
                    session.sessionKey(),
                    NotificationLogEntity.Kind.RESULTS,
                    NotificationLogEntity.GLOBAL_CHAT_ID));
            log.info("Broadcast results for sessionKey={} name={} to {} users",
                    session.sessionKey(), session.sessionName(), users.size());
        }
    }
}
