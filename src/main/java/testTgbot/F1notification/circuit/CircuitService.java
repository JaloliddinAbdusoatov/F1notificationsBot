package testTgbot.F1notification.circuit;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import testTgbot.F1notification.openf1.OpenF1Client;
import testTgbot.F1notification.openf1.dto.MeetingDto;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

@Slf4j
@Service
public class CircuitService {

    private final OpenF1Client openF1Client;

    public CircuitService(OpenF1Client openF1Client) {
        this.openF1Client = openF1Client;
    }

    /** Unique circuits for the current season (from GP meetings). */
    public List<CircuitSummary> getSeasonCircuits() {
        List<MeetingDto> meetings = openF1Client.getRaceMeetings(OffsetDateTime.now().getYear());
        Map<Integer, CircuitSummary> byKey = new LinkedHashMap<>();

        for (MeetingDto m : meetings) {
            if (m.circuitKey() == null) {
                continue;
            }
            byKey.putIfAbsent(m.circuitKey(), toSummary(m));
        }

        List<CircuitSummary> list = new ArrayList<>(byKey.values());
        list.sort(Comparator.comparing(CircuitSummary::shortName, String.CASE_INSENSITIVE_ORDER));
        return list;
    }

    public String buildCircuitsListMessage(List<CircuitSummary> circuits) {
        if (circuits.isEmpty()) {
            return "🏟 Circuit list not found.";
        }

        StringBuilder sb = new StringBuilder("🏟 Circuits\n\n")
                .append("Select a circuit from the menu below for details 👇\n\n");

        int i = 1;
        for (CircuitSummary c : circuits) {
            sb.append(i++).append(". ")
                    .append(c.shortName())
                    .append(" · ")
                    .append(c.country())
                    .append("\n");
        }
        return sb.toString().trim();
    }

    public String buildCircuitDetailMessage(int circuitKey) {
        Optional<CircuitSummary> fromSeason = getSeasonCircuits().stream()
                .filter(c -> c.circuitKey() == circuitKey)
                .findFirst();

        Optional<CircuitProfile> profileOpt = CircuitCatalog.findByKey(circuitKey);
        if (fromSeason.isEmpty() && profileOpt.isEmpty()) {
            return "⚠️ Circuit not found.";
        }

        String shortName = fromSeason.map(CircuitSummary::shortName)
                .orElseGet(() -> profileOpt.map(CircuitProfile::name).orElse("Circuit"));
        String country = firstNonBlank(
                profileOpt.map(CircuitProfile::country).orElse(null),
                fromSeason.map(CircuitSummary::country).orElse(null),
                "—");
        String location = firstNonBlank(
                profileOpt.map(CircuitProfile::location).orElse(null),
                fromSeason.map(CircuitSummary::location).orElse(null),
                "—");
        String type = firstNonBlank(
                fromSeason.map(CircuitSummary::circuitType).orElse(null),
                profileOpt.map(CircuitProfile::circuitType).orElse(null),
                "—");

        StringBuilder sb = new StringBuilder("🏟 ").append(shortName).append("\n\n");
        sb.append("🌍 Country: ").append(country).append("\n");
        sb.append("📍 Location: ").append(location).append("\n");
        sb.append("🛣 Type: ").append(type).append("\n");

        if (profileOpt.isPresent()) {
            CircuitProfile p = profileOpt.get();
            if (p.lengthKm() > 0) {
                sb.append("📏 Length: ").append(String.format(Locale.US, "%.3f km", p.lengthKm())).append("\n");
            } else {
                sb.append("📏 Length: not published yet\n");
            }
            if (p.yearBuilt() != null) {
                sb.append("🏗 Year built: ").append(p.yearBuilt()).append("\n");
            }
            sb.append("\n⚡ Fastest race lap (F1 Race lap record):\n");
            if (p.lapRecordDriver() != null && p.lapRecordTime() != null) {
                sb.append("   ").append(p.lapRecordDriver())
                        .append(" — ").append(p.lapRecordTime());
                if (p.lapRecordDate() != null) {
                    sb.append(" (").append(p.lapRecordDate()).append(")");
                }
                sb.append("\n");
            } else {
                sb.append("   Not set yet / no data\n");
            }
        } else {
            sb.append("\n⚠️ Extra details (length, lap record) are missing from the catalog.\n");
        }

        return sb.toString().trim();
    }

    private CircuitSummary toSummary(MeetingDto m) {
        String name = m.circuitShortName() != null ? m.circuitShortName() : "Circuit";
        String country = m.countryName() != null ? m.countryName() : "—";
        String location = m.location() != null ? m.location() : "—";
        String type = m.circuitType() != null ? m.circuitType() : "—";
        return new CircuitSummary(m.circuitKey(), name, country, location, type);
    }

    private String firstNonBlank(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) {
                return v;
            }
        }
        return "—";
    }

    public record CircuitSummary(
            int circuitKey,
            String shortName,
            String country,
            String location,
            String circuitType
    ) {
    }
}
