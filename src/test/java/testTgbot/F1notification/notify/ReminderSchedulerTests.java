package testTgbot.F1notification.notify;

import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class ReminderSchedulerTests {

    private final OffsetDateTime start = OffsetDateTime.parse("2026-12-06T14:00:00Z");

    @Test
    void includesTheDueTimeAndCatchUpButExcludesTheSessionStart() {
        assertThat(ReminderScheduler.isDueForUser(start, start.minusMinutes(15).minusNanos(1), 15)).isFalse();
        assertThat(ReminderScheduler.isDueForUser(start, start.minusMinutes(15), 15)).isTrue();
        assertThat(ReminderScheduler.isDueForUser(start, start.minusMinutes(3), 15)).isTrue();
        assertThat(ReminderScheduler.isDueForUser(start, start.minusNanos(1), 15)).isTrue();
        assertThat(ReminderScheduler.isDueForUser(start, start, 15)).isFalse();
        assertThat(ReminderScheduler.isDueForUser(start, start.plusMinutes(1), 15)).isFalse();
    }

    @Test
    void clampsLegacyNonPositiveLeadToOneMinute() {
        assertThat(ReminderScheduler.isDueForUser(start, start.minusSeconds(61), 0)).isFalse();
        assertThat(ReminderScheduler.isDueForUser(start, start.minusMinutes(1), 0)).isTrue();
    }
}
