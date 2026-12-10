package testTgbot.F1notification.openf1;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "openf1")
public record OpenF1Properties(String baseUrl, CacheSettings cache) {
    public record CacheSettings(Duration scheduleTtl, Duration standingsTtl, Duration resultsTtl) {
    }
}