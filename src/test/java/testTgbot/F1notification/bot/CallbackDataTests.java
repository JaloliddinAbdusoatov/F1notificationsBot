package testTgbot.F1notification.bot;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.*;
import static testTgbot.F1notification.bot.CallbackData.Action.*;

class CallbackDataTests {
    @Test
    void roundTripsLongIdsModeAndPageWithoutChatState() {
        var data = CallbackData.of(CLASSIFY, "r", Integer.MAX_VALUE, Long.MAX_VALUE, Long.MAX_VALUE, 1);
        assertThat(CallbackData.parse(data.encode())).contains(data);
        assertThat(data.key(2)).isEqualTo(Long.MAX_VALUE);
        assertThat(data.number(1)).isEqualTo(Integer.MAX_VALUE);
        assertThat(data.is(4, "1")).isTrue();
        assertThat(data.encode().getBytes(StandardCharsets.UTF_8).length).isLessThanOrEqualTo(64);
    }

    @Test
    void accepts64BytesAndRejectsOversizeMalformedAndWrongVersion() {
        String token = "a".repeat(59);
        String encoded = CallbackData.of(SAVE_TEAM, token).encode();
        assertThat(encoded.getBytes(StandardCharsets.UTF_8)).hasSize(64);
        assertThat(CallbackData.parse(encoded)).contains(CallbackData.of(SAVE_TEAM, token));
        assertThatThrownBy(() -> CallbackData.of(SAVE_TEAM, token + "a")).isInstanceOf(IllegalArgumentException.class);
        assertThat(CallbackData.parse(encoded + "a")).isEmpty();
        assertThat(CallbackData.parse("1:ft:🏁")).isEmpty();
        assertThat(CallbackData.parse("1:rs:r:0:12")).isEmpty();
        assertThat(CallbackData.parse("1:ls:s:")).isEmpty();
        assertThat(CallbackData.parse("2:h")).isEmpty();
    }

    @Test
    void paginatesAtEightEntriesAndClampsStalePageNumbers() {
        var rows = java.util.stream.IntStream.range(0, 17).boxed().toList();
        assertThat(KeyboardFactory.page(rows, 0).items()).hasSize(8);
        assertThat(KeyboardFactory.page(rows, 1).items()).hasSize(8);
        assertThat(KeyboardFactory.page(rows, 100).items()).containsExactly(16);
    }
}
