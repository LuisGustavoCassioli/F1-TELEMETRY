package com.raceengineer.telemetry.decoder;

import com.raceengineer.exception.InvalidTelemetryPacketException;
import com.raceengineer.telemetry.packet.PacketHeader;
import com.raceengineer.telemetry.packet.PlayerCarStatus;
import com.raceengineer.telemetry.packet.PlayerSessionHistory;
import org.springframework.stereotype.Component;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Official EA SPORTS F1 25 PacketSessionHistoryData decoder (Packet ID 11, 1460 bytes, Little-Endian).
 * Only returns a decoded PlayerSessionHistory when the packet's carIdx matches the player's car index.
 */
@Component
public class SessionHistoryDecoder {

    public Optional<PlayerSessionHistory> decodeIfPlayer(PacketHeader header, byte[] data, int length) {
        if (length < PlayerSessionHistory.EXPECTED_PACKET_SIZE_2025) {
            throw new InvalidTelemetryPacketException(
                    "Session History packet too small: expected " +
                            PlayerSessionHistory.EXPECTED_PACKET_SIZE_2025 + " bytes, got " + length
            );
        }

        ByteBuffer buf = ByteBuffer.wrap(data, 0, length).order(ByteOrder.LITTLE_ENDIAN);
        int base = PacketHeader.HEADER_SIZE; // 29

        int carIdx = Byte.toUnsignedInt(buf.get(base));
        if (carIdx != header.playerCarIndex()) {
            return Optional.empty();
        }

        int numLaps = Math.min(Byte.toUnsignedInt(buf.get(base + 1)), PlayerSessionHistory.MAX_LAPS);
        int numTyreStints = Math.min(Byte.toUnsignedInt(buf.get(base + 2)), PlayerSessionHistory.MAX_TYRE_STINTS);
        int bestLapNum = Byte.toUnsignedInt(buf.get(base + 3));
        int bestS1LapNum = Byte.toUnsignedInt(buf.get(base + 4));
        int bestS2LapNum = Byte.toUnsignedInt(buf.get(base + 5));
        int bestS3LapNum = Byte.toUnsignedInt(buf.get(base + 6));

        int lapsStart = base + 7; // 36
        List<PlayerSessionHistory.LapHistoryEntry> laps = new ArrayList<>();

        Long bestLapMs = null;
        Integer bestS1Ms = null;
        Integer bestS2Ms = null;
        Integer bestS3Ms = null;

        for (int i = 0; i < numLaps; i++) {
            int offset = lapsStart + (i * PlayerSessionHistory.LAP_HISTORY_STRUCT_SIZE);
            long lapTimeMs = Integer.toUnsignedLong(buf.getInt(offset));

            int s1MsPart = Short.toUnsignedInt(buf.getShort(offset + 4));
            int s1MinPart = Byte.toUnsignedInt(buf.get(offset + 6));
            int s1Ms = (s1MinPart * 60_000) + s1MsPart;

            int s2MsPart = Short.toUnsignedInt(buf.getShort(offset + 7));
            int s2MinPart = Byte.toUnsignedInt(buf.get(offset + 9));
            int s2Ms = (s2MinPart * 60_000) + s2MsPart;

            int s3MsPart = Short.toUnsignedInt(buf.getShort(offset + 10));
            int s3MinPart = Byte.toUnsignedInt(buf.get(offset + 12));
            int s3Ms = (s3MinPart * 60_000) + s3MsPart;

            int validFlags = Byte.toUnsignedInt(buf.get(offset + 13));
            boolean lapValid = (validFlags & 0x01) != 0;
            boolean s1Valid = (validFlags & 0x02) != 0;
            boolean s2Valid = (validFlags & 0x04) != 0;
            boolean s3Valid = (validFlags & 0x08) != 0;

            if (lapTimeMs == 0 && s1Ms == 0 && s2Ms == 0 && s3Ms == 0) {
                continue;
            }

            laps.add(new PlayerSessionHistory.LapHistoryEntry(
                    i + 1,
                    lapTimeMs,
                    s1Ms,
                    s2Ms,
                    s3Ms,
                    lapValid,
                    s1Valid,
                    s2Valid,
                    s3Valid
            ));

            if (lapValid && lapTimeMs > 0 && (bestLapMs == null || lapTimeMs < bestLapMs)) {
                bestLapMs = lapTimeMs;
            }
            if (s1Valid && s1Ms > 0 && (bestS1Ms == null || s1Ms < bestS1Ms)) {
                bestS1Ms = s1Ms;
            }
            if (s2Valid && s2Ms > 0 && (bestS2Ms == null || s2Ms < bestS2Ms)) {
                bestS2Ms = s2Ms;
            }
            if (s3Valid && s3Ms > 0 && (bestS3Ms == null || s3Ms < bestS3Ms)) {
                bestS3Ms = s3Ms;
            }
        }

        Long theoreticalBestMs = (bestS1Ms != null && bestS2Ms != null && bestS3Ms != null)
                ? (long) bestS1Ms + bestS2Ms + bestS3Ms
                : null;

        int stintsStart = lapsStart + (PlayerSessionHistory.MAX_LAPS * PlayerSessionHistory.LAP_HISTORY_STRUCT_SIZE); // 1436
        List<PlayerSessionHistory.TyreStintEntry> stints = new ArrayList<>();
        for (int i = 0; i < numTyreStints; i++) {
            int offset = stintsStart + (i * PlayerSessionHistory.TYRE_STINT_STRUCT_SIZE);
            int endLap = Byte.toUnsignedInt(buf.get(offset));
            int actualCompound = Byte.toUnsignedInt(buf.get(offset + 1));
            int visualCompound = Byte.toUnsignedInt(buf.get(offset + 2));
            stints.add(new PlayerSessionHistory.TyreStintEntry(
                    endLap,
                    actualCompound,
                    visualCompound,
                    PlayerCarStatus.resolveVisualCompoundName(visualCompound)
            ));
        }

        return Optional.of(new PlayerSessionHistory(
                carIdx,
                laps.size(),
                bestLapNum,
                bestS1LapNum,
                bestS2LapNum,
                bestS3LapNum,
                bestLapMs,
                bestS1Ms,
                bestS2Ms,
                bestS3Ms,
                theoreticalBestMs,
                laps,
                stints
        ));
    }
}
