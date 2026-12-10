package com.raceengineer.telemetry.packet;

/**
 * Decoded damage and wear telemetry for the player's car from PacketCarDamageData (Packet ID 10).
 *
 * Official CarDamageData struct size in F1 25 (Format 2025 & 2026): 46 bytes per car (Little-Endian).
 * Wheel array order: [0]=Rear Left (RL), [1]=Rear Right (RR), [2]=Front Left (FL), [3]=Front Right (FR).
 */
public record PlayerCarDamage(
        float[] tyresWearPercent,
        int[] tyresDamagePercent,
        int[] brakesDamagePercent,
        int frontLeftWingDamagePercent,
        int frontRightWingDamagePercent,
        int rearWingDamagePercent,
        int floorDamagePercent,
        int diffuserDamagePercent,
        int sidepodDamagePercent,
        boolean drsFault,
        boolean ersFault,
        int gearboxDamagePercent,
        int engineDamagePercent,
        boolean engineBlown,
        boolean engineSeized
) {
    public static final int CAR_DAMAGE_STRUCT_SIZE = 46;
}
