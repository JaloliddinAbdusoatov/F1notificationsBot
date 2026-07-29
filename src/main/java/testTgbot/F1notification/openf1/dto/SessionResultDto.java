package testTgbot.F1notification.openf1.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;

/**
 * DTO for OpenF1 "/session_result".
 *
 * Note: "duration" and "gap_to_leader" are a single number for Race,
 * but may be a 3-element array for Qualifying. Mapped as JsonNode to avoid
 * deserialization failures on non-race sessions.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record SessionResultDto(
        @JsonProperty("driver_number") Integer driverNumber,
        Integer position,
        Boolean dnf,
        Boolean dns,
        Boolean dsq,
        JsonNode duration,
        @JsonProperty("gap_to_leader") JsonNode gapToLeader,
        @JsonProperty("number_of_laps") Integer numberOfLaps
) {
}
