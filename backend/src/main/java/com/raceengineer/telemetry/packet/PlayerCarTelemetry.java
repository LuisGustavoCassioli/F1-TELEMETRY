package com.raceengineer.telemetry.packet;

/**
 * Decoded telemetry data for the player's car from PacketCarTelemetryData (Packet ID 6).
 *
 * Official CarTelemetryData struct size: 60 bytes per car (Little-Endian).
 * Wheel array order in F1 UDP spec: [0]=Rear Left (RL), [1]=Rear Right (RR), [2]=Front Left (FL), [3]=Front Right (FR).
 */
public record PlayerCarTelemetry(
        int speedKmh,
        float throttle,
        float steer,
        float brake,
        int clutch,
        int gear,
        int engineRpm,
        boolean drsActive,
        int revLightsPercent,
        int revLightsBitValue,
        int[] brakesTemperatureCelsius,
        int[] tyresSurfaceTemperatureCelsius,
        int[] tyresInnerTemperatureCelsius,
        int engineTemperatureCelsius,
        float[] tyresPressurePsi,
        int[] surfaceType,
        int suggestedGear
) {
    public static final int CAR_TELEMETRY_STRUCT_SIZE = 60;
}
