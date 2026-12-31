package com.rapli.magivant.desktop

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.nio.file.Files

sealed interface UdevInstallResult {
    data object Installed : UdevInstallResult
    data object Cancelled : UdevInstallResult
    data object PolkitUnavailable : UdevInstallResult
    data class Failed(val message: String) : UdevInstallResult
}

object LinuxUdevRuleManager {
    const val RULE_FILE_NAME = "70-magivant-dac.rules"

    const val RULE_CONTENT =
        "# Leteciel Magivant CS43198 USB DAC (universal Linux udev rules)\n" +
            "# Supports systemd-udev, elogind, eudev, ConsoleKit, seatd, and non-logind systems.\n" +
            "ACTION!=\"remove\", SUBSYSTEM==\"usb\", ATTR{idVendor}==\"2fc6\", ATTR{idProduct}==\"f13a\", MODE=\"0666\", TAG+=\"uaccess\", TAG+=\"udev-acl\"\n" +
            "ACTION!=\"remove\", SUBSYSTEM==\"usb\", ATTR{idVendor}==\"2fc6\", ATTR{idProduct}==\"f13b\", MODE=\"0666\", TAG+=\"uaccess\", TAG+=\"udev-acl\""

    private val defaultRuleFiles = listOf(
        File("/etc/udev/rules.d/$RULE_FILE_NAME"),
        File("/usr/lib/udev/rules.d/$RULE_FILE_NAME"),
        File("/lib/udev/rules.d/$RULE_FILE_NAME"),
        File("/run/udev/rules.d/$RULE_FILE_NAME"),
        File("/run/current-system/sw/lib/udev/rules.d/$RULE_FILE_NAME")
    )

    private val INSTALL_SCRIPT = """
        set -eu
        PATH="/usr/sbin:/usr/bin:/sbin:/bin:${'$'}{PATH:-}"
        mkdir -p /etc/udev/rules.d
        cp "${'$'}1" /etc/udev/rules.d/$RULE_FILE_NAME
        chmod 0644 /etc/udev/rules.d/$RULE_FILE_NAME
        if command -v udevadm >/dev/null 2>&1; then
            udevadm control --reload-rules 2>/dev/null || udevadm control --reload 2>/dev/null || true
            udevadm trigger --action=change --subsystem-match=usb --attr-match=idVendor=2fc6 2>/dev/null || udevadm trigger --subsystem-match=usb 2>/dev/null || true
            udevadm settle --timeout=3 2>/dev/null || true
        fi
        for dev in /sys/bus/usb/devices/*; do
            [ -r "${'$'}dev/idVendor" ] && [ -r "${'$'}dev/idProduct" ] || continue
            vid=${'$'}(cat "${'$'}dev/idVendor" 2>/dev/null || true)
            pid=${'$'}(cat "${'$'}dev/idProduct" 2>/dev/null || true)
            if [ "${'$'}vid" = "2fc6" ] && { [ "${'$'}pid" = "f13a" ] || [ "${'$'}pid" = "f13b" ]; }; then
                bus=${'$'}(cat "${'$'}dev/busnum" 2>/dev/null || true)
                num=${'$'}(cat "${'$'}dev/devnum" 2>/dev/null || true)
                if [ -n "${'$'}bus" ] && [ -n "${'$'}num" ]; then
                    node=${'$'}(printf '/dev/bus/usb/%03d/%03d' "${'$'}bus" "${'$'}num")
                    [ -e "${'$'}node" ] && chmod 0666 "${'$'}node" 2>/dev/null || true
                fi
            fi
        done
    """.trimIndent()

    fun isRuleInstalled(ruleFiles: List<File> = defaultRuleFiles): Boolean =
        ruleFiles.any { file ->
            if (!file.isFile || !file.canRead()) return@any false
            val text = runCatching { file.readText() }.getOrNull() ?: return@any false
            val hasIds = text.contains("2fc6", ignoreCase = true) &&
                text.contains("f13a", ignoreCase = true) &&
                text.contains("f13b", ignoreCase = true)
            val hasPermission = text.contains("MODE=\"0666\"", ignoreCase = true) ||
                text.contains("MODE=\"0660\"", ignoreCase = true) ||
                text.contains("uaccess", ignoreCase = true)
            hasIds && hasPermission
        }

    internal fun classifyExitCode(exitCode: Int, output: String): UdevInstallResult = when (exitCode) {
        0 -> UdevInstallResult.Installed
        126 -> UdevInstallResult.Cancelled
        127 -> UdevInstallResult.PolkitUnavailable
        else -> UdevInstallResult.Failed(output.trim().ifBlank { "Exit code $exitCode" })
    }

    internal fun isRunningAsRoot(procStatusFile: File = File("/proc/self/status")): Boolean {
        val statusText = runCatching { procStatusFile.readText() }.getOrNull() ?: return false
        val uidLine = statusText.lineSequence()
            .firstOrNull { it.startsWith("Uid:") }
            ?: return false
        val columns = uidLine.removePrefix("Uid:").trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        val effectiveUid = columns.getOrNull(1) ?: columns.firstOrNull()
        return effectiveUid == "0"
    }

    suspend fun installRule(): UdevInstallResult = withContext(Dispatchers.IO) {
        val tempFile = Files.createTempFile("magivant-udev-", ".rules")
        try {
            Files.writeString(tempFile, RULE_CONTENT + "\n")
            val command = if (isRunningAsRoot()) {
                listOf("sh", "-c", INSTALL_SCRIPT, "_", tempFile.toAbsolutePath().toString())
            } else {
                listOf("pkexec", "sh", "-c", INSTALL_SCRIPT, "_", tempFile.toAbsolutePath().toString())
            }
            val process = try {
                ProcessBuilder(command)
                    .redirectErrorStream(true)
                    .start()
            } catch (_: IOException) {
                return@withContext UdevInstallResult.PolkitUnavailable
            }
            val output = process.inputStream.bufferedReader().use { it.readText() }
            val exitCode = process.waitFor()
            classifyExitCode(exitCode, output)
        } finally {
            runCatching { Files.deleteIfExists(tempFile) }
        }
    }
}
