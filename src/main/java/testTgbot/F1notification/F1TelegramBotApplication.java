package testTgbot.F1notification;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Main Spring Boot application for the F1 Telegram bot.
 *
 * {@code @EnableScheduling} enables {@code @Scheduled} methods for automatic reminders.
 * {@code @ConfigurationPropertiesScan} picks up {@code bot.*} and {@code openf1.*} properties.
 */
@SpringBootApplication
@EnableScheduling
@ConfigurationPropertiesScan
public class F1TelegramBotApplication {

    public static void main(String[] args) {
        SpringApplication.run(F1TelegramBotApplication.class, args);
    }
}
