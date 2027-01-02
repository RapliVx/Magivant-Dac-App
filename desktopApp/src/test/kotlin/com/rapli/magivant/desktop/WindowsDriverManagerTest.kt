package com.rapli.magivant.desktop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class WindowsDriverManagerTest {
    @Test
    fun sha256ComputationAndVerificationWork() {
        val temp = File.createTempFile("magivant_sha_test_", ".bin")
        try {
            temp.writeBytes("magivant".toByteArray(Charsets.UTF_8))
            val actual = WindowsDriverManager.computeSha256(temp)
            assertEquals(
                "f6c726f1dc90a25c6284bc504560d3b5060e962869e3f2c53cbf615468dba64d",
                actual
            )
            assertTrue(WindowsDriverManager.verifySha256(actual.uppercase(), actual))
            assertFalse(WindowsDriverManager.verifySha256("deadbeef", actual))
        } finally {
            temp.delete()
        }
    }

    @Test
    fun installerExitCodesMapToExpectedResults() {
        assertEquals(WindowsDriverInstallResult.Installed, WindowsDriverManager.classifyInstallerExitCode(0))
        assertEquals(WindowsDriverInstallResult.Cancelled, WindowsDriverManager.classifyInstallerExitCode(1223))
        assertTrue(WindowsDriverManager.classifyInstallerExitCode(5) is WindowsDriverInstallResult.Failed)
    }

    @Test
    fun innoSetupScriptMatchesVerifiedDriverSha256() {
        val issFile = sequenceOf(
            File("windows/installer/magivant-dac.iss"),
            File("../windows/installer/magivant-dac.iss")
        ).firstOrNull(File::isFile)
        assertTrue("Expected windows/installer/magivant-dac.iss to exist", issFile != null)
        val content = issFile!!.readText()
        assertTrue(content.contains(WindowsDriverManager.EXPECTED_SHA256))
        assertTrue(content.contains(WindowsDriverManager.OFFICIAL_DRIVER_URL))
    }
}
