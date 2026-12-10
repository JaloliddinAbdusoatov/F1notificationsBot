package testTgbot.F1notification.circuit;

import org.springframework.stereotype.Service;

import testTgbot.F1notification.openf1.OpenF1Client;
import testTgbot.F1notification.openf1.dto.MeetingDto;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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

    private CircuitSummary toSummary(MeetingDto m) {
        String name = m.circuitShortName() != null ? m.circuitShortName() : "Circuit";
        String country = m.countryName() != null ? m.countryName() : "—";
        String location = m.location() != null ? m.location() : "—";
        String type = m.circuitType() != null ? m.circuitType() : "—";
        return new CircuitSummary(m.circuitKey(), name, country, location, type);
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
