package testTgbot.F1notification.circuit;

/**
 * Static circuit reference data (OpenF1 does not provide these fields).
 * Lap record = official F1 Race lap record.
 */
public record CircuitProfile(
        int circuitKey,
        String name,
        String country,
        String location,
        double lengthKm,
        Integer yearBuilt,
        String circuitType,
        String lapRecordDriver,
        String lapRecordTime,
        String lapRecordDate
) {
}
