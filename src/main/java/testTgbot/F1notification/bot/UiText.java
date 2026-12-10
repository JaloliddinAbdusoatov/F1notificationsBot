package testTgbot.F1notification.bot;

import org.springframework.context.MessageSource;
import org.springframework.stereotype.Component;

@Component
public class UiText {
    private final MessageSource messages;

    public UiText(MessageSource messages) {
        this.messages = messages;
    }

    public String get(Language language, String key, Object... arguments) {
        return messages.getMessage(key, arguments, language.locale());
    }

    public String session(Language language, String name, boolean compact) {
        String key = switch (name == null ? "" : name) {
            case "Race" -> "race";
            case "Qualifying" -> "qualifying";
            case "Sprint" -> "sprint";
            case "Sprint Qualifying", "Sprint Shootout" -> "sprintq";
            case "Practice 1" -> "fp1";
            case "Practice 2" -> "fp2";
            case "Practice 3" -> "fp3";
            default -> "other";
        };
        return get(language, (compact ? "short." : "session.") + key);
    }
}
