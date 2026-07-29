package testTgbot.F1notification.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;

/**
 * Binds "bot.*" properties from application.yml, e.g.:
 *   bot.token=...
 *   bot.username=...
 *   bot.reminder-minutes-before=60
 */
@Validated
@ConfigurationProperties(prefix = "bot")
public record BotProperties(
        @NotBlank String token,
        @NotBlank String username,
        int reminderMinutesBefore
) {
}
