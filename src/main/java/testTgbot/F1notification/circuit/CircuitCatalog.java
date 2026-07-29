package testTgbot.F1notification.circuit;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Static catalog of 2026 season circuits (keyed by circuit_key).
 */
public final class CircuitCatalog {

    private static final Map<Integer, CircuitProfile> BY_KEY = new LinkedHashMap<>();

    static {
        add(10, "Albert Park", "Australia", "Melbourne", 5.278, 1953, "Temporary - Street",
                "Charles Leclerc", "1:19.813", "24.03.2024");
        add(49, "Shanghai International Circuit", "China", "Shanghai", 5.451, 2004, "Permanent",
                "Michael Schumacher", "1:32.238", "26.09.2004");
        add(46, "Suzuka International Racing Course", "Japan", "Suzuka", 5.807, 1962, "Permanent",
                "Lewis Hamilton", "1:30.983", "13.10.2019");
        add(63, "Bahrain International Circuit", "Bahrain", "Sakhir", 5.412, 2002, "Permanent",
                "Pedro de la Rosa", "1:31.447", "14.04.2005");
        add(149, "Jeddah Corniche Circuit", "Saudi Arabia", "Jeddah", 6.174, 2021, "Temporary - Street",
                "Lewis Hamilton", "1:30.734", "05.12.2021");
        add(151, "Miami International Autodrome", "United States", "Miami Gardens", 5.412, 2022, "Temporary - Street",
                "Max Verstappen", "1:29.708", "07.05.2023");
        add(23, "Circuit Gilles Villeneuve", "Canada", "Montréal", 4.361, 1978, "Permanent",
                "Valtteri Bottas", "1:13.078", "09.06.2019");
        add(22, "Circuit de Monaco", "Monaco", "Monte Carlo", 3.337, 1929, "Temporary - Street",
                "Lewis Hamilton", "1:12.909", "23.05.2021");
        add(15, "Circuit de Barcelona-Catalunya", "Spain", "Barcelona", 4.657, 1991, "Permanent",
                "Max Verstappen", "1:16.330", "04.06.2023");
        add(19, "Red Bull Ring", "Austria", "Spielberg", 4.318, 1969, "Permanent",
                "Carlos Sainz", "1:05.619", "05.07.2020");
        add(2, "Silverstone Circuit", "United Kingdom", "Silverstone", 5.891, 1948, "Permanent",
                "Max Verstappen", "1:27.097", "02.08.2020");
        add(7, "Circuit de Spa-Francorchamps", "Belgium", "Spa-Francorchamps", 7.004, 1921, "Temporary - Road",
                "Valtteri Bottas", "1:46.286", "26.08.2018");
        add(4, "Hungaroring", "Hungary", "Budapest", 4.381, 1986, "Permanent",
                "Lewis Hamilton", "1:16.627", "19.07.2020");
        add(55, "Circuit Zandvoort", "Netherlands", "Zandvoort", 4.259, 1948, "Permanent",
                "Lewis Hamilton", "1:11.097", "05.09.2021");
        add(39, "Autodromo Nazionale Monza", "Italy", "Monza", 5.793, 1922, "Permanent",
                "Rubens Barrichello", "1:21.046", "12.09.2004");
        add(153, "Madring", "Spain", "Madrid", 0, 2026, "Temporary - Street",
                null, null, null);
        add(144, "Baku City Circuit", "Azerbaijan", "Baku", 6.003, 2016, "Temporary - Street",
                "Charles Leclerc", "1:43.009", "28.04.2019");
        add(61, "Marina Bay Street Circuit", "Singapore", "Marina Bay", 4.940, 2008, "Temporary - Street",
                "Lewis Hamilton", "1:35.867", "17.09.2023");
        add(9, "Circuit of The Americas", "United States", "Austin", 5.513, 2012, "Permanent",
                "Charles Leclerc", "1:36.169", "03.11.2019");
        add(65, "Autódromo Hermanos Rodríguez", "Mexico", "Mexico City", 4.304, 1962, "Permanent",
                "Valtteri Bottas", "1:17.774", "07.11.2021");
        add(14, "Autódromo José Carlos Pace (Interlagos)", "Brazil", "São Paulo", 4.309, 1940, "Permanent",
                "Valtteri Bottas", "1:10.540", "11.11.2018");
        add(152, "Las Vegas Strip Circuit", "United States", "Las Vegas", 6.201, 2023, "Temporary - Street",
                "Oscar Piastri", "1:35.490", "18.11.2023");
        add(150, "Lusail International Circuit", "Qatar", "Lusail", 5.419, 2004, "Permanent",
                "Max Verstappen", "1:24.319", "08.10.2023");
        add(70, "Yas Marina Circuit", "United Arab Emirates", "Yas Marina", 5.281, 2009, "Permanent",
                "Max Verstappen", "1:26.103", "12.12.2021");
    }

    private CircuitCatalog() {
    }

    private static void add(int key, String name, String country, String location, double lengthKm,
                            Integer yearBuilt, String type, String driver, String time, String date) {
        BY_KEY.put(key, new CircuitProfile(key, name, country, location, lengthKm, yearBuilt, type,
                driver, time, date));
    }

    public static Optional<CircuitProfile> findByKey(int circuitKey) {
        return Optional.ofNullable(BY_KEY.get(circuitKey));
    }

    public static Collection<CircuitProfile> all() {
        return BY_KEY.values();
    }
}
