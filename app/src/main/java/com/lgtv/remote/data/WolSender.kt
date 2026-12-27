package com.lgtv.remote.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

object WolSender {

    fun normalizeMac(mac: String): String? {
        val cleaned = mac.trim().replace("-", ":").replace(".", ":")
        val hexOnly = cleaned.replace(":", "")
        if (hexOnly.length != 12 || !hexOnly.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) {
            return null
        }
        return hexOnly.chunked(2).joinToString(":").uppercase()
    }

    fun parseMacBytes(mac: String): ByteArray {
        val normalized = normalizeMac(mac)
            ?: throw IllegalArgumentException("Invalid MAC address: $mac")
        return normalized.split(":").map { it.toInt(16).toByte() }.toByteArray()
    }

    fun buildMagicPacket(mac: String): ByteArray {
        val macBytes = parseMacBytes(mac)
        val packet = ByteArray(6 + 16 * 6)
        for (i in 0 until 6) {
            packet[i] = 0xFF.toByte()
        }
        for (i in 1..16) {
            System.arraycopy(macBytes, 0, packet, i * 6, 6)
        }
        return packet
    }

    fun subnetBroadcastFromIp(ip: String): String? {
        val parts = ip.trim().split(".")
        if (parts.size != 4) return null
        val nums = parts.mapNotNull { it.toIntOrNull() }
        if (nums.size != 4 || nums.any { it !in 0..255 }) return null
        return "${nums[0]}.${nums[1]}.${nums[2]}.255"
    }

    suspend fun sendWakeOnLan(mac: String, tvIp: String? = null): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val packetBytes = buildMagicPacket(mac)
            val targets = buildList {
                add("255.255.255.255")
                if (!tvIp.isNullOrBlank()) {
                    subnetBroadcastFromIp(tvIp)?.let { add(it) }
                }
            }.distinct()

            DatagramSocket().use { socket ->
                socket.broadcast = true
                for (target in targets) {
                    val address = InetAddress.getByName(target)
                    for (port in listOf(9, 7)) {
                        val datagram = DatagramPacket(packetBytes, packetBytes.size, address, port)
                        socket.send(datagram)
                    }
                }
            }
        }
    }
}
