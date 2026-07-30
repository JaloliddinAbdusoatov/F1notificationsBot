package testTgbot.F1notification.openf1.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ChampionshipDriverDto(
        @JsonProperty("driver_number") Integer driverNumber,
        @JsonProperty("meeting_key") Long meetingKey,
        @JsonProperty("session_key") Long sessionKey,
        @JsonProperty("points_current") Double pointsCurrent,
        @JsonProperty("points_start") Double pointsStart,
        @JsonProperty("position_current") Integer positionCurrent,
        @JsonProperty("position_start") Integer positionStart
) {
}
