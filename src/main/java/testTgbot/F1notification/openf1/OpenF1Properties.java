package testTgbot.F1notification.openf1;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "openf1")
public record OpenF1Properties(String baseUrl) {
}