package testTgbot.F1notification.bot;

import org.springframework.stereotype.Component;
import testTgbot.F1notification.bot.BotScreens.Screen;
import testTgbot.F1notification.openf1.dto.DriverDto;
import testTgbot.F1notification.openf1.dto.MeetingDto;
import testTgbot.F1notification.openf1.dto.SessionDto;
import testTgbot.F1notification.openf1.dto.SessionResultDto;
import testTgbot.F1notification.user.DisplayOptions;
import testTgbot.F1notification.user.UserEntity;

import java.time.OffsetDateTime;
import java.util.List;

import static testTgbot.F1notification.bot.CallbackData.Action.*;
import static testTgbot.F1notification.bot.KeyboardFactory.*;

@Component
public class NotificationScreens {

    private final UiText text;
    private final RaceCards cards;
    private final RaceTables tables;

    public NotificationScreens(UiText text, RaceCards cards, RaceTables tables) {
        this.text = text;
        this.cards = cards;
        this.tables = tables;
    }

    public Screen reminder(SessionDto session, MeetingDto meeting, UserEntity user, OffsetDateTime now) {
        Language language = Language.from(user.getLanguage());
        DisplayOptions options = DisplayOptions.from(user);
        String gp = meeting == null ? text.get(language, "weekend") : cards.title(meeting);
        String title = RaceCards.icon(session.sessionName()) + " " + text.session(language, session.sessionName(), false)
                + " · " + gp;
        String body = cards.localTime(session.dateStart(), options, language) + "\n"
                + MessageTemplates.LOADING + " " + text.get(language, "reminder.start",
                        cards.countdown(now, session.dateStart(), language));

        var buttons = row();
        if (session.meetingKey() != null) {
            buttons.add(button(text.get(language, "weekend.open"), MEETING, "s", 0, session.meetingKey()));
        }
        ReminderType.fromSession(session.sessionName()).ifPresent(type ->
                buttons.add(button(text.get(language, "reminder.mute"), MUTE, type.code())));
        return BotScreens.screen(MessageTemplates.card(title, body, options.zoneId().getId()), buttons);
    }

    public Screen results(SessionDto session, MeetingDto meeting, UserEntity user,
                          List<SessionResultDto> results, List<DriverDto> drivers) {
        Language language = Language.from(user.getLanguage());
        String html = tables.classification(meeting, session, results, drivers, DisplayOptions.from(user),
                language, false, true);
        long meetingKey = session.meetingKey() == null ? 0 : session.meetingKey();
        return BotScreens.screen(html, row(button(text.get(language, "broadcast.full"), CLASSIFY,
                "b", 0, meetingKey, session.sessionKey(), 1)));
    }
}
