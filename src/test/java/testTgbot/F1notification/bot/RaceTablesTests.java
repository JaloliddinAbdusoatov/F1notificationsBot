package testTgbot.F1notification.bot;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.ResourceBundleMessageSource;
import testTgbot.F1notification.openf1.OpenF1Client;
import testTgbot.F1notification.openf1.dto.*;
import testTgbot.F1notification.user.DisplayOptions;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class RaceTablesTests {

    private final ObjectMapper json = new ObjectMapper();

    @Test
    void columnsAlignRegardlessOfTeamLengthAndFavoriteMarker() {
        DisplayOptions options = new DisplayOptions(ZoneId.of("UTC"), 44, "A & B");
        var first = new SessionResultDto(44, 4, false, false, false, null, json.getNodeFactory().numberNode(1.25), null);
        var second = new SessionResultDto(55, 5, true, false, false, null, null, null);
        var oldTeam = new DriverDto(44, "Driver", "HAM", "A & B");
        var longTeam = new DriverDto(55, "Driver", "SAI", "A very long constructor name");

        String one = RaceTables.resultRow(first, oldTeam, options, false);
        String two = RaceTables.resultRow(second, longTeam, options, false);
        assertThat(one.indexOf("HAM")).isEqualTo(two.indexOf("SAI"));
        assertThat(one.indexOf("A & B")).isEqualTo(two.indexOf("A very"));
        assertThat(one.indexOf("+1.250")).isEqualTo(two.indexOf("DNF"));
        assertThat(one).endsWith("⭐");
        assertThat(two).endsWith("DNF");
    }

    @Test
    void showsBestQualifyingLapAndDeepestPublishedSegment() throws Exception {
        var result = new SessionResultDto(44, 1, false, false, false,
                json.readTree("[80.111,79.432,null]"), json.readTree("[0,0,0.18]"), null);
        assertThat(RaceTables.pace(result, true)).isEqualTo("1:19.432 Q3");
        assertThat(RaceTables.pace(new SessionResultDto(55, null, false, true, false, null, null, null), true))
                .isEqualTo("DNS");
        assertThat(RaceTables.pace(new SessionResultDto(55, null, false, false, true, null, null, null), false))
                .isEqualTo("DSQ");
    }

    @Test
    void displaysLocalizedTopTenPodiumAndEscapesSourceData() {
        var text = texts();
        var formatter = new RaceTables(mock(OpenF1Client.class), text);
        var time = OffsetDateTime.parse("2026-12-06T14:00:00Z");
        var gp = new MeetingDto(11L, "GP <Test>", "United Kingdom", 4, "Circuit", "", "", time, 2026);
        var session = new SessionDto(12L, 11L, "Race", "Race", "United Kingdom", "", "", time,
                time.plusHours(2), false, 2026);
        List<SessionResultDto> results = IntStream.rangeClosed(1, 12)
                .mapToObj(n -> new SessionResultDto(n, n, false, false, false, null, null, null)).toList();
        List<DriverDto> drivers = IntStream.rangeClosed(1, 12)
                .mapToObj(n -> new DriverDto(n, "Driver " + n, String.format("D%02d", n), "A & B")).toList();
        String top = formatter.classification(gp, session, results, drivers, DisplayOptions.defaults(), Language.UZ, false, true);
        assertThat(top).contains("🇬🇧", "GP &lt;Test&gt;", "Poyga", "Podium", "🥇 D01", "🥈 D02", "🥉 D03", "A &amp; B", "D10")
                .doesNotContain("D11", "D12");
        assertThat(formatter.classification(gp, session, results, drivers, DisplayOptions.defaults(), Language.RU, true, false))
                .contains("Гонка", "D11", "D12");
    }

    static UiText texts() {
        var messages = new ResourceBundleMessageSource();
        messages.setBasename("messages");
        messages.setDefaultEncoding("UTF-8");
        return new UiText(messages);
    }
}
