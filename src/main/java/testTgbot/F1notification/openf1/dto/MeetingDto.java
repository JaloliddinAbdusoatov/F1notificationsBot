package testTgbot.F1notification.openf1.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.OffsetDateTime;

@JsonIgnoreProperties(ignoreUnknown = true)
public record MeetingDto(
        @JsonProperty("meeting_key") Long meetingKey,
        @JsonProperty("meeting_name") String meetingName,
        @JsonProperty("country_name") String countryName,
        @JsonProperty("circuit_key") Integer circuitKey,
        @JsonProperty("circuit_short_name") String circuitShortName,
        @JsonProperty("circuit_type") String circuitType,
        String location,
        @JsonProperty("date_start") OffsetDateTime dateStart,
        Integer year
) {
}
