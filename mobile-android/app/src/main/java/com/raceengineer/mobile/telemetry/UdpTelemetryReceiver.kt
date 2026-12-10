package com.raceengineer.mobile.telemetry

import android.content.Context
import android.net.wifi.WifiManager
import kotlinx.coroutines.*
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface

/**
 * Standalone Android UDP DatagramSocket Receiver.
 * Receives EA SPORTS F1 25 packets directly from Xbox Series S on the phone's Wi-Fi (no PC required).
 */
class UdpTelemetryReceiver(
    private val context: Context,
    private val onPacket: (data: ByteArray, length: Int, senderIp: String) -> Unit
) {
    private var socket: DatagramSocket? = null
    private var multicastLock: WifiManager.MulticastLock? = null
    private var receiveJob: Job? = null

    @Volatile
    var isRunning: Boolean = false
        private set

    fun start(scope: CoroutineScope, port: Int) {
        stop()
        try {
            val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            multicastLock = wifiManager?.createMulticastLock("race_engineer_udp_lock")?.apply {
                setReferenceCounted(false)
                acquire()
            }

            val udpSocket = DatagramSocket(null).apply {
                reuseAddress = true
                receiveBufferSize = 256 * 1024
                bind(InetSocketAddress(port))
            }
            socket = udpSocket
            isRunning = true

            receiveJob = scope.launch(Dispatchers.IO) {
                val buffer = ByteArray(2048)
                while (isActive && isRunning && !udpSocket.isClosed) {
                    try {
                        val packet = DatagramPacket(buffer, buffer.size)
                        udpSocket.receive(packet)
                        val copy = buffer.copyOfRange(packet.offset, packet.offset + packet.length)
                        val sender = packet.address?.hostAddress ?: "unknown"
                        onPacket(copy, packet.length, sender)
                    } catch (_: Exception) {
                        if (!isRunning || udpSocket.isClosed) break
                    }
                }
            }
        } catch (e: Exception) {
            isRunning = false
            throw e
        }
    }

    fun stop() {
        isRunning = false
        receiveJob?.cancel()
        receiveJob = null
        try {
            socket?.close()
        } catch (_: Exception) {}
        socket = null
        try {
            if (multicastLock?.isHeld == true) multicastLock?.release()
        } catch (_: Exception) {}
        multicastLock = null
    }

    companion object {
        /**
         * Detects the phone's active local Wi-Fi IPv4 address so the driver can enter it
         * directly in F1 25 -> Telemetry Settings -> UDP IP Address on Xbox Series S.
         */
        fun detectLocalWifiIpv4(): String {
            return try {
                val interfaces = NetworkInterface.getNetworkInterfaces() ?: return "Sem Wi-Fi"
                val candidates = mutableListOf<String>()
                for (ni in interfaces) {
                    if (!ni.isUp || ni.isLoopback) continue
                    for (addr in ni.inetAddresses) {
                        if (addr is Inet4Address && !addr.isLoopbackAddress) {
                            val ip = addr.hostAddress ?: continue
                            if (ni.name.startsWith("wlan", ignoreCase = true)) {
                                return ip
                            }
                            candidates.add(ip)
                        }
                    }
                }
                candidates.firstOrNull() ?: "Conecte-se ao Wi-Fi"
            } catch (_: Exception) {
                "Conecte-se ao Wi-Fi"
            }
        }
    }
}
