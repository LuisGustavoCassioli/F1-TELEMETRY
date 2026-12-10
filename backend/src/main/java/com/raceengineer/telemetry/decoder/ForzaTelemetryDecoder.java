package com.raceengineer.telemetry.decoder;

import com.raceengineer.telemetry.packet.PlayerCarStatus;
import com.raceengineer.telemetry.packet.PlayerCarTelemetry;
import com.raceengineer.telemetry.packet.PlayerLapData;
import com.raceengineer.telemetry.packet.SessionTelemetryData;
import org.springframework.stereotype.Component;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Official Forza Data Out UDP decoder (Little-Endian) supporting:
 * - Forza Sled (232 bytes)
 * - Forza Motorsport Car Dash (311 bytes)
 * - Forza Horizon 4 / 5 Car Dash (324 bytes, +12-byte Horizon header before Dash block)
 *
 * Maps Forza telemetry into the platform's unified PlayerCarTelemetry, PlayerLapData,
 * PlayerCarStatus, and SessionTelemetryData models so the Dashboard, Live Telemetry,
 * Voice Engineer 2.0, and Push-to-Talk work seamlessly across simulators.
 */
@Component
public class ForzaTelemetryDecoder {

    public static final int FORZA_SLED_SIZE = 232;
    public static final int FORZA_FM_DASH_SIZE = 311;
    public static final int FORZA_FH_DASH_SIZE = 324;

    public record ForzaDecodedFrame(
            String simulatorName,
            boolean raceOn,
            long timestampMs,
            SessionTelemetryData session,
            PlayerCarTelemetry telemetry,
            PlayerLapData lapData,
            PlayerCarStatus carStatus
    ) {}

    /**
     * Deterministic detection of Forza Data Out packets without ever colliding with F1 25 packets.
     */
    public boolean isForzaPacket(byte[] data, int length) {
        if (length != FORZA_SLED_SIZE && length != FORZA_FM_DASH_SIZE && length != FORZA_FH_DASH_SIZE) {
            return false;
        }
        ByteBuffer buf = ByteBuffer.wrap(data, 0, length).order(ByteOrder.LITTLE_ENDIAN);
        int isRaceOn = buf.getInt(0);
        return isRaceOn == 0 || isRaceOn == 1;
    }

    public ForzaDecodedFrame decode(byte[] data, int length) {
        ByteBuffer buf = ByteBuffer.wrap(data, 0, length).order(ByteOrder.LITTLE_ENDIAN);

        boolean raceOn = buf.getInt(0) == 1;
        long timestampMs = Integer.toUnsignedLong(buf.getInt(4));
        float maxRpm = Math.max(1f, buf.getFloat(8));
        float currentRpm = Math.max(0f, buf.getFloat(16));
        int revPercent = Math.min(100, Math.max(0, Math.round((currentRpm / maxRpm) * 100f)));

        String simName;
        if (length == FORZA_FH_DASH_SIZE) {
            simName = "Forza Horizon 4/5";
        } else if (length == FORZA_FM_DASH_SIZE) {
            simName = "Forza Motorsport";
        } else {
            simName = "Forza (Sled)";
        }

        int speedKmh = 0;
        float throttle = 0f;
        float brake = 0f;
        float steer = 0f;
        int clutch = 0;
        int gear = 0;
        int[] tyresTempC = new int[]{0, 0, 0, 0}; // [0]=RL, [1]=RR, [2]=FL, [3]=FR (F1 wheel order)

        long bestLapMs = 0L;
        long lastLapMs = 0L;
        long currentLapMs = 0L;
        float totalDistance = 0f;
        int lapNum = 1;
        int position = 1;
        PlayerCarStatus carStatus = null;

        if (length == FORZA_FM_DASH_SIZE || length == FORZA_FH_DASH_SIZE) {
            int dashOffset = (length == FORZA_FH_DASH_SIZE) ? 244 : 232;

            float speedMs = Math.max(0f, buf.getFloat(dashOffset + 12));
            speedKmh = Math.round(speedMs * 3.6f);

            // Forza tire temps are in Fahrenheit: FL, FR, RL, RR
            int flC = fahrenheitToCelsius(buf.getFloat(dashOffset + 24));
            int frC = fahrenheitToCelsius(buf.getFloat(dashOffset + 28));
            int rlC = fahrenheitToCelsius(buf.getFloat(dashOffset + 32));
            int rrC = fahrenheitToCelsius(buf.getFloat(dashOffset + 36));
            tyresTempC = new int[]{rlC, rrC, flC, frC};

            float fuelFraction = Math.min(1f, Math.max(0f, buf.getFloat(dashOffset + 44)));
            totalDistance = Math.max(0f, buf.getFloat(dashOffset + 48));
            bestLapMs = secondsToMs(buf.getFloat(dashOffset + 52));
            lastLapMs = secondsToMs(buf.getFloat(dashOffset + 56));
            currentLapMs = secondsToMs(buf.getFloat(dashOffset + 60));
            lapNum = Short.toUnsignedInt(buf.getShort(dashOffset + 68)) + 1;
            position = Math.max(1, Byte.toUnsignedInt(buf.get(dashOffset + 70)));

            throttle = Byte.toUnsignedInt(buf.get(dashOffset + 71)) / 255f;
            brake = Byte.toUnsignedInt(buf.get(dashOffset + 72)) / 255f;
            clutch = Math.round((Byte.toUnsignedInt(buf.get(dashOffset + 73)) / 255f) * 100f);
            int rawGear = Byte.toUnsignedInt(buf.get(dashOffset + 75));
            gear = (rawGear == 0) ? -1 : rawGear; // 0 = Reverse in Forza -> -1 in unified model
            steer = buf.get(dashOffset + 76) / 127f;

            // Map normalized fuel fraction (0..1 -> 0..100%) into unified CarStatus
            carStatus = new PlayerCarStatus(
                    0, false, 1, 50, false,
                    fuelFraction * 100f, 100f, 0f,
                    false, 0, 17, "Forza Tyre",
                    0, 0, 0f, 0f, 0, "N/A"
            );
        }

        PlayerCarTelemetry telemetry = new PlayerCarTelemetry(
                speedKmh,
                throttle,
                steer,
                brake,
                clutch,
                gear,
                Math.round(currentRpm),
                false,
                revPercent,
                0,
                new int[]{0, 0, 0, 0},
                tyresTempC,
                tyresTempC,
                90,
                new float[]{0f, 0f, 0f, 0f},
                new int[]{0, 0, 0, 0},
                0
        );

        PlayerLapData lapData = new PlayerLapData(
                lastLapMs > 0 ? lastLapMs : bestLapMs,
                currentLapMs,
                0,
                0,
                0,
                0,
                totalDistance,
                totalDistance,
                position,
                lapNum,
                0,
                0,
                false
        );

        SessionTelemetryData session = new SessionTelemetryData(
                0,
                "Forza Live",
                0,
                0,
                0,
                0,
                15,
                raceOn ? "Driving" : "Paused",
                -1,
                simName,
                0,
                false
        );

        return new ForzaDecodedFrame(simName, raceOn, timestampMs, session, telemetry, lapData, carStatus);
    }

    private int fahrenheitToCelsius(float f) {
        if (Float.isNaN(f) || Float.isInfinite(f) || f < -50f || f > 600f) {
            return 0;
        }
        return Math.round((f - 32f) * 5f / 9f);
    }

    private long secondsToMs(float seconds) {
        if (Float.isNaN(seconds) || Float.isInfinite(seconds) || seconds <= 0f) {
            return 0L;
        }
        return Math.round(seconds * 1000.0);
    }
}
