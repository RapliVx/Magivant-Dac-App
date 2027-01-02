package com.rapli.magivant.desktop

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class WindowsComtrueKsProtocolTest {
    @Test
    fun deviceDescriptorPropertyHasExpectedGuidIdAndFlags() {
        val bytes = ComtrueKsProtocol.buildDeviceDescriptorProperty()
        assertEquals(24, bytes.size)
        assertArrayEquals(ComtrueKsProtocol.KSPROPSETID_COMTRUE_BYTES, bytes.copyOfRange(0, 16))
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(0, buf.getInt(16))
        assertEquals(ComtrueKsProtocol.KSPROPERTY_TYPE_GET, buf.getInt(20))
    }

    @Test
    fun vendorWritePropertyMatchesComtrue48ByteLayout() {
        val payload = byteArrayOf(0xC1.toByte(), 0xA7.toByte(), 0x04, 0x10, 0x00, 0x00, 0x14)
        val bytes = ComtrueKsProtocol.buildVendorWriteProperty(payload)
        assertEquals(48, bytes.size)
        assertArrayEquals(ComtrueKsProtocol.KSPROPSETID_COMTRUE_BYTES, bytes.copyOfRange(0, 16))

        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(7, buf.getInt(16))
        assertEquals(ComtrueKsProtocol.KSPROPERTY_TYPE_SET, buf.getInt(20))
        assertEquals(0x20.toByte(), bytes[0x18])
        assertEquals(0xA0.toByte(), bytes[0x19])
        assertEquals(0.toShort(), buf.getShort(0x1A))
        assertEquals(2464.toShort(), buf.getShort(0x1C))
        assertEquals(7, buf.getInt(0x24))
        assertArrayEquals(payload, bytes.copyOfRange(0x28, 0x2F))
        assertEquals(0.toByte(), bytes[0x2F])
    }

    @Test
    fun vendorReadPropertyMatchesComtrue48ByteLayout() {
        val bytes = ComtrueKsProtocol.buildVendorReadProperty()
        assertEquals(48, bytes.size)
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(7, buf.getInt(16))
        assertEquals(ComtrueKsProtocol.KSPROPERTY_TYPE_GET, buf.getInt(20))
        assertEquals(0x20.toByte(), bytes[0x18])
        assertEquals(0xA1.toByte(), bytes[0x19])
        assertEquals(2464.toShort(), buf.getShort(0x1C))
        assertEquals(0, buf.getInt(0x24))
        assertArrayEquals(ByteArray(7), bytes.copyOfRange(0x28, 0x2F))
    }

    @Test
    fun parseDeviceDescriptorExtractsLittleEndianVidPid() {
        val desc = ByteArray(18)
        desc[8] = 0xC6.toByte()
        desc[9] = 0x2F
        desc[10] = 0x3B
        desc[11] = 0xF1.toByte()
        assertEquals(0x2FC6 to 0xF13B, ComtrueKsProtocol.parseDeviceDescriptorVidPid(desc))
        assertNull(ComtrueKsProtocol.parseDeviceDescriptorVidPid(ByteArray(11)))
    }
}
