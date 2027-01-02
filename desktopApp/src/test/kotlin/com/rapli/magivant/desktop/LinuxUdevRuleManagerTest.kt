package com.rapli.magivant.desktop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class LinuxUdevRuleManagerTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun isRuleInstalledReturnsTrueWhenValidRuleFileExists() {
        val ruleFile = tempFolder.newFile(LinuxUdevRuleManager.RULE_FILE_NAME)
        ruleFile.writeText(LinuxUdevRuleManager.RULE_CONTENT)
        assertTrue(LinuxUdevRuleManager.isRuleInstalled(listOf(ruleFile)))
    }

    @Test
    fun isRuleInstalledReturnsFalseWhenFileIsMissing() {
        val missing = tempFolder.root.resolve("missing-${LinuxUdevRuleManager.RULE_FILE_NAME}")
        assertFalse(LinuxUdevRuleManager.isRuleInstalled(listOf(missing)))
    }

    @Test
    fun isRuleInstalledReturnsFalseWhenRuleIsIncomplete() {
        val partial = tempFolder.newFile("partial-${LinuxUdevRuleManager.RULE_FILE_NAME}")
        partial.writeText(
            "SUBSYSTEM==\"usb\", ENV{DEVTYPE}==\"usb_device\", ATTR{idVendor}==\"2fc6\", ATTR{idProduct}==\"f13a\", TAG+=\"uaccess\""
        )
        assertFalse(LinuxUdevRuleManager.isRuleInstalled(listOf(partial)))
    }

    @Test
    fun classifyExitCodeMapsKnownCodes() {
        assertEquals(UdevInstallResult.Installed, LinuxUdevRuleManager.classifyExitCode(0, ""))
        assertEquals(UdevInstallResult.Cancelled, LinuxUdevRuleManager.classifyExitCode(126, "cancelled"))
        assertEquals(UdevInstallResult.PolkitUnavailable, LinuxUdevRuleManager.classifyExitCode(127, "not found"))
        assertEquals(
            UdevInstallResult.Failed("permission denied"),
            LinuxUdevRuleManager.classifyExitCode(1, "  permission denied  \n")
        )
        assertEquals(
            UdevInstallResult.Failed("Exit code 2"),
            LinuxUdevRuleManager.classifyExitCode(2, "   ")
        )
    }

    @Test
    fun isRunningAsRootParsesEffectiveUid() {
        val rootStatus = tempFolder.newFile("status-root")
        rootStatus.writeText("Name:\tjava\nUid:\t1000\t0\t0\t0\n")
        assertTrue(LinuxUdevRuleManager.isRunningAsRoot(rootStatus))

        val userStatus = tempFolder.newFile("status-user")
        userStatus.writeText("Name:\tjava\nUid:\t1000\t1000\t1000\t1000\n")
        assertFalse(LinuxUdevRuleManager.isRunningAsRoot(userStatus))
    }

    @Test
    fun embeddedRuleMatchesRepoRuleFile() {
        val repoRuleFile = File("../linux/${LinuxUdevRuleManager.RULE_FILE_NAME}")
        assertTrue("Expected repo rule file at ${repoRuleFile.absolutePath}", repoRuleFile.isFile)
        assertEquals(
            repoRuleFile.readText().replace("\r\n", "\n").trim(),
            LinuxUdevRuleManager.RULE_CONTENT.replace("\r\n", "\n").trim()
        )
    }

    @Test
    fun ruleContentIncludesUniversalPermissionsAndSupportedIds() {
        val rule = LinuxUdevRuleManager.RULE_CONTENT
        assertTrue(rule.contains("MODE=\"0666\""))
        assertTrue(rule.contains("TAG+=\"uaccess\""))
        assertTrue(rule.contains("TAG+=\"udev-acl\""))
        assertTrue(rule.contains("f13a"))
        assertTrue(rule.contains("f13b"))
    }
}
