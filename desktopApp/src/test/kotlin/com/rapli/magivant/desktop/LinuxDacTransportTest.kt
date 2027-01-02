package com.rapli.magivant.desktop

import org.junit.Assert.assertArrayEquals
import org.junit.Assume.assumeTrue
import org.junit.Test

class LinuxDacTransportTest {
    @Test
    fun loadsBundledUsbLibraryWithoutRequiringAConnectedDac() {
        assumeTrue("libusb4java native library is only bundled on Linux", DesktopPlatform.isLinux)
        val transport = LinuxDacTransport()
        try {
            transport.initialize()
        } finally {
            transport.close()
        }
    }

    @Test
    fun commandPayloadMatchesTheSharedDacProtocol() {
        assertArrayEquals(
            byteArrayOf(0xC1.toByte(), 0xA7.toByte(), 4, 60, 0, 0, 0xA8.toByte()),
            LinuxDacTransport.createPayload(4, 60)
        )
    }
}
