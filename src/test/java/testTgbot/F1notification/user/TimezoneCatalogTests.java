package testTgbot.F1notification.user;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class TimezoneCatalogTests {

    @Test
    void keepsSupportedIanaIdsAndFallsBackToUtc() {
        assertThat(TimezoneCatalog.zoneOrUtc("Asia/Tashkent")).isEqualTo(ZoneId.of("Asia/Tashkent"));
        assertThat(TimezoneCatalog.zoneOrUtc("bad-zone")).isEqualTo(ZoneId.of("UTC"));
        assertThat(TimezoneCatalog.zoneOrUtc(null)).isEqualTo(ZoneId.of("UTC"));
    }

    @Test
    void usesLocalClockRulesAcrossDaylightSavingChanges() {
        var berlin = TimezoneCatalog.zoneOrUtc("Europe/Berlin").getRules();
        assertThat(berlin.getOffset(Instant.parse("2026-01-01T12:00:00Z"))).isEqualTo(ZoneOffset.ofHours(1));
        assertThat(berlin.getOffset(Instant.parse("2026-07-01T12:00:00Z"))).isEqualTo(ZoneOffset.ofHours(2));
    }
}
