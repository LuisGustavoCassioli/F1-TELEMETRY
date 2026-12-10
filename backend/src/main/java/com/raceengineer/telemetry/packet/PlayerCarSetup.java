package com.raceengineer.telemetry.packet;

public record PlayerCarSetup(
        int frontWing,
        int rearWing,
        int onThrottleDiff,
        int offThrottleDiff,
        float frontCamber,
        float rearCamber,
        float frontToe,
        float rearToe,
        int frontSuspension,
        int rearSuspension,
        int frontAntiRollBar,
        int rearAntiRollBar,
        int frontRideHeight,
        int rearRideHeight,
        int brakePressure,
        int brakeBias,
        int engineBraking,
        float rearLeftTyrePsi,
        float rearRightTyrePsi,
        float frontLeftTyrePsi,
        float frontRightTyrePsi,
        int ballast,
        float fuelLoadKg
) {
    public static final int STRUCT_SIZE_2025 = 50;
}
