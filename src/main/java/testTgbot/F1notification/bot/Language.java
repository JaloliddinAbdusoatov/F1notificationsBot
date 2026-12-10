package testTgbot.F1notification.bot;

import java.util.Locale;

public enum Language {
    UZ("uz"), RU("ru"), EN("en");

    private final Locale locale;

    Language(String code) {
        this.locale = Locale.forLanguageTag(code);
    }

    public Locale locale() { return locale; }
    public String code() { return locale.getLanguage(); }

    public static Language from(String code) {
        for (Language language : values()) {
            if (language.code().equalsIgnoreCase(code)) {
                return language;
            }
        }
        return EN;
    }

    public static boolean supports(String code) {
        return from(code).code().equalsIgnoreCase(code);
    }
}
