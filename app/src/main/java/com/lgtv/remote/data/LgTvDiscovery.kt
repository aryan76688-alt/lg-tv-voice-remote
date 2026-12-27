package com.lgtv.remote.data

import android.content.Context
import android.net.wifi.WifiManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.SocketTimeoutException
import java.net.URL

object LgTvDiscovery {

    private const val SSDP_ADDRESS = "239.255.255.250"
    private const val SSDP_PORT = 1900

    suspend fun discoverTvs(context: Context, timeoutMs: Int = 3500): List<DiscoveredTv> =
        withContext(Dispatchers.IO) {
            val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            val multicastLock = wifiManager?.createMulticastLock("lg_tv_ssdp_lock")?.apply {
                setReferenceCounted(false)
                acquire()
            }

            val foundByIp = linkedMapOf<String, DiscoveredTv>()
            try {
                val queries = listOf(
                    "urn:lge-com:service:webos-second-screen:1",
                    "ssdp:all"
                )

                DatagramSocket(null).use { socket ->
                    socket.reuseAddress = true
                    socket.soTimeout = 650
                    socket.bind(InetSocketAddress(0))

                    val targetAddress = InetAddress.getByName(SSDP_ADDRESS)
                    for (st in queries) {
                        val payload = buildString {
                            append("M-SEARCH * HTTP/1.1\r\n")
                            append("HOST: $SSDP_ADDRESS:$SSDP_PORT\r\n")
                            append("MAN: \"ssdp:discover\"\r\n")
                            append("MX: 2\r\n")
                            append("ST: $st\r\n")
                            append("\r\n")
                        }.toByteArray(Charsets.UTF_8)

                        val packet = DatagramPacket(payload, payload.size, targetAddress, SSDP_PORT)
                        runCatching { socket.send(packet) }
                    }

                    val deadline = System.currentTimeMillis() + timeoutMs
                    val buffer = ByteArray(4096)

                    while (System.currentTimeMillis() < deadline) {
                        val receivePacket = DatagramPacket(buffer, buffer.size)
                        try {
                            socket.receive(receivePacket)
                        } catch (_: SocketTimeoutException) {
                            continue
                        }

                        val response = String(receivePacket.data, 0, receivePacket.length, Charsets.UTF_8)
                        val senderIp = receivePacket.address.hostAddress ?: continue
                        val headers = parseHeaders(response)
                        val st = headers["st"].orEmpty()
                        val server = headers["server"].orEmpty()
                        val usn = headers["usn"].orEmpty()
                        val location = headers["location"].orEmpty()

                        val looksLikeLgHeader =
                            st.contains("lge-com", ignoreCase = true) ||
                                st.contains("webos", ignoreCase = true) ||
                                server.contains("webos", ignoreCase = true) ||
                                server.contains("lge", ignoreCase = true) ||
                                usn.contains("lge", ignoreCase = true)

                        val xmlInfo = if (location.isNotBlank()) fetchDeviceXmlInfo(location) else null
                        val looksLikeLgXml = xmlInfo?.let {
                            it.manufacturer.contains("LG", ignoreCase = true) ||
                                it.friendlyName.contains("LG", ignoreCase = true) ||
                                it.friendlyName.contains("webOS", ignoreCase = true) ||
                                it.modelName.contains("webOS", ignoreCase = true)
                        } ?: false

                        if (looksLikeLgHeader || looksLikeLgXml) {
                            val mac = lookupMacInArp(senderIp)
                            val candidate = DiscoveredTv(
                                ip = senderIp,
                                name = xmlInfo?.friendlyName?.ifBlank { "LG Smart TV" } ?: "LG Smart TV",
                                modelName = xmlInfo?.modelName.orEmpty(),
                                usn = usn,
                                mac = mac
                            )
                            val existing = foundByIp[senderIp]
                            if (existing == null || existing.name == "LG Smart TV") {
                                foundByIp[senderIp] = candidate
                            }
                        }
                    }
                }
            } finally {
                runCatching {
                    if (multicastLock?.isHeld == true) {
                        multicastLock.release()
                    }
                }
            }

            foundByIp.values.toList()
        }

    fun lookupMacInArp(ip: String): String {
        return runCatching {
            val arpFile = File("/proc/net/arp")
            if (!arpFile.exists() || !arpFile.canRead()) return ""
            arpFile.readLines().drop(1).forEach { line ->
                val cols = line.trim().split(Regex("\\s+"))
                if (cols.size >= 4 && cols[0] == ip) {
                    val mac = WolSender.normalizeMac(cols[3])
                    if (mac != null && mac != "00:00:00:00:00:00") {
                        return mac
                    }
                }
            }
            ""
        }.getOrDefault("")
    }

    private fun parseHeaders(raw: String): Map<String, String> {
        val map = mutableMapOf<String, String>()
        raw.lines().drop(1).forEach { line ->
            val idx = line.indexOf(':')
            if (idx > 0) {
                val key = line.substring(0, idx).trim().lowercase()
                val value = line.substring(idx + 1).trim()
                map[key] = value
            }
        }
        return map
    }

    private data class DeviceXmlInfo(
        val friendlyName: String,
        val modelName: String,
        val manufacturer: String
    )

    private fun fetchDeviceXmlInfo(locationUrl: String): DeviceXmlInfo? {
        return runCatching {
            val conn = (URL(locationUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 1200
                readTimeout = 1200
                requestMethod = "GET"
            }
            conn.inputStream.bufferedReader().use { reader ->
                val xml = reader.readText()
                DeviceXmlInfo(
                    friendlyName = extractXmlTag(xml, "friendlyName"),
                    modelName = extractXmlTag(xml, "modelName"),
                    manufacturer = extractXmlTag(xml, "manufacturer")
                )
            }
        }.getOrNull()
    }

    private fun extractXmlTag(xml: String, tag: String): String {
        val regex = Regex("<$tag>(.*?)</$tag>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
        return regex.find(xml)?.groupValues?.getOrNull(1)?.trim().orEmpty()
    }
}
