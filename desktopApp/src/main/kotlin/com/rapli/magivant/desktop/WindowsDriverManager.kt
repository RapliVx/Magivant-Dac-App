package com.rapli.magivant.desktop

import com.sun.jna.platform.win32.Advapi32Util
import com.sun.jna.platform.win32.WinReg
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.TimeUnit

sealed interface WindowsDriverInstallResult {
    data object Installed : WindowsDriverInstallResult
    data object Cancelled : WindowsDriverInstallResult
    data class DownloadFailed(val message: String) : WindowsDriverInstallResult
    data class ChecksumMismatch(val actualSha256: String) : WindowsDriverInstallResult
    data class Failed(val message: String) : WindowsDriverInstallResult
}

object WindowsDriverManager {
    const val OFFICIAL_DOWNLOAD_PAGE = "https://www.leteciel.com/en/downloads/"
    const val OFFICIAL_DRIVER_URL = "https://www.leteciel.com/downloads/LETECIEL_USB_Audio_Driver_WHQL_Setup.exe"
    const val EXPECTED_SHA256 = "33160884279e05a03503b5d291679ae41925b02df408618ea675019e50592a08"
    private const val SERVICE_KEY = "SYSTEM\\CurrentControlSet\\Services\\CTUAC2"
    private const val MAX_DOWNLOAD_BYTES = 32L * 1024L * 1024L

    fun isDriverInstalled(): Boolean {
        if (!DesktopPlatform.isWindows) return false
        return runCatching {
            Advapi32Util.registryKeyExists(WinReg.HKEY_LOCAL_MACHINE, SERVICE_KEY)
        }.getOrDefault(false)
    }

    internal fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(8192)
        file.inputStream().use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    internal fun verifySha256(actual: String, expected: String = EXPECTED_SHA256): Boolean =
        actual.trim().lowercase(Locale.ROOT) == expected.trim().lowercase(Locale.ROOT)

    internal fun classifyInstallerExitCode(exitCode: Int): WindowsDriverInstallResult = when (exitCode) {
        0 -> WindowsDriverInstallResult.Installed
        1223 -> WindowsDriverInstallResult.Cancelled // ERROR_CANCELLED (UAC prompt declined)
        else -> WindowsDriverInstallResult.Failed("Installer exited with code $exitCode")
    }

    suspend fun downloadAndInstallDriver(): WindowsDriverInstallResult = withContext(Dispatchers.IO) {
        if (!DesktopPlatform.isWindows) {
            return@withContext WindowsDriverInstallResult.Failed("Windows driver installation is only available on Windows.")
        }

        val tempFile = runCatching {
            File.createTempFile("leteciel_whql_driver_", ".exe")
        }.getOrElse { err ->
            return@withContext WindowsDriverInstallResult.DownloadFailed(err.message ?: "Cannot create temporary file.")
        }

        try {
            val downloadError = downloadToFile(OFFICIAL_DRIVER_URL, tempFile)
            if (downloadError != null) {
                return@withContext WindowsDriverInstallResult.DownloadFailed(downloadError)
            }

            val actualHash = runCatching { computeSha256(tempFile) }.getOrElse { err ->
                return@withContext WindowsDriverInstallResult.DownloadFailed(err.message ?: "Cannot compute driver checksum.")
            }
            if (!verifySha256(actualHash)) {
                return@withContext WindowsDriverInstallResult.ChecksumMismatch(actualHash)
            }

            runElevatedSilentInstaller(tempFile)
        } finally {
            runCatching { tempFile.delete() }
        }
    }

    private fun downloadToFile(url: String, target: File): String? {
        var connection: HttpURLConnection? = null
        return try {
            val uri = URI(url)
            if (!uri.scheme.equals("https", ignoreCase = true)) {
                return "Refusing non-HTTPS driver download URL."
            }
            connection = (uri.toURL().openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = true
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("User-Agent", "Magivant-DAC-App")
            }
            val code = connection.responseCode
            if (code !in 200..299) {
                return "Server returned HTTP $code."
            }
            val contentLength = connection.contentLengthLong
            if (contentLength > MAX_DOWNLOAD_BYTES) {
                return "Driver package exceeds the 32 MB safety limit."
            }

            var total = 0L
            connection.inputStream.use { input ->
                target.outputStream().use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        total += read
                        if (total > MAX_DOWNLOAD_BYTES) {
                            return "Driver download exceeded the 32 MB safety limit."
                        }
                        output.write(buffer, 0, read)
                    }
                }
            }
            if (total <= 0L) "Downloaded driver file is empty." else null
        } catch (error: Exception) {
            error.message ?: "Download failed."
        } finally {
            connection?.disconnect()
        }
    }

    private fun runElevatedSilentInstaller(installerFile: File): WindowsDriverInstallResult {
        val escapedPath = installerFile.absolutePath.replace("'", "''")
        val script = try {
            "\$ErrorActionPreference='Stop'; " +
                "try { \$p = Start-Process -FilePath '$escapedPath' -ArgumentList '/S' -Verb RunAs -Wait -PassThru; exit \$p.ExitCode } " +
                "catch { if (\$_.Exception.InnerException -and \$_.Exception.InnerException.NativeErrorCode -eq 1223) { exit 1223 }; " +
                "if (\$_.Exception.Message -match 'canceled by the user|cancelled by the user') { exit 1223 }; exit 1 }"
        } catch (error: Exception) {
            return WindowsDriverInstallResult.Failed(error.message ?: "Cannot prepare installer command.")
        }

        return runCatching {
            val process = ProcessBuilder(
                "powershell.exe",
                "-NoProfile",
                "-NonInteractive",
                "-Command",
                script
            ).redirectErrorStream(true).start()
            val finished = process.waitFor(180, TimeUnit.SECONDS)
            if (!finished) {
                process.destroyForcibly()
                return@runCatching WindowsDriverInstallResult.Failed("Driver installer timed out.")
            }
            classifyInstallerExitCode(process.exitValue())
        }.getOrElse { err ->
            WindowsDriverInstallResult.Failed(err.message ?: "Failed to launch driver installer.")
        }
    }
}
