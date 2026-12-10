package testTgbot.F1notification.bot;

import java.util.Locale;

public enum Language {
    UZ("uz", "🇺🇿 O‘zbekcha"),
    RU("ru", "🇷🇺 Русский"),
    EN("en", "🇬🇧 English");

    private final Locale locale;
    private final String label;

    Language(String code, String label) {
        this.locale = Locale.forLanguageTag(code);
        this.label = label;
    }

    public Locale locale() { return locale; }
    public String code() { return locale.getLanguage(); }
    public String label() { return label; }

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
