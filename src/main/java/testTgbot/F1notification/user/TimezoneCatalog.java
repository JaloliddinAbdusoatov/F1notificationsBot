package testTgbot.F1notification.user;

import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Curated timezones for Settings (callback_data must stay short).
 */
public final class TimezoneCatalog {

    public static final Map<String, String> OPTIONS = new LinkedHashMap<>();

    static {
        OPTIONS.put("UTC", "UTC");
        OPTIONS.put("UZT", "Asia/Tashkent");
        OPTIONS.put("MSK", "Europe/Moscow");
        OPTIONS.put("CET", "Europe/Berlin");
        OPTIONS.put("LON", "Europe/London");
        OPTIONS.put("IST", "Europe/Istanbul");
        OPTIONS.put("DXB", "Asia/Dubai");
        OPTIONS.put("SIN", "Asia/Singapore");
        OPTIONS.put("TYO", "Asia/Tokyo");
        OPTIONS.put("SYD", "Australia/Sydney");
        OPTIONS.put("NYC", "America/New_York");
        OPTIONS.put("LAX", "America/Los_Angeles");
        OPTIONS.put("SAO", "America/Sao_Paulo");
    }

    private TimezoneCatalog() {
    }

    public static String labelForZoneId(String zoneId) {
        return OPTIONS.entrySet().stream()
                .filter(e -> e.getValue().equals(zoneId))
                .map(e -> e.getKey() + " (" + e.getValue() + ")")
                .findFirst()
                .orElse(zoneId);
    }

    public static ZoneId zoneOrUtc(String zoneId) {
        try {
            return ZoneId.of(zoneId != null ? zoneId : "UTC");
        } catch (Exception e) {
            return ZoneId.of("UTC");
        }
    }
}
