package testTgbot.F1notification.bot;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

public record CallbackData(Action action, List<String> arguments) {

    public enum Action {
        HOME("h", 0), NEXT("n", 0), LIVE("l", 0), HELP("help", 0),
        LIST("ls", 2), MEETING("gp", 3), CLASSIFY("rs", 5), STANDINGS("st", 2),
        CIRCUITS("cl", 1), CIRCUIT("ci", 3), PREFS("p", 0), NOOP("x", 0),
        ZONE("tz", 2), REGION("tr", 1), SAVE_ZONE("ts", 2),
        REMINDER_TIME("rt", 0), SAVE_TIME("rts", 1), TOGGLE("nt", 1), MUTE("nm", 1),
        FAVORITES("f", 2), SAVE_DRIVER("fd", 1), SAVE_TEAM("ft", 1), CLEAR("fc", 0),
        LANGUAGES("lng", 1), SAVE_LANGUAGE("lns", 2);

        private final String code;
        private final int arity;

        Action(String code, int arity) {
            this.code = code;
            this.arity = arity;
        }
    }

    private static final int MAX_BYTES = 64;
    private static final Pattern ARGUMENT = Pattern.compile("[a-zA-Z0-9_-]+");

    public CallbackData {
        arguments = List.copyOf(arguments);
        if (arguments.size() != action.arity || arguments.stream().anyMatch(value -> !ARGUMENT.matcher(value).matches())) {
            throw new IllegalArgumentException("Malformed callback arguments");
        }
    }

    public static CallbackData of(Action action, Object... arguments) {
        var data = new CallbackData(action, Arrays.stream(arguments).map(Object::toString).toList());
        data.encode();
        return data;
    }

    public String encode() {
        String value = "1:" + action.code + (arguments.isEmpty() ? "" : ":" + String.join(":", arguments));
        if (value.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            throw new IllegalArgumentException("Callback exceeds 64 bytes");
        }
        return value;
    }

    public static Optional<CallbackData> parse(String value) {
        if (value == null || value.length() > MAX_BYTES || value.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            return Optional.empty();
        }
        String[] parts = value.split(":", -1);
        if (parts.length < 2 || !"1".equals(parts[0])) {
            return Optional.empty();
        }
        return Arrays.stream(Action.values()).filter(action -> action.code.equals(parts[1])).findFirst()
                .flatMap(action -> {
                    try {
                        return Optional.of(new CallbackData(action, Arrays.asList(parts).subList(2, parts.length)));
                    } catch (IllegalArgumentException e) {
                        return Optional.empty();
                    }
                });
    }

    public String arg(int index) { return arguments.get(index); }
    public int number(int index) { return Integer.parseInt(arg(index)); }
    public long key(int index) { return Long.parseLong(arg(index)); }
    public boolean is(int index, String value) { return value.equals(arg(index)); }
}
