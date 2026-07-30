package testTgbot.F1notification.notify;

import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import testTgbot.F1notification.config.BotProperties;
import testTgbot.F1notification.openf1.OpenF1Client;
import testTgbot.F1notification.openf1.dto.MeetingDto;
import testTgbot.F1notification.openf1.dto.RaceInfoService;
import testTgbot.F1notification.openf1.dto.SessionDto;
import testTgbot.F1notification.user.DisplayOptions;
import testTgbot.F1notification.user.UserEntity;
import testTgbot.F1notification.user.UserRegistrationService;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;

@Slf4j
@Component
public class ReminderScheduler {

    private static final Duration MATCH_TOLERANCE = Duration.ofSeconds(45);

    private final OpenF1Client openF1Client;
    private final RaceInfoService raceInfoService;
    private final UserRegistrationService userRegistrationService;
    private final TelegramNotifier telegramNotifier;
    private final NotificationLogRepository notificationLogRepository;
    private final BotProperties botProperties;

    public ReminderScheduler(OpenF1Client openF1Client,
                             RaceInfoService raceInfoService,
                             UserRegistrationService userRegistrationService,
                             TelegramNotifier telegramNotifier,
                             NotificationLogRepository notificationLogRepository,
                             BotProperties botProperties) {
        this.openF1Client = openF1Client;
        this.raceInfoService = raceInfoService;
        this.userRegistrationService = userRegistrationService;
        this.telegramNotifier = telegramNotifier;
        this.notificationLogRepository = notificationLogRepository;
        this.botProperties = botProperties;
    }

    @Scheduled(fixedDelayString = "60000")
    @Transactional
    public void sendUpcomingSessionReminders() {
        List<UserEntity> users = userRegistrationService.findAllActive();
        if (users.isEmpty()) {
            return;
        }

        int maxLead = users.stream()
                .mapToInt(u -> Math.max(1, u.getReminderMinutesBefore()))
                .max()
                .orElse(Math.max(1, botProperties.reminderMinutesBefore()));

        OffsetDateTime now = OffsetDateTime.now();
        OffsetDateTime windowStart = now.plusMinutes(1).minus(MATCH_TOLERANCE);
        OffsetDateTime windowEnd = now.plusMinutes(maxLead).plus(MATCH_TOLERANCE);

        List<SessionDto> sessions = openF1Client.getReminderCandidateSessions(
                now.getYear(), windowStart, windowEnd);

        for (SessionDto session : sessions) {
            if (session.dateStart() == null || session.sessionKey() == null) {
                continue;
            }

            MeetingDto meeting = session.meetingKey() != null
                    ? openF1Client.getMeeting(session.meetingKey()).orElse(null)
                    : null;

            int sent = 0;
            for (UserEntity user : users) {
                if (!wantsReminder(user, session.sessionName())) {
                    continue;
                }
                if (!isDueForUser(session.dateStart(), now, user.getReminderMinutesBefore())) {
                    continue;
                }
                if (notificationLogRepository.existsBySessionKeyAndKindAndChatId(
                        session.sessionKey(), NotificationLogEntity.Kind.REMINDER, user.getChatId())) {
                    continue;
                }

                DisplayOptions opts = DisplayOptions.from(user);
                String text = raceInfoService.buildReminderMessage(session, meeting, opts);
                telegramNotifier.send(user.getChatId(), text);
                notificationLogRepository.save(new NotificationLogEntity(
                        session.sessionKey(), NotificationLogEntity.Kind.REMINDER, user.getChatId()));
                sent++;
            }

            if (sent > 0) {
                log.info("Sent reminders for sessionKey={} name={} to {} users",
                        session.sessionKey(), session.sessionName(), sent);
            }
        }
    }

    private boolean isDueForUser(OffsetDateTime sessionStart, OffsetDateTime now, int reminderMinutes) {
        int lead = Math.max(1, reminderMinutes);
        OffsetDateTime target = now.plusMinutes(lead);
        Duration delta = Duration.between(target, sessionStart).abs();
        return delta.compareTo(MATCH_TOLERANCE) <= 0;
    }

    private boolean wantsReminder(UserEntity user, String sessionName) {
        if (sessionName == null) {
            return false;
        }
        return switch (sessionName) {
            case "Race" -> user.isNotifyRace();
            case "Qualifying", "Sprint Qualifying" -> user.isNotifyQuali();
            case "Sprint" -> user.isNotifySprint();
            default -> false;
        };
    }
}
