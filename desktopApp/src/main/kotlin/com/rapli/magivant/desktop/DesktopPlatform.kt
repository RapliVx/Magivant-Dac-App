package com.rapli.magivant.desktop

import java.io.File

enum class DesktopOs {
    LINUX,
    WINDOWS,
    OTHER
}

object DesktopPlatform {
    fun detectOs(osName: String = System.getProperty("os.name").orEmpty()): DesktopOs {
        val normalized = osName.lowercase()
        return when {
            "win" in normalized -> DesktopOs.WINDOWS
            "linux" in normalized -> DesktopOs.LINUX
            else -> DesktopOs.OTHER
        }
    }

    val currentOs: DesktopOs
        get() = detectOs()

    val isLinux: Boolean
        get() = currentOs == DesktopOs.LINUX

    val isWindows: Boolean
        get() = currentOs == DesktopOs.WINDOWS

    fun appDataDirectory(
        os: DesktopOs = currentOs,
        env: Map<String, String> = System.getenv(),
        userHome: String = System.getProperty("user.home").orEmpty()
    ): File = when (os) {
        DesktopOs.WINDOWS -> {
            val base = env["LOCALAPPDATA"]?.takeIf(String::isNotBlank)?.let(::File)
                ?: env["APPDATA"]?.takeIf(String::isNotBlank)?.let(::File)
                ?: File(userHome, "AppData/Local")
            File(base, "Magivant-DAC")
        }
        DesktopOs.LINUX, DesktopOs.OTHER -> {
            val dataHome = env["XDG_DATA_HOME"]?.takeIf(String::isNotBlank)?.let(::File)
                ?: File(userHome, ".local/share")
            File(dataHome, "magivant-dac")
        }
    }

    fun createDefaultTransport(os: DesktopOs = currentOs): DesktopDacTransport = when (os) {
        DesktopOs.WINDOWS -> WindowsComtrueKsTransport()
        DesktopOs.LINUX, DesktopOs.OTHER -> LinuxDacTransport()
    }
}
