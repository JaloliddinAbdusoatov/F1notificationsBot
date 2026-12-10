package testTgbot.F1notification.bot;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class HtmlTests {

    @Test
    void escapesAllDynamicValuesInCardsAndTables() {
        String html = MessageTemplates.table("A & B <GP>", "By <User>", "1 <LEC> & team", "Zone > UTC");
        assertThat(html).isEqualTo("<b>A &amp; B &lt;GP&gt;</b>\n\nBy &lt;User&gt;\n\n"
                + "<pre>1 &lt;LEC&gt; &amp; team</pre>\n\n<i>Zone &gt; UTC</i>");
    }

    @Test
    void splitsOnCompleteLinesAndReopensMonospaceFormatting() {
        String rows = IntStream.range(0, 160)
                .mapToObj(i -> i + " LET  Team     +0.128 " + "a".repeat(35))
                .collect(Collectors.joining("\n"));
        List<String> chunks = Html.split("<pre>" + rows + "</pre>");
        assertThat(chunks).hasSizeGreaterThan(1).allSatisfy(chunk -> {
            assertThat(chunk.length()).isLessThanOrEqualTo(4096);
            assertThat(chunk).startsWith("<pre>").endsWith("</pre>");
        });
        assertThat(chunks.subList(0, chunks.size() - 1)).allMatch(chunk -> chunk.endsWith("\n</pre>"));
        assertThat(chunks.stream().map(chunk -> chunk.substring(5, chunk.length() - 6))
                .collect(Collectors.joining())).isEqualTo(rows);
    }

    @Test
    void wrapsOversizedSingleLineWithoutSplittingEntitiesOrEmoji() {
        String escaped = Html.escape("🏁 &<".repeat(1300));
        var chunks = Html.split("<b>" + escaped + "</b>");
        assertThat(chunks).hasSizeGreaterThan(1).allSatisfy(chunk -> {
            assertThat(chunk.length()).isLessThanOrEqualTo(4096);
            assertThat(chunk).startsWith("<b>").endsWith("</b>");
            assertThat(chunk.replace("&amp;", "").replace("&lt;", "")).doesNotContain("&");
            assertThat(Character.isLowSurrogate(chunk.charAt(3))).isFalse();
            assertThat(Character.isHighSurrogate(chunk.charAt(chunk.length() - 5))).isFalse();
        });
        assertThat(chunks.stream().map(chunk -> chunk.substring(3, chunk.length() - 4))
                .collect(Collectors.joining())).isEqualTo(escaped);
    }
}
