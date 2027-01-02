package com.rapli.magivant.desktop

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class DesktopPlatformTest {
    @Test
    fun detectOsClassifiesWindowsLinuxAndOther() {
        assertEquals(DesktopOs.WINDOWS, DesktopPlatform.detectOs("Windows 11"))
        assertEquals(DesktopOs.WINDOWS, DesktopPlatform.detectOs("Windows 10"))
        assertEquals(DesktopOs.LINUX, DesktopPlatform.detectOs("Linux"))
        assertEquals(DesktopOs.OTHER, DesktopPlatform.detectOs("Mac OS X"))
    }

    @Test
    fun appDataDirectoryUsesLocalAppDataOnWindows() {
        val dir = DesktopPlatform.appDataDirectory(
            os = DesktopOs.WINDOWS,
            env = mapOf("LOCALAPPDATA" to "/mock/local", "APPDATA" to "/mock/roaming"),
            userHome = "/mock/home"
        )
        assertEquals(File("/mock/local", "Magivant-DAC").path, dir.path)
    }

    @Test
    fun appDataDirectoryFallsBackToAppDataThenUserHomeOnWindows() {
        val roaming = DesktopPlatform.appDataDirectory(
            os = DesktopOs.WINDOWS,
            env = mapOf("APPDATA" to "/mock/roaming"),
            userHome = "/mock/home"
        )
        assertEquals(File("/mock/roaming", "Magivant-DAC").path, roaming.path)

        val homeFallback = DesktopPlatform.appDataDirectory(
            os = DesktopOs.WINDOWS,
            env = emptyMap(),
            userHome = "/mock/home"
        )
        assertEquals(File("/mock/home/AppData/Local", "Magivant-DAC").path, homeFallback.path)
    }

    @Test
    fun appDataDirectoryUsesXdgDataHomeOnLinux() {
        val dir = DesktopPlatform.appDataDirectory(
            os = DesktopOs.LINUX,
            env = mapOf("XDG_DATA_HOME" to "/mock/xdg"),
            userHome = "/mock/home"
        )
        assertEquals(File("/mock/xdg", "magivant-dac").path, dir.path)

        val fallback = DesktopPlatform.appDataDirectory(
            os = DesktopOs.LINUX,
            env = emptyMap(),
            userHome = "/mock/home"
        )
        assertEquals(File("/mock/home/.local/share", "magivant-dac").path, fallback.path)
    }
}
