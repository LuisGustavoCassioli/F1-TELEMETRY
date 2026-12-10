package com.raceengineer.mobile.telemetry

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

data class ConnectionDiagnostics(
    val socketListening: Boolean = false,
    val gameConnected: Boolean = false,
    val detectedFormat: Int? = null,
    val formatSupported: Boolean = true,
    val decodingStatus: String = "Aguardando pacotes UDP",
    val validPackets: Long = 0,
    val invalidPackets: Long = 0,
    val packetsPerSecond: Long = 0,
    val lastPacketTypeName: String? = null,
    val lastPacketTimestampMs: Long? = null,
    val lastSenderIp: String? = null,
    val countsByType: Map<String, Long> = emptyMap()
)

/**
 * Monitors real UDP telemetry connectivity by packet timeout (never considers socket open == connected).
 */
class ConnectionMonitor(
    private val timeoutMs: Long = 3_000L,
    private val nowProvider: () -> Long = { System.currentTimeMillis() }
) {
    private val validPackets = AtomicLong(0)
    private val invalidPackets = AtomicLong(0)
    private val packetsThisSecond = AtomicLong(0)
    private val countsByType = ConcurrentHashMap<String, AtomicLong>()

    @Volatile private var socketListening = false
    @Volatile private var lastPacketTimestampMs: Long? = null
    @Volatile private var lastPacketTypeName: String? = null
    @Volatile private var lastSenderIp: String? = null
    @Volatile private var detectedFormat: Int? = null
    @Volatile private var formatSupported = true
    @Volatile private var decodingStatus = "Aguardando pacotes UDP"
    @Volatile private var lastPps: Long = 0L

    fun onSocketStateChanged(listening: Boolean) {
        socketListening = listening
        if (!listening) {
            decodingStatus = "Receptor UDP parado"
        } else if (lastPacketTimestampMs == null) {
            decodingStatus = "Escutando — aguardando pacotes do Xbox"
        }
    }

    fun recordValidPacket(header: PacketHeader, type: PacketType, senderIp: String) {
        validPackets.incrementAndGet()
        packetsThisSecond.incrementAndGet()
        countsByType.computeIfAbsent(type.displayName) { AtomicLong(0) }.incrementAndGet()
        lastPacketTimestampMs = nowProvider()
        lastPacketTypeName = type.displayName
        lastSenderIp = senderIp
        detectedFormat = header.packetFormat
        formatSupported = true
        decodingStatus = "Decodificando F1 ${header.gameYear} (v${header.gameVersionFormatted} • Formato ${header.packetFormat})"
    }

    fun recordUnsupportedFormat(format: Int, senderIp: String) {
        invalidPackets.incrementAndGet()
        packetsThisSecond.incrementAndGet()
        lastPacketTimestampMs = nowProvider()
        lastSenderIp = senderIp
        detectedFormat = format
        formatSupported = false
        decodingStatus = "Formato UDP $format não suportado. Configure o F1 25 para Formato 2025."
    }

    fun recordInvalidPacket(reason: String, senderIp: String) {
        invalidPackets.incrementAndGet()
        lastSenderIp = senderIp
        decodingStatus = "Pacote descartado: $reason"
    }

    /**
     * Called once per second to compute throughput and detect connection timeout.
     * Returns true if connection transitioned from connected -> disconnected.
     */
    fun tickOneSecond(previouslyConnected: Boolean): Pair<Boolean, ConnectionDiagnostics> {
        lastPps = packetsThisSecond.getAndSet(0)
        val diag = snapshot()
        val justDisconnected = previouslyConnected && !diag.gameConnected
        if (justDisconnected) {
            decodingStatus = "Conexão perdida com o Xbox (timeout sem pacotes)"
        }
        return justDisconnected to snapshot()
    }

    fun snapshot(): ConnectionDiagnostics {
        val lastTs = lastPacketTimestampMs
        val connected = socketListening &&
            formatSupported &&
            lastTs != null &&
            (nowProvider() - lastTs) <= timeoutMs

        return ConnectionDiagnostics(
            socketListening = socketListening,
            gameConnected = connected,
            detectedFormat = detectedFormat,
            formatSupported = formatSupported,
            decodingStatus = decodingStatus,
            validPackets = validPackets.get(),
            invalidPackets = invalidPackets.get(),
            packetsPerSecond = lastPps,
            lastPacketTypeName = lastPacketTypeName,
            lastPacketTimestampMs = lastTs,
            lastSenderIp = lastSenderIp,
            countsByType = countsByType.mapValues { it.value.get() }
        )
    }

    fun reset() {
        validPackets.set(0)
        invalidPackets.set(0)
        packetsThisSecond.set(0)
        countsByType.clear()
        lastPacketTimestampMs = null
        lastPacketTypeName = null
        lastSenderIp = null
        detectedFormat = null
        formatSupported = true
        lastPps = 0L
        decodingStatus = if (socketListening) "Escutando — aguardando pacotes do Xbox" else "Receptor UDP parado"
    }
}
