package com.raceengineer.telemetry.decoder;

import com.raceengineer.exception.InvalidTelemetryPacketException;
import com.raceengineer.telemetry.packet.PacketHeader;
import com.raceengineer.telemetry.packet.PacketType;
import com.raceengineer.telemetry.packet.PlayerParticipantInfo;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

@Component
public class ParticipantsDecoder {

    public PlayerParticipantInfo decodePlayerParticipant(PacketHeader header, byte[] data, int length) {
        int expected = PacketType.PARTICIPANTS.getSizeFormat2025(); // 1284 bytes
        if (length < expected || data.length < expected) {
            throw new InvalidTelemetryPacketException("Invalid Participants length: " + length);
        }
        int playerIdx = header.playerCarIndex();
        if (playerIdx < 0 || playerIdx >= 22) {
            throw new InvalidTelemetryPacketException("Invalid playerCarIndex: " + playerIdx);
        }

        int base = PacketHeader.HEADER_SIZE + 1 + (playerIdx * PlayerParticipantInfo.STRUCT_SIZE_2025);
        int teamId = Byte.toUnsignedInt(data[base + 3]);
        boolean isMyTeam = Byte.toUnsignedInt(data[base + 4]) == 1;
        int raceNumber = Byte.toUnsignedInt(data[base + 5]);

        int nameLen = 0;
        while (nameLen < 32 && data[base + 7 + nameLen] != 0) {
            nameLen++;
        }
        String name = new String(data, base + 7, nameLen, StandardCharsets.UTF_8).trim();
        if (name.isEmpty()) name = "Piloto";

        return new PlayerParticipantInfo(
                name, teamId, PlayerParticipantInfo.resolveTeamName(teamId, isMyTeam), raceNumber, isMyTeam
        );
    }
}
