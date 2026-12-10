package com.raceengineer.mobile

import com.raceengineer.mobile.engineer.EngineerCommunicationProfile
import com.raceengineer.mobile.engineer.EngineerEventPriority
import com.raceengineer.mobile.engineer.EngineerRuleConfig
import com.raceengineer.mobile.engineer.EngineerRuleEngine
import com.raceengineer.mobile.telemetry.*
import org.junit.Assert.*
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class F1DecodersAndRuleEngineTest {

    @Test
    fun decodesOfficial29ByteF125HeaderAndRejectsUnsupportedFormat() {
        val data = ByteArray(PacketHeader.HEADER_SIZE)
        val buf = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
        buf.putShort(0, 2025)
        buf.put(2, 25)
        buf.put(3, 1)
        buf.put(4, 5)
        buf.put(5, 1)
        buf.put(6, PacketType.CAR_TELEMETRY.id.toByte())
        buf.putLong(7, 1234567890123L)
        buf.putFloat(15, 42.5f)
        buf.putInt(19, 900)
        buf.putInt(23, 900)
        buf.put(27, 2)
        buf.put(28, 255.toByte())

        val header = F1Decoders.decodeHeader(data, data.size)
        assertEquals(2025, header.packetFormat)
        assertEquals(25, header.gameYear)
        assertEquals("1.05", header.gameVersionFormatted)
        assertEquals(6, header.packetId)
        assertEquals("1234567890123", header.sessionUidUnsigned)
        assertEquals(2, header.playerCarIndex)

        // Unsupported format (e.g. 2023) must be flagged by dispatcher and never decoded with 2025 offsets
        val monitor = ConnectionMonitor()
        monitor.onSocketStateChanged(true)
        val dispatcher = TelemetryPacketDispatcher(monitor)
        val wrongFormat = ByteArray(1352)
        ByteBuffer.wrap(wrongFormat).order(ByteOrder.LITTLE_ENDIAN).putShort(0, 2023)
        assertNull(dispatcher.dispatch(wrongFormat, wrongFormat.size, "192.168.15.10"))
        assertFalse(monitor.snapshot().formatSupported)
        assertEquals(2023, monitor.snapshot().detectedFormat)
    }

    @Test
    fun decodesCarStatusFuelErsAndCompoundAccurately() {
        val packet = ByteArray(PacketType.CAR_STATUS.sizeFormat2025) // 1239 bytes
        val buf = ByteBuffer.wrap(packet).order(ByteOrder.LITTLE_ENDIAN)
        buf.putShort(0, 2025)
        buf.put(6, PacketType.CAR_STATUS.id.toByte())
        buf.put(27, 1) // playerCarIndex = 1

        val base = PacketHeader.HEADER_SIZE + (1 * PlayerCarStatus.STRUCT_SIZE_2025)
        buf.put(base, 1)            // TC medium
        buf.put(base + 1, 1)        // ABS on
        buf.put(base + 3, 55)       // Brake bias 55%
        buf.putFloat(base + 5, 24.5f)  // fuelInTankKg
        buf.putFloat(base + 9, 110.0f) // fuelCapacityKg
        buf.putFloat(base + 13, 12.4f) // fuelRemainingLaps
        buf.put(base + 26, 17)      // visualTyreCompound = 17 (Medium)
        buf.put(base + 27, 8)       // tyresAgeLaps = 8
        buf.putFloat(base + 37, 2_800_000f) // 70% ERS
        buf.put(base + 41, 3)       // Overtake mode

        val header = F1Decoders.decodeHeader(packet, packet.size)
        val status = F1Decoders.decodeCarStatus(header, packet, packet.size)
        assertEquals(24.5f, status.fuelInTankKg, 0.01f)
        assertEquals(12.4f, status.fuelRemainingLaps, 0.01f)
        assertEquals("Médio", status.visualTyreCompoundName)
        assertEquals(8, status.tyresAgeLaps)
        assertEquals(70.0f, status.ersStorePercent, 0.1f)
        assertEquals("Ultrapassagem", status.ersDeployModeName)
    }

    @Test
    fun engineThermalStateMachinePreventsSpamAndNormalizes() {
        var now = 10_000L
        val engine = EngineerRuleEngine(nowProvider = { now })
        val cfg = EngineerRuleConfig(profile = EngineerCommunicationProfile.FULL)

        fun makeTel(engTemp: Int) = PlayerCarTelemetry(
            speedKmh = 310, throttle = 1f, steer = 0f, brake = 0f, clutch = 0, gear = 8,
            engineRpm = 11500, drsActive = false, revLightsPercent = 80,
            brakesTemperatureCelsius = intArrayOf(600, 600, 650, 650),
            tyresSurfaceTemperatureCelsius = intArrayOf(92, 92, 94, 94),
            tyresInnerTemperatureCelsius = intArrayOf(92, 92, 94, 94),
            engineTemperatureCelsius = engTemp,
            tyresPressurePsi = floatArrayOf(21f, 21f, 23f, 23f),
            suggestedGear = 8
        )

        assertTrue(engine.evaluateCarTelemetry(makeTel(127), cfg).isEmpty())
        val init = engine.evaluateCarTelemetry(makeTel(136), cfg)
        assertEquals(1, init.size)
        assertEquals(EngineerEventPriority.HIGH, init[0].priority)

        now += 60_000L
        assertTrue(engine.evaluateCarTelemetry(makeTel(137), cfg).isEmpty())

        now += 30_000L
        val esc = engine.evaluateCarTelemetry(makeTel(142), cfg)
        assertEquals(1, esc.size)
        assertEquals(EngineerEventPriority.CRITICAL, esc[0].priority)

        now += 30_000L
        val norm = engine.evaluateCarTelemetry(makeTel(126), cfg)
        assertEquals(1, norm.size)
        assertEquals("engine.temp_normalized", norm[0].eventKey)
    }

    @Test
    fun filtersPitLap19SecondDeltaInBaku() {
        var now = 50_000L
        val engine = EngineerRuleEngine(nowProvider = { now })
        val cfg = EngineerRuleConfig(profile = EngineerCommunicationProfile.FULL)

        engine.evaluateLapData(PlayerLapData(0, 40000, 0, 0, 0, 0, 2000f, 2000f, 5, 1, 0, 1, false), cfg)
        engine.evaluateLapData(PlayerLapData(110000, 1000, 0, 0, 0, 0, 100f, 6100f, 5, 2, 0, 1, false), cfg)
        engine.evaluateLapData(PlayerLapData(103500, 500, 0, 0, 0, 0, 50f, 12050f, 5, 3, 0, 1, false), cfg)

        now += 60_000L
        engine.evaluateLapData(PlayerLapData(103500, 95000, 36600, 41300, 0, 0, 5800f, 17800f, 5, 3, 1, 3, false), cfg)

        now += 30_000L
        val events = engine.evaluateLapData(PlayerLapData(123200, 500, 0, 0, 0, 0, 50f, 18050f, 8, 4, 0, 1, false), cfg)
        assertTrue(events.none { it.eventKey == "laps.time_loss" })
    }
}
