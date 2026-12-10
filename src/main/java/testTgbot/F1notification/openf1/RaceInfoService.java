package testTgbot.F1notification.openf1;

import org.springframework.stereotype.Service;
import testTgbot.F1notification.openf1.dto.DriverDto;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;

@Service
public class RaceInfoService {

    private final OpenF1Client openF1Client;

    public RaceInfoService(OpenF1Client openF1Client) {
        this.openF1Client = openF1Client;
    }

    public List<DriverDto> listDriversForFavorites() {
        return openF1Client.getLatestDrivers().stream()
                .filter(d -> d.driverNumber() != null)
                .sorted(Comparator.comparing(d -> Objects.toString(d.fullName(), ""), String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    public List<String> listTeamsForFavorites() {
        return openF1Client.getLatestDrivers().stream()
                .map(DriverDto::teamName)
                .filter(Objects::nonNull)
                .filter(t -> !t.isBlank())
                .distinct()
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .toList();
    }
}
