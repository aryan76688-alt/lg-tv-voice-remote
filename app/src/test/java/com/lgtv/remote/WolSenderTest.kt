package com.lgtv.remote

import com.lgtv.remote.data.WolSender
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WolSenderTest {

    @Test
    fun normalizesValidMacs() {
        assertEquals("AA:BB:CC:DD:EE:FF", WolSender.normalizeMac("aa-bb-cc-dd-ee-ff"))
        assertEquals("11:22:33:44:55:66", WolSender.normalizeMac("112233445566"))
        assertNull(WolSender.normalizeMac("invalid-mac"))
    }

    @Test
    fun buildsValidMagicPacket() {
        val packet = WolSender.buildMagicPacket("AA:BB:CC:DD:EE:FF")
        assertEquals(102, packet.size)
        for (i in 0 until 6) {
            assertEquals(0xFF.toByte(), packet[i])
        }
        assertEquals(0xAA.toByte(), packet[6])
        assertEquals(0xFF.toByte(), packet[11])
        assertEquals(0xAA.toByte(), packet[96])
        assertEquals(0xFF.toByte(), packet[101])
    }

    @Test
    fun computesSubnetBroadcast() {
        assertEquals("192.168.1.255", WolSender.subnetBroadcastFromIp("192.168.1.45"))
        assertNull(WolSender.subnetBroadcastFromIp("999.1.1.1"))
    }
}
