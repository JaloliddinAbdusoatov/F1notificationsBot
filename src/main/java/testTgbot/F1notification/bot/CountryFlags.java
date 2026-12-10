package testTgbot.F1notification.bot;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public final class CountryFlags {

    private static final Map<String, String> CODES = names();

    private CountryFlags() {
    }

    public static String from(String country) {
        String code = country == null ? null : CODES.get(country.strip().toLowerCase(Locale.ROOT));
        return code == null ? MessageTemplates.RACE
                : new String(new int[]{0x1F1E6 + code.charAt(0) - 'A', 0x1F1E6 + code.charAt(1) - 'A'}, 0, 2);
    }

    private static Map<String, String> names() {
        Map<String, String> names = new HashMap<>();
        for (String code : Locale.getISOCountries()) {
            Locale country = new Locale("", code);
            names.put(code.toLowerCase(Locale.ROOT), code);
            names.put(country.getDisplayCountry(Locale.ENGLISH).toLowerCase(Locale.ROOT), code);
            names.put(country.getISO3Country().toLowerCase(Locale.ROOT), code);
        }
        names.putAll(Map.of("uk", "GB", "great britain", "GB", "usa", "US",
                "uae", "AE", "south korea", "KR", "the netherlands", "NL"));
        return Map.copyOf(names);
    }
}
