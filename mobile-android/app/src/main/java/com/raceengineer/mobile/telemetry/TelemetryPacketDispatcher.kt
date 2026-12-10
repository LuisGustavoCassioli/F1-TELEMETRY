package com.raceengineer.mobile.telemetry

sealed interface DecodedPacket {
    val header: PacketHeader
    data class Session(override val header: PacketHeader, val data: SessionTelemetryData) : DecodedPacket
    data class LapData(override val header: PacketHeader, val data: PlayerLapData) : DecodedPacket
    data class CarTelemetry(override val header: PacketHeader, val data: PlayerCarTelemetry) : DecodedPacket
    data class CarStatus(override val header: PacketHeader, val data: PlayerCarStatus) : DecodedPacket
    data class CarDamage(override val header: PacketHeader, val data: PlayerCarDamage) : DecodedPacket
    data class CarSetup(override val header: PacketHeader, val data: PlayerCarSetup) : DecodedPacket
    data class Participant(override val header: PacketHeader, val data: PlayerParticipantInfo) : DecodedPacket
    data class Event(override val header: PacketHeader, val data: EventTelemetryData) : DecodedPacket
    data class SessionHistory(override val header: PacketHeader, val data: PlayerSessionHistory) : DecodedPacket
    data class TyreSets(override val header: PacketHeader, val data: PlayerTyreSets) : DecodedPacket
    data class HeaderOnly(override val header: PacketHeader, val type: PacketType) : DecodedPacket
}

/**
 * Validates raw UDP datagrams against official F1 25 Format 2025 specifications
 * and dispatches them by packetId to the appropriate decoder.
 */
class TelemetryPacketDispatcher(
    private val connectionMonitor: ConnectionMonitor
) {
    fun dispatch(data: ByteArray, length: Int, senderIp: String): DecodedPacket? {
        if (length < PacketHeader.HEADER_SIZE) {
            connectionMonitor.recordInvalidPacket("Tamanho menor que 29 bytes ($length)", senderIp)
            return null
        }

        val header = try {
            F1Decoders.decodeHeader(data, length)
        } catch (e: Exception) {
            connectionMonitor.recordInvalidPacket("Cabeçalho inválido", senderIp)
            return null
        }

        if (!PacketType.isSupportedFormat(header.packetFormat)) {
            connectionMonitor.recordUnsupportedFormat(header.packetFormat, senderIp)
            return null
        }

        val type = PacketType.fromId(header.packetId)
        if (type == null) {
            connectionMonitor.recordInvalidPacket("packetId desconhecido (${header.packetId})", senderIp)
            return null
        }

        if (!type.isValidSize(header.packetFormat, length)) {
            connectionMonitor.recordInvalidPacket(
                "Tamanho inválido para ${type.displayName}: $length B (esperado ${type.expectedSize(header.packetFormat)} B)",
                senderIp
            )
            return null
        }

        return try {
            val decoded: DecodedPacket? = when (type) {
                PacketType.SESSION -> DecodedPacket.Session(header, F1Decoders.decodeSessionData(header, data, length))
                PacketType.LAP_DATA -> DecodedPacket.LapData(header, F1Decoders.decodeLapData(header, data, length))
                PacketType.CAR_TELEMETRY -> DecodedPacket.CarTelemetry(header, F1Decoders.decodeCarTelemetry(header, data, length))
                PacketType.CAR_STATUS -> DecodedPacket.CarStatus(header, F1Decoders.decodeCarStatus(header, data, length))
                PacketType.CAR_DAMAGE -> DecodedPacket.CarDamage(header, F1Decoders.decodeCarDamage(header, data, length))
                PacketType.CAR_SETUPS -> DecodedPacket.CarSetup(header, F1Decoders.decodeCarSetup(header, data, length))
                PacketType.PARTICIPANTS -> DecodedPacket.Participant(header, F1Decoders.decodePlayerParticipant(header, data, length))
                PacketType.EVENT -> DecodedPacket.Event(header, F1Decoders.decodeEvent(header, data, length))
                PacketType.SESSION_HISTORY -> F1Decoders.decodeSessionHistory(header, data, length)
                    ?.let { DecodedPacket.SessionHistory(header, it) }
                    ?: DecodedPacket.HeaderOnly(header, type)
                PacketType.TYRE_SETS -> F1Decoders.decodeTyreSets(header, data, length)
                    ?.let { DecodedPacket.TyreSets(header, it) }
                    ?: DecodedPacket.HeaderOnly(header, type)
                else -> DecodedPacket.HeaderOnly(header, type)
            }
            connectionMonitor.recordValidPacket(header, type, senderIp)
            decoded
        } catch (e: Exception) {
            connectionMonitor.recordInvalidPacket("Erro ao decodificar ${type.displayName}", senderIp)
            null
        }
    }
}
