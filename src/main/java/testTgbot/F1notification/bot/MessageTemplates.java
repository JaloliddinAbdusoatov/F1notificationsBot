package testTgbot.F1notification.bot;

public final class MessageTemplates {

    public static final String RACE = "🏁";
    public static final String QUALIFYING = "⏱";
    public static final String SPRINT = "🏎";
    public static final String REMINDER = "🔔";
    public static final String FAVORITE = "⭐";
    public static final String LOADING = "⏳";
    public static final String BACK = "⬅️";
    public static final String SCHEDULE = "📅";
    public static final String RESULTS = "🏆";
    public static final String STANDINGS = "📊";
    public static final String CIRCUIT = "🗺";
    public static final String SETTINGS = "⚙️";
    public static final String YES = "✅";
    public static final String NO = "❌";
    public static final String GOLD = "🥇";
    public static final String SILVER = "🥈";
    public static final String BRONZE = "🥉";

    private MessageTemplates() {
    }

    public static String plain(String message) {
        String[] lines = message.split("\n", 2);
        return card(lines[0], lines.length == 2 ? lines[1].stripLeading() : "", "");
    }

    public static String card(String title, String body, String footer) {
        return compose(title, Html.escape(body), footer);
    }

    public static String table(String title, String introduction, String rows, String footer) {
        String body = introduction.isBlank() ? "" : Html.escape(introduction) + "\n\n";
        return compose(title, body + "<pre>" + Html.escape(rows) + "</pre>", footer);
    }

    private static String compose(String title, String body, String footer) {
        StringBuilder message = new StringBuilder("<b>").append(Html.escape(title)).append("</b>");
        if (!body.isBlank()) {
            message.append("\n\n").append(body);
        }
        if (!footer.isBlank()) {
            message.append("\n\n<i>").append(Html.escape(footer)).append("</i>");
        }
        return message.toString();
    }
}
