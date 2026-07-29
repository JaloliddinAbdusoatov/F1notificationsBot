package testTgbot.F1notification.openf1.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.OffsetDateTime;

/**
 * DTO for OpenF1 "/sessions".
 * A session is a Practice, Qualifying, or Race period during a weekend.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record SessionDto(
        @JsonProperty("session_key") Long sessionKey,
        @JsonProperty("meeting_key") Long meetingKey,
        @JsonProperty("session_name") String sessionName,
        @JsonProperty("session_type") String sessionType,
        @JsonProperty("country_name") String countryName,
        @JsonProperty("circuit_short_name") String circuitShortName,
        String location,
        @JsonProperty("date_start") OffsetDateTime dateStart,
        @JsonProperty("date_end") OffsetDateTime dateEnd,
        @JsonProperty("is_cancelled") Boolean isCancelled,
        Integer year
) {
}
