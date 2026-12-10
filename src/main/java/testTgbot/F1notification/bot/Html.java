package testTgbot.F1notification.bot;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

public final class Html {

    private static final int LIMIT = 4096;
    // Reserve space to close and reopen the small set of tags produced by MessageTemplates.
    private static final int CONTENT_LIMIT = LIMIT - 24;
    private static final Pattern TOKEN = Pattern.compile("</?(?:b|i|pre)>|&(?:amp|lt|gt);|.", Pattern.DOTALL);

    private Html() {
    }

    public static String escape(String text) {
        return text == null ? "" : text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /** Packs complete lines first. An oversized line is wrapped without splitting an entity or code point. */
    public static List<String> split(String html) {
        if (html.length() <= LIMIT) {
            return List.of(html);
        }
        List<String> parts = new ArrayList<>();
        StringBuilder chunk = new StringBuilder();
        ArrayDeque<String> tags = new ArrayDeque<>();
        for (String line : html.split("(?<=\\n)")) {
            if (line.length() <= CONTENT_LIMIT && chunk.length() + line.length() > CONTENT_LIMIT) {
                flush(parts, chunk, tags);
            }
            var match = TOKEN.matcher(line);
            while (match.find()) {
                String token = match.group();
                if (chunk.length() + token.length() > CONTENT_LIMIT) {
                    flush(parts, chunk, tags);
                }
                chunk.append(token);
                if (token.startsWith("</")) {
                    tags.removeLast();
                } else if (token.startsWith("<") && token.endsWith(">")) {
                    tags.addLast(token.substring(1, token.length() - 1));
                }
            }
        }
        parts.add(chunk.toString());
        return List.copyOf(parts);
    }

    private static void flush(List<String> parts, StringBuilder chunk, ArrayDeque<String> tags) {
        var closing = tags.descendingIterator();
        while (closing.hasNext()) {
            chunk.append("</").append(closing.next()).append('>');
        }
        parts.add(chunk.toString());
        chunk.setLength(0);
        for (String tag : tags) {
            chunk.append('<').append(tag).append('>');
        }
    }
}
