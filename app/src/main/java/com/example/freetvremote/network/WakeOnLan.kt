package com.example.freetvremote.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

object WakeOnLan {

    /**
     * Sends a Wake-on-LAN magic packet to wake a sleeping Samsung TV on the local network.
     */
    suspend fun send(macAddress: String, ipAddress: String? = null): Boolean =
        withContext(Dispatchers.IO) {
            val macBytes = parseMacBytes(macAddress) ?: return@withContext false

            val payload = ByteArray(6 + 16 * macBytes.size)
            for (i in 0 until 6) {
                payload[i] = 0xFF.toByte()
            }
            for (i in 6 until payload.size step macBytes.size) {
                System.arraycopy(macBytes, 0, payload, i, macBytes.size)
            }

            val targets = buildList {
                add("255.255.255.255")
                if (!ipAddress.isNullOrBlank()) {
                    val parts = ipAddress.split(".")
                    if (parts.size == 4) {
                        add("${parts[0]}.${parts[1]}.${parts[2]}.255")
                    }
                    add(ipAddress)
                }
            }.distinct()

            var sentAny = false
            DatagramSocket().use { socket ->
                socket.broadcast = true
                for (target in targets) {
                    val address = runCatching { InetAddress.getByName(target) }.getOrNull() ?: continue
                    for (port in intArrayOf(9, 7)) {
                        runCatching {
                            val packet = DatagramPacket(payload, payload.size, address, port)
                            repeat(2) {
                                socket.send(packet)
                            }
                        }.onSuccess { sentAny = true }
                    }
                }
            }
            sentAny
        }

    fun isValidMac(mac: String): Boolean = parseMacBytes(mac) != null

    private fun parseMacBytes(mac: String): ByteArray? {
        val cleaned = mac.trim().replace("-", ":").split(":")
        if (cleaned.size != 6) return null
        return try {
            ByteArray(6) { idx ->
                cleaned[idx].toInt(16).toByte()
            }
        } catch (_: NumberFormatException) {
            null
        }
    }
}
