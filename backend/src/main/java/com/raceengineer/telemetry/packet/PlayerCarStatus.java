package com.raceengineer.telemetry.packet;

public record PlayerCarStatus(
        int tractionControl,
        boolean antiLockBrakes,
        int fuelMix,
        int frontBrakeBias,
        boolean pitLimiterActive,
        float fuelInTankKg,
        float fuelCapacityKg,
        float fuelRemainingLaps,
        boolean drsAllowed,
        int actualTyreCompound,
        int visualTyreCompound,
        String visualTyreCompoundName,
        int tyresAgeLaps,
        int vehicleFiaFlags,
        float ersStoreEnergyJoules,
        float ersStorePercent,
        int ersDeployMode,
        String ersDeployModeName
) {
    public static final int STRUCT_SIZE_2025 = 55;
    public static final float MAX_ERS_ENERGY_JOULES = 4_000_000f;

    public static String resolveVisualCompoundName(int id) {
        return switch (id) {
            case 16 -> "Macio";
            case 17 -> "Médio";
            case 18 -> "Duro";
            case 7 -> "Intermediário";
            case 8 -> "Chuva";
            default -> "Composto #" + id;
        };
    }

    public static String resolveErsModeName(int mode) {
        return switch (mode) {
            case 0 -> "Desligado";
            case 1 -> "Médio";
            case 2 -> "Hotlap";
            case 3 -> "Ultrapassagem";
            default -> "Modo #" + mode;
        };
    }
}
