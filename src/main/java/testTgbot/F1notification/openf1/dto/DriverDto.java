package testTgbot.F1notification.openf1.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record DriverDto(
        @JsonProperty("driver_number") Integer driverNumber,
        @JsonProperty("full_name") String fullName,
        @JsonProperty("name_acronym") String nameAcronym,
        @JsonProperty("team_name") String teamName
) {
}
