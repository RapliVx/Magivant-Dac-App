package com.rapli.magivant.desktop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopFilePickerTest {
    @Test
    fun prefersKdialogOnKdeAndZenityElsewhere() {
        assertEquals(LinuxDialogBackend.KDIALOG, preferredLinuxBackends("KDE").first())
        assertEquals(LinuxDialogBackend.KDIALOG, preferredLinuxBackends("ubuntu:plasma").first())
        assertEquals(LinuxDialogBackend.ZENITY, preferredLinuxBackends("Hyprland").first())
        assertEquals(LinuxDialogBackend.ZENITY, preferredLinuxBackends("GNOME").first())
        assertEquals(LinuxDialogBackend.ZENITY, preferredLinuxBackends(null).first())
    }

    @Test
    fun buildZenityArgsUsesCaseInsensitiveGlobsAndNoDeprecatedOverwriteFlag() {
        val filters = listOf(FileFilterSpec("Image files", listOf("png", "webp")))
        val openArgs = buildZenityArgs("Pick banner", save = false, startPath = "/tmp/", filters = filters)
        assertTrue("--file-selection" in openArgs)
        assertFalse("--save" in openArgs)
        assertFalse("--confirm-overwrite" in openArgs)
        assertTrue("--filename=/tmp/" in openArgs)
        assertTrue("--file-filter=Image files | *.png *.PNG *.webp *.WEBP" in openArgs)
        assertTrue("--file-filter=All files | *" in openArgs)

        val saveArgs = buildZenityArgs("Export preset", save = true, startPath = "/tmp/preset.json", filters = filters)
        assertTrue("--save" in saveArgs)
        assertFalse("--confirm-overwrite" in saveArgs)
    }

    @Test
    fun buildKdialogArgsFormatsQtFilterString() {
        val filters = listOf(FileFilterSpec("JSON presets", listOf("json")))
        val openArgs = buildKdialogArgs("Import preset", save = false, startPath = "/tmp/", filters = filters)
        assertEquals("kdialog", openArgs[0])
        assertTrue("--getopenfilename" in openArgs)
        assertTrue("JSON presets (*.json *.JSON);;All files (*)" in openArgs)

        val saveArgs = buildKdialogArgs("Export preset", save = true, startPath = "/tmp/a.json", filters = filters)
        assertTrue("--getsavefilename" in saveArgs)
        assertEquals("/tmp/a.json", saveArgs[4])
    }
}
