package com.rapli.magivant.desktop

import com.rapli.magivant.ui.DacPreset
import com.rapli.magivant.ui.PresetStore
import com.rapli.magivant.usb.DacVolume
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.util.UUID
import java.util.prefs.Preferences

class DesktopDacControllerTest {
    private lateinit var tempDir: File
    private lateinit var presetStore: PresetStore
    private lateinit var prefs: Preferences
    private lateinit var transport: FakeDesktopDacTransport
    private val controllers = mutableListOf<DesktopDacController>()

    @Before
    fun setUp() {
        tempDir = Files.createTempDirectory("magivant-desktop-test-").toFile()
        presetStore = PresetStore(File(tempDir, "presets"))
        prefs = Preferences.userRoot().node("com/rapli/magivant-dac-test-${UUID.randomUUID()}")
        transport = FakeDesktopDacTransport()
    }

    @After
    fun tearDown() {
        controllers.forEach(DesktopDacController::close)
        controllers.clear()
        runCatching { prefs.removeNode() }
        tempDir.deleteRecursively()
    }

    private fun createController(pollIntervalMs: Long = 50_000L): DesktopDacController =
        DesktopDacController(
            transport = transport,
            presetStore = presetStore,
            preferences = prefs,
            pollIntervalMs = pollIntervalMs,
            commandDelayMs = 1L
        ).also { controllers.add(it) }

    private fun awaitCondition(timeoutMs: Long = 3_000L, predicate: () -> Boolean) = runBlocking {
        withTimeout(timeoutMs) {
            while (!predicate()) delay(10)
        }
    }

    @Test
    fun connectSyncsHardwareAndAppliesStartupPresetBeforeFinishingSync() {
        val startup = DacPreset(
            name = "IEM Safe",
            volumeIndex = 24,
            balanceBaseValue = -2,
            isHighGain = true,
            digitalFilterPos = 3,
            ledPos = 1,
            rawVolumeReg = DacVolume.registerValues[24],
            schemaVersion = 2
        )
        presetStore.savePreset(startup)
        prefs.put("startup_preset_name", startup.name)

        val controller = createController()
        controller.connect()
        awaitCondition { controller.uiState.value.hasDeviceState && !controller.uiState.value.isSyncing }

        val state = controller.uiState.value
        assertTrue(state.isConnected)
        assertEquals("1.2.3", state.firmwareVersion)
        assertEquals("UAC 2.0", state.bridgeModeText)
        assertEquals("PCM 96.0 kHz", state.sampleRateText)
        assertEquals(startup.name, state.activePresetName)
        assertEquals(24, state.volumeIndex)
        assertEquals(-2, state.balanceBaseValue)
        assertTrue(state.isHighGain)
        assertEquals(3, state.digitalFilterPos)
        assertEquals(1, state.ledPos)
    }

    @Test
    fun connectClampsHardwareVolumeToConfiguredMaxLimit() {
        transport.rawVolumeReg = DacVolume.registerValues[55]
        prefs.putInt("max_volume_index", 30)

        val controller = createController()
        controller.connect()
        awaitCondition { controller.uiState.value.hasDeviceState && !controller.uiState.value.isSyncing }

        assertEquals(DacVolume.registerValues[30], transport.rawVolumeReg)
        assertEquals(30, controller.uiState.value.volumeIndex)
    }

    @Test
    fun applyPresetMutesAppliesSettingsRestoresLimitedVolumeAndMarksActive() {
        val preset = DacPreset(
            name = "Headphones",
            volumeIndex = 40,
            balanceBaseValue = 3,
            isHighGain = true,
            digitalFilterPos = 4,
            ledPos = 2,
            rawVolumeReg = DacVolume.registerValues[40],
            schemaVersion = 2
        )
        presetStore.savePreset(preset)

        val controller = createController()
        controller.connect()
        awaitCondition { controller.uiState.value.hasDeviceState && !controller.uiState.value.isSyncing }

        transport.commands.clear()
        controller.applyPreset(preset)
        awaitCondition { controller.uiState.value.activePresetName == preset.name }

        assertEquals(4.toByte(), transport.commands.first().first)
        assertEquals(0xFF.toByte(), transport.commands.first().second)
        assertEquals(4.toByte(), transport.commands.last().first)
        assertEquals(DacVolume.registerValues[40].toByte(), transport.commands.last().second)
    }

    @Test
    fun applyPresetDoesNotMarkActiveWhenClampedByMaxVolumeLimit() {
        prefs.putInt("max_volume_index", 25)
        val loudPreset = DacPreset(
            name = "Loud",
            volumeIndex = 50,
            balanceBaseValue = 0,
            isHighGain = false,
            digitalFilterPos = 2,
            ledPos = 0,
            rawVolumeReg = DacVolume.registerValues[50],
            schemaVersion = 2
        )
        presetStore.savePreset(loudPreset)

        val controller = createController()
        controller.connect()
        awaitCondition { controller.uiState.value.hasDeviceState && !controller.uiState.value.isSyncing }

        controller.applyPreset(loudPreset)
        awaitCondition { controller.uiState.value.digitalFilterPos == 2 }

        assertEquals(25, controller.uiState.value.volumeIndex)
        assertEquals("", controller.uiState.value.activePresetName)
    }

    @Test
    fun deletePresetClearsStartupPresetAndActivePreset() {
        val preset = DacPreset(
            name = "Daily",
            volumeIndex = 30,
            balanceBaseValue = 0,
            isHighGain = false,
            digitalFilterPos = 0,
            ledPos = 0,
            rawVolumeReg = DacVolume.registerValues[30],
            schemaVersion = 2
        )
        presetStore.savePreset(preset)
        prefs.put("startup_preset_name", preset.name)

        val controller = createController()
        controller.connect()
        awaitCondition { controller.uiState.value.activePresetName == preset.name && !controller.uiState.value.isSyncing }

        controller.deletePreset(preset)
        awaitCondition { controller.presets.value.isEmpty() }

        assertEquals("", controller.uiState.value.activePresetName)
        assertEquals("", controller.uiState.value.startupPresetName)
        assertEquals("", prefs.get("startup_preset_name", "missing"))
    }

    @Test
    fun pollingToleratesTransientFailuresAndDisconnectsAfterThreeConsecutiveErrors() {
        val controller = createController(pollIntervalMs = 25L)
        controller.connect()
        awaitCondition { controller.uiState.value.hasDeviceState && !controller.uiState.value.isSyncing }

        transport.remainingReadFailures = 1
        awaitCondition { controller.uiState.value.errorMessage != null }
        assertTrue(controller.uiState.value.isConnected)
        controller.clearError()

        transport.remainingReadFailures = 5
        awaitCondition { !controller.uiState.value.isConnected }
        assertFalse(controller.uiState.value.hasDeviceState)
        assertNotNull(controller.uiState.value.errorMessage)
    }

    @Test
    fun refreshResyncsFirmwareAndHardwareState() {
        val controller = createController()
        controller.connect()
        awaitCondition { controller.uiState.value.hasDeviceState && !controller.uiState.value.isSyncing }

        transport.firmware = byteArrayOf(2, 0, 1)
        transport.sampleRate = 0x06
        controller.refresh()
        awaitCondition {
            controller.uiState.value.firmwareVersion == "2.0.1" &&
                controller.uiState.value.sampleRateText == "PCM 192.0 kHz" &&
                !controller.uiState.value.isSyncing
        }
    }

    @Test
    fun disconnectResetsDeviceStateWhilePreservingUserLimits() {
        prefs.putInt("max_volume_index", 42)
        val controller = createController()
        controller.connect()
        awaitCondition { controller.uiState.value.hasDeviceState && !controller.uiState.value.isSyncing }

        controller.disconnect()
        awaitCondition { !controller.uiState.value.isConnected }

        val state = controller.uiState.value
        assertFalse(state.hasDeviceState)
        assertEquals(42, state.maxVolumeIndex)
        assertNull(state.errorMessage)
    }

    @Test
    fun saveImportAndExportPresetRoundTrip() {
        val controller = createController()
        controller.connect()
        awaitCondition { controller.uiState.value.hasDeviceState && !controller.uiState.value.isSyncing }

        controller.saveCurrentPreset("ExportMe")
        awaitCondition { controller.presets.value.any { it.name == "ExportMe" } }
        val saved = controller.presets.value.first { it.name == "ExportMe" }

        val exportedFile = File(tempDir, "exported.json")
        controller.exportPreset(exportedFile, saved)
        awaitCondition { exportedFile.isFile && exportedFile.length() > 0 }

        controller.deletePreset(saved)
        awaitCondition { controller.presets.value.none { it.name == "ExportMe" } }

        controller.importPreset(exportedFile)
        awaitCondition { controller.presets.value.any { it.name == "ExportMe" } }
    }

    private class FakeDesktopDacTransport : DesktopDacTransport {
        var firmware: ByteArray = byteArrayOf(1, 2, 3)
        var bridgeMode: Int = 1
        var sampleRate: Int = 0x04
        var rawVolumeReg: Int = DacVolume.registerValues[30]
        var leftAtten: Int = 0
        var rightAtten: Int = 0
        var filter: Int = 0
        var gain: Int = 0
        var led: Int = 0
        var remainingReadFailures: Int = 0
        val commands = mutableListOf<Triple<Byte, Byte, Byte>>()

        override suspend fun connect(): ConnectedDac = ConnectedDac(0xF13B)

        override suspend fun sendCommand(commandId: Byte, value1: Byte, value2: Byte, value3: Byte) {
            commands.add(Triple(commandId, value1, value2))
            when (commandId.toInt()) {
                1 -> filter = value1.toInt() and 0xFF
                2 -> gain = value1.toInt() and 0xFF
                4 -> rawVolumeReg = value1.toInt() and 0xFF
                5 -> {
                    leftAtten = value1.toInt() and 0xFF
                    rightAtten = value2.toInt() and 0xFF
                }
                6 -> led = value1.toInt() and 0xFF
            }
        }

        override suspend fun readData(commandId: Byte): ByteArray {
            if (remainingReadFailures > 0) {
                remainingReadFailures--
                throw IOException("Injected USB read failure")
            }
            return when (commandId.toInt() and 0xFF) {
                0xA0 -> byteArrayOf(0, 0, 0, firmware[0], firmware[1], firmware[2], 0)
                0xA1 -> byteArrayOf(0, 0, 0, sampleRate.toByte(), 0, 0, 0)
                0xA2 -> byteArrayOf(0, 0, 0, 0, rawVolumeReg.toByte(), leftAtten.toByte(), rightAtten.toByte())
                0xA3 -> byteArrayOf(0, 0, 0, filter.toByte(), gain.toByte(), led.toByte(), 0)
                0xA4 -> byteArrayOf(0, 0, 0, 0, bridgeMode.toByte(), 0, 0)
                else -> ByteArray(7)
            }
        }

        override suspend fun disconnect() = Unit
        override fun close() = Unit
    }
}
