package testTgbot.F1notification.bot;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.telegram.telegrambots.meta.api.methods.commands.SetMyCommands;
import org.telegram.telegrambots.meta.api.methods.description.SetMyDescription;
import org.telegram.telegrambots.meta.api.methods.description.SetMyShortDescription;
import org.telegram.telegrambots.meta.api.objects.commands.BotCommand;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.generics.TelegramClient;
import testTgbot.F1notification.notify.TelegramNotifier;

import java.util.List;

@Slf4j
@Component
@ConditionalOnProperty(prefix = "telegrambots", name = "enabled", havingValue = "true", matchIfMissing = true)
public class BotCommandMenu {
    private static final List<String> COMMANDS = List.of("start", "next", "schedule", "results", "standings",
            "circuits", "settings", "help");

    private final TelegramClient client;
    private final UiText text;

    public BotCommandMenu(TelegramNotifier notifier, UiText text) {
        this.client = notifier.client();
        this.text = text;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void register() {
        for (Language language : Language.values()) {
            String code = language == Language.EN ? null : language.code();
            var commands = COMMANDS.stream()
                    .map(command -> new BotCommand(command, text.get(language, "command." + command))).toList();
            submit(language, () -> client.execute(SetMyCommands.builder().commands(commands).languageCode(code).build()));
            submit(language, () -> client.execute(SetMyShortDescription.builder().languageCode(code)
                    .shortDescription(text.get(language, "description.short")).build()));
            submit(language, () -> client.execute(SetMyDescription.builder().languageCode(code)
                    .description(text.get(language, "description.long")).build()));
        }
    }

    private void submit(Language language, Registration action) {
        try {
            action.run();
        } catch (TelegramApiException e) {
            log.warn("Telegram command metadata could not be registered for {}", language.code(), e);
        }
    }

    @FunctionalInterface
    private interface Registration {
        void run() throws TelegramApiException;
    }
}
