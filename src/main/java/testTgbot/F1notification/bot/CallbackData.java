package testTgbot.F1notification.bot;

/**
 * Compact callback_data helpers (Telegram limit: 64 bytes).
 */
public final class CallbackData {

    public static final String SCH = "sch:";      // schedule meeting detail
    public static final String RES = "res:";      // race results
    public static final String QUA = "qua:";      // qualifying results
    public static final String CIR = "cir:";      // circuit detail
    public static final String SET_TZ = "setz:";  // timezone code
    public static final String SET_NR = "setnr";  // toggle notify race
    public static final String SET_NQ = "setnq";  // toggle notify quali
    public static final String SET_NS = "setns";  // toggle notify sprint
    public static final String SET_FD = "setfd:"; // favorite driver number
    public static final String SET_FT = "setft:"; // favorite team index
    public static final String SET_FC = "setfc";  // clear favorites
    public static final String SET_RM = "setrm:"; // reminder minutes
    public static final String SET_NOTIF = "setn"; // open notifications panel
    public static final String SET_TZ_MENU = "sett"; // open timezone panel

    private CallbackData() {
    }

    public static String schedule(long meetingKey) {
        return SCH + meetingKey;
    }

    public static String results(long meetingKey) {
        return RES + meetingKey;
    }

    public static String quali(long meetingKey) {
        return QUA + meetingKey;
    }

    public static String circuit(int circuitKey) {
        return CIR + circuitKey;
    }

    public static String timezone(String code) {
        return SET_TZ + code;
    }

    public static String reminderMinutes(int minutes) {
        return SET_RM + minutes;
    }

    public static String favoriteDriver(int number) {
        return SET_FD + number;
    }

    public static String favoriteTeam(int index) {
        return SET_FT + index;
    }
}
