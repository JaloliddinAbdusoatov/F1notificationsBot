package testTgbot.F1notification.notify;

import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import testTgbot.F1notification.config.BotProperties;
import testTgbot.F1notification.openf1.OpenF1Client;
import testTgbot.F1notification.openf1.dto.MeetingDto;
import testTgbot.F1notification.openf1.dto.RaceInfoService;
import testTgbot.F1notification.openf1.dto.SessionDto;
import testTgbot.F1notification.user.DisplayOptions;
import testTgbot.F1notification.user.UserEntity;
import testTgbot.F1notification.user.UserRegistrationService;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.stream.IntStream;
import java.util.List;

@Slf4j
@Component
public class ReminderScheduler {

    private final OpenF1Client openF1Client;
    private final RaceInfoService raceInfoService;
    private final UserRegistrationService userRegistrationService;
    private final NotificationDelivery notificationDelivery;
    private final BotProperties botProperties;

    public ReminderScheduler(OpenF1Client openF1Client,
                             RaceInfoService raceInfoService,
                             UserRegistrationService userRegistrationService,
                             NotificationDelivery notificationDelivery,
                             BotProperties botProperties) {
        this.openF1Client = openF1Client;
        this.raceInfoService = raceInfoService;
        this.userRegistrationService = userRegistrationService;
        this.notificationDelivery = notificationDelivery;
        this.botProperties = botProperties;
    }

    @Scheduled(fixedDelayString = "60000")
    public void sendUpcomingSessionReminders() {
        List<UserEntity> users = userRegistrationService.findAllActive();
        if (users.isEmpty()) {
            return;
        }

        int maxLead = users.stream()
                .mapToInt(u -> Math.max(1, u.getReminderMinutesBefore()))
                .max()
                .orElse(Math.max(1, botProperties.reminderMinutesBefore()));

        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        OffsetDateTime windowEnd = now.plusMinutes(maxLead);
        List<SessionDto> sessions = IntStream.rangeClosed(now.getYear(), windowEnd.getYear())
                .boxed()
                .flatMap(year -> openF1Client.getReminderCandidateSessions(year, now, windowEnd).stream())
                .toList();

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
                if (!isDueForUser(session.dateStart(), OffsetDateTime.now(ZoneOffset.UTC),
                        user.getReminderMinutesBefore())) {
                    continue;
                }

                DisplayOptions opts = DisplayOptions.from(user);
                String text = raceInfoService.buildReminderMessage(session, meeting, opts);
                if (notificationDelivery.send(session.sessionKey(), NotificationLogEntity.Kind.REMINDER,
                        user.getChatId(), text)) {
                    sent++;
                }
            }

            if (sent > 0) {
                log.info("Sent reminders for sessionKey={} name={} to {} users",
                        session.sessionKey(), session.sessionName(), sent);
            }
        }
    }

    static boolean isDueForUser(OffsetDateTime sessionStart, OffsetDateTime now, int reminderMinutes) {
        OffsetDateTime dueAt = sessionStart.minusMinutes(Math.max(1, reminderMinutes));
        return !now.isBefore(dueAt) && now.isBefore(sessionStart);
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
