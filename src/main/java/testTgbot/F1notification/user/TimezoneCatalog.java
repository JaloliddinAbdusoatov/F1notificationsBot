package testTgbot.F1notification.user;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Country → IANA timezone catalog for Settings.
 * Countries with several zones are listed by city.
 */
public final class TimezoneCatalog {

    public static final int PAGE_SIZE = 16;

    public static final String REGION_EUROPE = "EU";
    public static final String REGION_ASIA = "AS";
    public static final String REGION_AFRICA = "AF";
    public static final String REGION_AMERICAS = "AM";
    public static final String REGION_OCEANIA = "OC";
    public static final String REGION_UTC = "UT";

    public record TimezoneOption(int id, String region, String country, String city, String zoneId) {
        public String buttonLabel() {
            if (city == null || city.isBlank()) {
                return country;
            }
            return country + " · " + city;
        }

        public String displayLabel() {
            return buttonLabel() + " (" + offsetLabel(zoneId) + ")";
        }
    }

    public record Region(String code, String title) {
    }

    public static final List<Region> REGIONS = List.of(
            new Region(REGION_EUROPE, "Europe"),
            new Region(REGION_ASIA, "Asia"),
            new Region(REGION_AFRICA, "Africa"),
            new Region(REGION_AMERICAS, "Americas"),
            new Region(REGION_OCEANIA, "Oceania"),
            new Region(REGION_UTC, "UTC")
    );

    private static final List<TimezoneOption> OPTIONS = new ArrayList<>();

    static {
        // Europe
        add(REGION_EUROPE, "Albania", "", "Europe/Tirane");
        add(REGION_EUROPE, "Andorra", "", "Europe/Andorra");
        add(REGION_EUROPE, "Austria", "", "Europe/Vienna");
        add(REGION_EUROPE, "Belarus", "", "Europe/Minsk");
        add(REGION_EUROPE, "Belgium", "", "Europe/Brussels");
        add(REGION_EUROPE, "Bosnia", "", "Europe/Sarajevo");
        add(REGION_EUROPE, "Bulgaria", "", "Europe/Sofia");
        add(REGION_EUROPE, "Croatia", "", "Europe/Zagreb");
        add(REGION_EUROPE, "Cyprus", "", "Asia/Nicosia");
        add(REGION_EUROPE, "Czechia", "", "Europe/Prague");
        add(REGION_EUROPE, "Denmark", "", "Europe/Copenhagen");
        add(REGION_EUROPE, "Estonia", "", "Europe/Tallinn");
        add(REGION_EUROPE, "Finland", "", "Europe/Helsinki");
        add(REGION_EUROPE, "France", "", "Europe/Paris");
        add(REGION_EUROPE, "Germany", "", "Europe/Berlin");
        add(REGION_EUROPE, "Greece", "", "Europe/Athens");
        add(REGION_EUROPE, "Hungary", "", "Europe/Budapest");
        add(REGION_EUROPE, "Iceland", "", "Atlantic/Reykjavik");
        add(REGION_EUROPE, "Ireland", "", "Europe/Dublin");
        add(REGION_EUROPE, "Italy", "", "Europe/Rome");
        add(REGION_EUROPE, "Kosovo", "", "Europe/Belgrade");
        add(REGION_EUROPE, "Latvia", "", "Europe/Riga");
        add(REGION_EUROPE, "Lithuania", "", "Europe/Vilnius");
        add(REGION_EUROPE, "Luxembourg", "", "Europe/Luxembourg");
        add(REGION_EUROPE, "Malta", "", "Europe/Malta");
        add(REGION_EUROPE, "Moldova", "", "Europe/Chisinau");
        add(REGION_EUROPE, "Monaco", "", "Europe/Monaco");
        add(REGION_EUROPE, "Montenegro", "", "Europe/Podgorica");
        add(REGION_EUROPE, "Netherlands", "", "Europe/Amsterdam");
        add(REGION_EUROPE, "North Macedonia", "", "Europe/Skopje");
        add(REGION_EUROPE, "Norway", "", "Europe/Oslo");
        add(REGION_EUROPE, "Poland", "", "Europe/Warsaw");
        add(REGION_EUROPE, "Portugal", "Lisbon", "Europe/Lisbon");
        add(REGION_EUROPE, "Portugal", "Azores", "Atlantic/Azores");
        add(REGION_EUROPE, "Romania", "", "Europe/Bucharest");
        add(REGION_EUROPE, "Russia", "Kaliningrad", "Europe/Kaliningrad");
        add(REGION_EUROPE, "Russia", "Moscow", "Europe/Moscow");
        add(REGION_EUROPE, "Russia", "Samara", "Europe/Samara");
        add(REGION_EUROPE, "Russia", "Yekaterinburg", "Asia/Yekaterinburg");
        add(REGION_EUROPE, "Russia", "Omsk", "Asia/Omsk");
        add(REGION_EUROPE, "Russia", "Krasnoyarsk", "Asia/Krasnoyarsk");
        add(REGION_EUROPE, "Russia", "Irkutsk", "Asia/Irkutsk");
        add(REGION_EUROPE, "Russia", "Yakutsk", "Asia/Yakutsk");
        add(REGION_EUROPE, "Russia", "Vladivostok", "Asia/Vladivostok");
        add(REGION_EUROPE, "Russia", "Magadan", "Asia/Magadan");
        add(REGION_EUROPE, "Russia", "Kamchatka", "Asia/Kamchatka");
        add(REGION_EUROPE, "Serbia", "", "Europe/Belgrade");
        add(REGION_EUROPE, "Slovakia", "", "Europe/Bratislava");
        add(REGION_EUROPE, "Slovenia", "", "Europe/Ljubljana");
        add(REGION_EUROPE, "Spain", "Madrid", "Europe/Madrid");
        add(REGION_EUROPE, "Spain", "Canary Islands", "Atlantic/Canary");
        add(REGION_EUROPE, "Sweden", "", "Europe/Stockholm");
        add(REGION_EUROPE, "Switzerland", "", "Europe/Zurich");
        add(REGION_EUROPE, "Turkey", "", "Europe/Istanbul");
        add(REGION_EUROPE, "Ukraine", "", "Europe/Kyiv");
        add(REGION_EUROPE, "United Kingdom", "", "Europe/London");
        add(REGION_EUROPE, "Vatican", "", "Europe/Vatican");

        // Asia
        add(REGION_ASIA, "Afghanistan", "", "Asia/Kabul");
        add(REGION_ASIA, "Armenia", "", "Asia/Yerevan");
        add(REGION_ASIA, "Azerbaijan", "", "Asia/Baku");
        add(REGION_ASIA, "Bahrain", "", "Asia/Bahrain");
        add(REGION_ASIA, "Bangladesh", "", "Asia/Dhaka");
        add(REGION_ASIA, "Bhutan", "", "Asia/Thimphu");
        add(REGION_ASIA, "Brunei", "", "Asia/Brunei");
        add(REGION_ASIA, "Cambodia", "", "Asia/Phnom_Penh");
        add(REGION_ASIA, "China", "", "Asia/Shanghai");
        add(REGION_ASIA, "Georgia", "", "Asia/Tbilisi");
        add(REGION_ASIA, "India", "", "Asia/Kolkata");
        add(REGION_ASIA, "Indonesia", "Jakarta", "Asia/Jakarta");
        add(REGION_ASIA, "Indonesia", "Makassar", "Asia/Makassar");
        add(REGION_ASIA, "Indonesia", "Jayapura", "Asia/Jayapura");
        add(REGION_ASIA, "Iran", "", "Asia/Tehran");
        add(REGION_ASIA, "Iraq", "", "Asia/Baghdad");
        add(REGION_ASIA, "Japan", "", "Asia/Tokyo");
        add(REGION_ASIA, "Jordan", "", "Asia/Amman");
        add(REGION_ASIA, "Kazakhstan", "", "Asia/Almaty");
        add(REGION_ASIA, "Kuwait", "", "Asia/Kuwait");
        add(REGION_ASIA, "Kyrgyzstan", "", "Asia/Bishkek");
        add(REGION_ASIA, "Laos", "", "Asia/Vientiane");
        add(REGION_ASIA, "Lebanon", "", "Asia/Beirut");
        add(REGION_ASIA, "Malaysia", "", "Asia/Kuala_Lumpur");
        add(REGION_ASIA, "Maldives", "", "Indian/Maldives");
        add(REGION_ASIA, "Mongolia", "", "Asia/Ulaanbaatar");
        add(REGION_ASIA, "Myanmar", "", "Asia/Yangon");
        add(REGION_ASIA, "Nepal", "", "Asia/Kathmandu");
        add(REGION_ASIA, "North Korea", "", "Asia/Pyongyang");
        add(REGION_ASIA, "Oman", "", "Asia/Muscat");
        add(REGION_ASIA, "Pakistan", "", "Asia/Karachi");
        add(REGION_ASIA, "Palestine", "", "Asia/Gaza");
        add(REGION_ASIA, "Philippines", "", "Asia/Manila");
        add(REGION_ASIA, "Qatar", "", "Asia/Qatar");
        add(REGION_ASIA, "Saudi Arabia", "", "Asia/Riyadh");
        add(REGION_ASIA, "Singapore", "", "Asia/Singapore");
        add(REGION_ASIA, "South Korea", "", "Asia/Seoul");
        add(REGION_ASIA, "Sri Lanka", "", "Asia/Colombo");
        add(REGION_ASIA, "Syria", "", "Asia/Damascus");
        add(REGION_ASIA, "Taiwan", "", "Asia/Taipei");
        add(REGION_ASIA, "Tajikistan", "", "Asia/Dushanbe");
        add(REGION_ASIA, "Thailand", "", "Asia/Bangkok");
        add(REGION_ASIA, "Timor-Leste", "", "Asia/Dili");
        add(REGION_ASIA, "Turkmenistan", "", "Asia/Ashgabat");
        add(REGION_ASIA, "United Arab Emirates", "", "Asia/Dubai");
        add(REGION_ASIA, "Uzbekistan", "", "Asia/Tashkent");
        add(REGION_ASIA, "Vietnam", "", "Asia/Ho_Chi_Minh");
        add(REGION_ASIA, "Yemen", "", "Asia/Aden");

        // Africa
        add(REGION_AFRICA, "Algeria", "", "Africa/Algiers");
        add(REGION_AFRICA, "Angola", "", "Africa/Luanda");
        add(REGION_AFRICA, "Benin", "", "Africa/Porto-Novo");
        add(REGION_AFRICA, "Botswana", "", "Africa/Gaborone");
        add(REGION_AFRICA, "Burkina Faso", "", "Africa/Ouagadougou");
        add(REGION_AFRICA, "Burundi", "", "Africa/Bujumbura");
        add(REGION_AFRICA, "Cameroon", "", "Africa/Douala");
        add(REGION_AFRICA, "Cape Verde", "", "Atlantic/Cape_Verde");
        add(REGION_AFRICA, "Central African Republic", "", "Africa/Bangui");
        add(REGION_AFRICA, "Chad", "", "Africa/Ndjamena");
        add(REGION_AFRICA, "Comoros", "", "Indian/Comoro");
        add(REGION_AFRICA, "Congo", "", "Africa/Brazzaville");
        add(REGION_AFRICA, "DR Congo", "Kinshasa", "Africa/Kinshasa");
        add(REGION_AFRICA, "DR Congo", "Lubumbashi", "Africa/Lubumbashi");
        add(REGION_AFRICA, "Djibouti", "", "Africa/Djibouti");
        add(REGION_AFRICA, "Egypt", "", "Africa/Cairo");
        add(REGION_AFRICA, "Equatorial Guinea", "", "Africa/Malabo");
        add(REGION_AFRICA, "Eritrea", "", "Africa/Asmara");
        add(REGION_AFRICA, "Eswatini", "", "Africa/Mbabane");
        add(REGION_AFRICA, "Ethiopia", "", "Africa/Addis_Ababa");
        add(REGION_AFRICA, "Gabon", "", "Africa/Libreville");
        add(REGION_AFRICA, "Gambia", "", "Africa/Banjul");
        add(REGION_AFRICA, "Ghana", "", "Africa/Accra");
        add(REGION_AFRICA, "Guinea", "", "Africa/Conakry");
        add(REGION_AFRICA, "Guinea-Bissau", "", "Africa/Bissau");
        add(REGION_AFRICA, "Ivory Coast", "", "Africa/Abidjan");
        add(REGION_AFRICA, "Kenya", "", "Africa/Nairobi");
        add(REGION_AFRICA, "Lesotho", "", "Africa/Maseru");
        add(REGION_AFRICA, "Liberia", "", "Africa/Monrovia");
        add(REGION_AFRICA, "Libya", "", "Africa/Tripoli");
        add(REGION_AFRICA, "Madagascar", "", "Indian/Antananarivo");
        add(REGION_AFRICA, "Malawi", "", "Africa/Blantyre");
        add(REGION_AFRICA, "Mali", "", "Africa/Bamako");
        add(REGION_AFRICA, "Mauritania", "", "Africa/Nouakchott");
        add(REGION_AFRICA, "Mauritius", "", "Indian/Mauritius");
        add(REGION_AFRICA, "Morocco", "", "Africa/Casablanca");
        add(REGION_AFRICA, "Mozambique", "", "Africa/Maputo");
        add(REGION_AFRICA, "Namibia", "", "Africa/Windhoek");
        add(REGION_AFRICA, "Niger", "", "Africa/Niamey");
        add(REGION_AFRICA, "Nigeria", "", "Africa/Lagos");
        add(REGION_AFRICA, "Rwanda", "", "Africa/Kigali");
        add(REGION_AFRICA, "Senegal", "", "Africa/Dakar");
        add(REGION_AFRICA, "Seychelles", "", "Indian/Mahe");
        add(REGION_AFRICA, "Sierra Leone", "", "Africa/Freetown");
        add(REGION_AFRICA, "Somalia", "", "Africa/Mogadishu");
        add(REGION_AFRICA, "South Africa", "", "Africa/Johannesburg");
        add(REGION_AFRICA, "South Sudan", "", "Africa/Juba");
        add(REGION_AFRICA, "Sudan", "", "Africa/Khartoum");
        add(REGION_AFRICA, "Tanzania", "", "Africa/Dar_es_Salaam");
        add(REGION_AFRICA, "Togo", "", "Africa/Lome");
        add(REGION_AFRICA, "Tunisia", "", "Africa/Tunis");
        add(REGION_AFRICA, "Uganda", "", "Africa/Kampala");
        add(REGION_AFRICA, "Zambia", "", "Africa/Lusaka");
        add(REGION_AFRICA, "Zimbabwe", "", "Africa/Harare");

        // Americas
        add(REGION_AMERICAS, "Argentina", "", "America/Argentina/Buenos_Aires");
        add(REGION_AMERICAS, "Bahamas", "", "America/Nassau");
        add(REGION_AMERICAS, "Barbados", "", "America/Barbados");
        add(REGION_AMERICAS, "Belize", "", "America/Belize");
        add(REGION_AMERICAS, "Bolivia", "", "America/La_Paz");
        add(REGION_AMERICAS, "Brazil", "Sao Paulo", "America/Sao_Paulo");
        add(REGION_AMERICAS, "Brazil", "Brasilia", "America/Sao_Paulo");
        add(REGION_AMERICAS, "Brazil", "Manaus", "America/Manaus");
        add(REGION_AMERICAS, "Brazil", "Rio Branco", "America/Rio_Branco");
        add(REGION_AMERICAS, "Brazil", "Noronha", "America/Noronha");
        add(REGION_AMERICAS, "Canada", "Halifax", "America/Halifax");
        add(REGION_AMERICAS, "Canada", "Toronto", "America/Toronto");
        add(REGION_AMERICAS, "Canada", "Winnipeg", "America/Winnipeg");
        add(REGION_AMERICAS, "Canada", "Edmonton", "America/Edmonton");
        add(REGION_AMERICAS, "Canada", "Vancouver", "America/Vancouver");
        add(REGION_AMERICAS, "Canada", "St. John's", "America/St_Johns");
        add(REGION_AMERICAS, "Chile", "Santiago", "America/Santiago");
        add(REGION_AMERICAS, "Chile", "Easter Island", "Pacific/Easter");
        add(REGION_AMERICAS, "Colombia", "", "America/Bogota");
        add(REGION_AMERICAS, "Costa Rica", "", "America/Costa_Rica");
        add(REGION_AMERICAS, "Cuba", "", "America/Havana");
        add(REGION_AMERICAS, "Dominican Republic", "", "America/Santo_Domingo");
        add(REGION_AMERICAS, "Ecuador", "", "America/Guayaquil");
        add(REGION_AMERICAS, "El Salvador", "", "America/El_Salvador");
        add(REGION_AMERICAS, "Guatemala", "", "America/Guatemala");
        add(REGION_AMERICAS, "Guyana", "", "America/Guyana");
        add(REGION_AMERICAS, "Haiti", "", "America/Port-au-Prince");
        add(REGION_AMERICAS, "Honduras", "", "America/Tegucigalpa");
        add(REGION_AMERICAS, "Jamaica", "", "America/Jamaica");
        add(REGION_AMERICAS, "Mexico", "Mexico City", "America/Mexico_City");
        add(REGION_AMERICAS, "Mexico", "Cancun", "America/Cancun");
        add(REGION_AMERICAS, "Mexico", "Tijuana", "America/Tijuana");
        add(REGION_AMERICAS, "Nicaragua", "", "America/Managua");
        add(REGION_AMERICAS, "Panama", "", "America/Panama");
        add(REGION_AMERICAS, "Paraguay", "", "America/Asuncion");
        add(REGION_AMERICAS, "Peru", "", "America/Lima");
        add(REGION_AMERICAS, "Puerto Rico", "", "America/Puerto_Rico");
        add(REGION_AMERICAS, "Suriname", "", "America/Paramaribo");
        add(REGION_AMERICAS, "Trinidad and Tobago", "", "America/Port_of_Spain");
        add(REGION_AMERICAS, "United States", "New York", "America/New_York");
        add(REGION_AMERICAS, "United States", "Chicago", "America/Chicago");
        add(REGION_AMERICAS, "United States", "Denver", "America/Denver");
        add(REGION_AMERICAS, "United States", "Los Angeles", "America/Los_Angeles");
        add(REGION_AMERICAS, "United States", "Phoenix", "America/Phoenix");
        add(REGION_AMERICAS, "United States", "Anchorage", "America/Anchorage");
        add(REGION_AMERICAS, "United States", "Honolulu", "Pacific/Honolulu");
        add(REGION_AMERICAS, "Uruguay", "", "America/Montevideo");
        add(REGION_AMERICAS, "Venezuela", "", "America/Caracas");

        // Oceania
        add(REGION_OCEANIA, "Australia", "Sydney", "Australia/Sydney");
        add(REGION_OCEANIA, "Australia", "Melbourne", "Australia/Melbourne");
        add(REGION_OCEANIA, "Australia", "Brisbane", "Australia/Brisbane");
        add(REGION_OCEANIA, "Australia", "Adelaide", "Australia/Adelaide");
        add(REGION_OCEANIA, "Australia", "Perth", "Australia/Perth");
        add(REGION_OCEANIA, "Australia", "Darwin", "Australia/Darwin");
        add(REGION_OCEANIA, "Australia", "Hobart", "Australia/Hobart");
        add(REGION_OCEANIA, "Fiji", "", "Pacific/Fiji");
        add(REGION_OCEANIA, "New Zealand", "", "Pacific/Auckland");
        add(REGION_OCEANIA, "Papua New Guinea", "", "Pacific/Port_Moresby");
        add(REGION_OCEANIA, "Samoa", "", "Pacific/Apia");
        add(REGION_OCEANIA, "Solomon Islands", "", "Pacific/Guadalcanal");
        add(REGION_OCEANIA, "Tonga", "", "Pacific/Tongatapu");
        add(REGION_OCEANIA, "Vanuatu", "", "Pacific/Efate");

        add(REGION_UTC, "UTC", "", "UTC");
    }

    private TimezoneCatalog() {
    }

    public static List<TimezoneOption> byRegion(String region) {
        return OPTIONS.stream().filter(o -> o.region().equals(region)).toList();
    }

    public static Optional<TimezoneOption> byId(int id) {
        return OPTIONS.stream().filter(o -> o.id() == id).findFirst();
    }

    public static Optional<Region> region(String code) {
        return REGIONS.stream().filter(r -> r.code().equals(code)).findFirst();
    }

    public static String regionTitle(String code) {
        return region(code).map(Region::title).orElse(code);
    }

    public static int pageCount(String region) {
        int size = byRegion(region).size();
        return Math.max(1, (size + PAGE_SIZE - 1) / PAGE_SIZE);
    }

    public static List<TimezoneOption> page(String region, int page) {
        List<TimezoneOption> all = byRegion(region);
        int safePage = Math.min(Math.max(page, 0), pageCount(region) - 1);
        int from = safePage * PAGE_SIZE;
        int to = Math.min(from + PAGE_SIZE, all.size());
        return all.subList(from, to);
    }

    public static String labelForZoneId(String zoneId) {
        if (zoneId == null || zoneId.isBlank()) {
            return "UTC";
        }
        return OPTIONS.stream()
                .filter(o -> o.zoneId().equals(zoneId))
                .map(TimezoneOption::displayLabel)
                .findFirst()
                .orElse(zoneId + " (" + offsetLabel(zoneId) + ")");
    }

    public static ZoneId zoneOrUtc(String zoneId) {
        try {
            return ZoneId.of(zoneId != null ? zoneId : "UTC");
        } catch (Exception e) {
            return ZoneId.of("UTC");
        }
    }

    public static String offsetLabel(String zoneId) {
        try {
            ZoneOffset offset = ZoneId.of(zoneId).getRules().getOffset(Instant.now());
            if (offset.getTotalSeconds() == 0) {
                return "UTC";
            }
            return "UTC" + offset.getId();
        } catch (Exception e) {
            return "UTC";
        }
    }

    private static void add(String region, String country, String city, String zoneId) {
        try {
            ZoneId.of(zoneId);
        } catch (Exception e) {
            return;
        }
        OPTIONS.add(new TimezoneOption(OPTIONS.size(), region, country, city, zoneId));
    }
}
