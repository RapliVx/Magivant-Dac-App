package com.rapli.magivant.desktop

import com.rapli.magivant.ui.DacPreset
import com.rapli.magivant.ui.DacUiState
import com.rapli.magivant.ui.PresetCodec
import com.rapli.magivant.ui.PresetStore
import com.rapli.magivant.usb.Cs43198Spec
import com.rapli.magivant.usb.DacVolume
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.io.IOException
import java.util.prefs.Preferences
import kotlin.coroutines.coroutineContext
import kotlin.math.abs

class DesktopDacController(
    private val transport: DesktopDacTransport = LinuxDacTransport(),
    private val presetStore: PresetStore = PresetStore(presetDirectory()),
    private val preferences: Preferences = Preferences.userRoot().node("com/rapli/magivant-dac"),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val pollIntervalMs: Long = 1000L,
    private val commandDelayMs: Long = 60L
) : AutoCloseable {
    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private val operationMutex = Mutex()
    private val presetMutex = Mutex()
    private val _uiState = MutableStateFlow(
        DacUiState(
            maxVolumeIndex = preferences.getInt("max_volume_index", 60).coerceIn(10, 60),
            startupPresetName = preferences.get("startup_preset_name", "")
        )
    )
    val uiState: StateFlow<DacUiState> = _uiState.asStateFlow()

    private val _presets = MutableStateFlow<List<DacPreset>>(emptyList())
    val presets: StateFlow<List<DacPreset>> = _presets.asStateFlow()

    private val _usbAccessDenied = MutableStateFlow(false)
    val usbAccessDenied: StateFlow<Boolean> = _usbAccessDenied.asStateFlow()
    private val presetLoadJob = scope.launch {
        presetMutex.withLock {
            runCatching { presetStore.getAllPresets() }
                .onSuccess { _presets.value = it }
                .onFailure { showError(it.message ?: "Cannot read saved presets.") }
        }
    }

    @Volatile
    private var activeDevice: ConnectedDac? = null
    private var monitorJob: Job? = null
    private var volumeJob: Job? = null
    private var balanceJob: Job? = null
    private var nextControlRequestId = 0L
    private var volumeRequestId = 0L
    private var balanceRequestId = 0L

    fun connect() {
        scope.launch {
            presetLoadJob.join()
            operationMutex.withLock {
                if (_uiState.value.isConnected || _uiState.value.isSyncing) return@withLock
                _usbAccessDenied.value = false
                _uiState.update {
                    it.copy(
                        isSyncing = true,
                        syncMessage = "Searching for Magivant DAC...",
                        errorMessage = null
                    )
                }
                try {
                    val device = transport.connect()
                        ?: throw IOException("No Magivant DAC found. Connect a supported DAC and try again.")
                    activeDevice = device
                    _uiState.update {
                        it.copy(
                            isConnected = true,
                            syncMessage = "Reading DAC settings...",
                            bridgeModeText = device.name
                        )
                    }
                    syncHardware(includeFirmware = true)
                    _uiState.update { it.copy(hasDeviceState = true) }

                    val startupPresetName = _uiState.value.startupPresetName
                    val startupPreset = _presets.value.firstOrNull { it.name == startupPresetName }
                    if (startupPreset != null) {
                        _uiState.update { it.copy(syncMessage = "Applying '${startupPreset.name}'...") }
                        applyPresetLocked(startupPreset)
                    }

                    _uiState.update { it.copy(isSyncing = false, syncMessage = "") }
                    monitorJob = scope.launch { monitorDevice() }
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    activeDevice = null
                    _usbAccessDenied.value = error is UsbAccessDeniedException
                    runCatching { transport.disconnect() }
                    _uiState.update {
                        it.copy(
                            isConnected = false,
                            hasDeviceState = false,
                            isSyncing = false,
                            isVolumePending = false,
                            isBalancePending = false,
                            syncMessage = "",
                            errorMessage = error.message ?: "Cannot connect to the DAC."
                        )
                    }
                }
            }
        }
    }

    fun disconnect() {
        monitorJob?.cancel()
        monitorJob = null
        volumeJob?.cancel()
        volumeJob = null
        balanceJob?.cancel()
        balanceJob = null
        scope.launch {
            operationMutex.withLock {
                runCatching { transport.disconnect() }
                activeDevice = null
                _usbAccessDenied.value = false
                _uiState.update {
                    DacUiState(
                        maxVolumeIndex = it.maxVolumeIndex,
                        startupPresetName = it.startupPresetName
                    )
                }
            }
        }
    }

    fun refresh() {
        if (!_uiState.value.hasDeviceState || _uiState.value.isSyncing) return
        scope.launch {
            operationMutex.withLock {
                if (!_uiState.value.hasDeviceState || activeDevice == null) return@withLock
                _uiState.update {
                    it.copy(
                        isSyncing = true,
                        syncMessage = "Refreshing DAC settings...",
                        errorMessage = null
                    )
                }
                try {
                    syncHardware(includeFirmware = true)
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    showError(error.message ?: "Cannot refresh DAC settings.")
                } finally {
                    _uiState.update { it.copy(isSyncing = false, syncMessage = "") }
                }
            }
        }
    }

    private suspend fun monitorDevice() {
        var consecutiveFailures = 0
        while (activeDevice != null && coroutineContext.isActive) {
            delay(pollIntervalMs)
            try {
                operationMutex.withLock {
                    if (activeDevice != null) {
                        syncHardware()
                    }
                }
                consecutiveFailures = 0
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                consecutiveFailures++
                if (consecutiveFailures < MAX_POLL_FAILURES) {
                    showError("Cannot refresh DAC state: ${error.message}")
                } else {
                    activeDevice = null
                    runCatching { transport.disconnect() }
                    _uiState.update {
                        it.copy(
                            isConnected = false,
                            hasDeviceState = false,
                            isSyncing = false,
                            isVolumePending = false,
                            isBalancePending = false,
                            syncMessage = "",
                            errorMessage = "The DAC stopped responding: ${error.message}"
                        )
                    }
                    return
                }
            }
        }
    }

    private data class VolumeReadback(
        val volumeIndex: Int,
        val rawVolumeReg: Int,
        val balanceBaseValue: Int
    )

    private suspend fun syncHardware(includeFirmware: Boolean = false) {
        var firmwareVersion: String? = null
        var bridgeModeText: String? = null
        if (includeFirmware) {
            val firmware = transport.readData(0xA0.toByte())
            firmwareVersion = "${firmware.u8(3)}.${firmware.u8(4)}.${firmware.u8(5)}"
            val bridge = transport.readData(0xA4.toByte()).u8(4)
            bridgeModeText = if (bridge == 1) "UAC 2.0" else "UAC Mode $bridge"
        }

        val sampleRate = transport.readData(0xA1.toByte()).u8(3)
        val sampleRateText = Cs43198Spec.decodeSampleRateCode(sampleRate)
        val volume = readVolumeState()

        val settings = transport.readData(0xA3.toByte())
        val filter = settings.u8(3)
        val gain = settings.u8(4)
        val led = settings.u8(5)
        if (filter !in 0..4 || gain !in 0..1 || led !in 0..2) {
            throw IOException("The DAC returned invalid settings.")
        }
        val presets = _presets.value
        _uiState.update { current ->
            val updated = current.copy(
                firmwareVersion = firmwareVersion ?: current.firmwareVersion,
                bridgeModeText = bridgeModeText ?: current.bridgeModeText,
                sampleRateRawCode = sampleRate,
                sampleRateText = sampleRateText,
                volumeIndex = volume.volumeIndex,
                rawVolumeReg = volume.rawVolumeReg,
                balanceBaseValue = volume.balanceBaseValue,
                digitalFilterPos = filter,
                isHighGain = gain == 1,
                ledPos = led
            )
            val activePreset = presets.firstOrNull { it.name == updated.activePresetName }
            if (activePreset != null && !matchesState(updated, activePreset)) {
                updated.copy(activePresetName = "")
            } else {
                updated
            }
        }
    }

    private suspend fun readVolumeState(): VolumeReadback {
        var response = transport.readData(0xA2.toByte())
        var rawVolume = response.u8(4)
        val limitedVolume = DacVolume.limit(rawVolume, _uiState.value.maxVolumeIndex)
        if (rawVolume != limitedVolume) {
            sendCommand(4, limitedVolume.toByte())
            response = transport.readData(0xA2.toByte())
            rawVolume = response.u8(4)
            if (rawVolume < limitedVolume) throw IOException("The DAC rejected the volume limit.")
        }
        val leftBalance = response.u8(5)
        val rightBalance = response.u8(6)
        return VolumeReadback(
            volumeIndex = DacVolume.closestIndex(rawVolume),
            rawVolumeReg = rawVolume,
            balanceBaseValue = if (leftBalance > 0) leftBalance else -rightBalance
        )
    }

    private suspend fun syncVolume() {
        val volume = readVolumeState()
        _uiState.update {
            it.copy(
                volumeIndex = volume.volumeIndex,
                rawVolumeReg = volume.rawVolumeReg,
                balanceBaseValue = volume.balanceBaseValue
            )
        }
    }

    private suspend fun sendCommand(commandId: Int, value1: Byte, value2: Byte = 0) {
        transport.sendCommand(commandId.toByte(), value1, value2)
        if (commandDelayMs > 0L) delay(commandDelayMs)
    }

    private fun queueControlUpdate(isVolume: Boolean, operation: suspend () -> Unit): Job? {
        if (!_uiState.value.hasDeviceState) {
            showError("Connect and sync the DAC first.")
            return null
        }
        val requestId = ++nextControlRequestId
        if (isVolume) {
            volumeRequestId = requestId
            _uiState.update { it.copy(isVolumePending = true) }
            volumeJob?.cancel()
        } else {
            balanceRequestId = requestId
            _uiState.update { it.copy(isBalancePending = true) }
            balanceJob?.cancel()
        }
        val job = launchDeviceOperation(operation)
        job.invokeOnCompletion {
            scope.launch {
                val latestId = if (isVolume) volumeRequestId else balanceRequestId
                if (latestId == requestId) {
                    _uiState.update {
                        if (isVolume) it.copy(isVolumePending = false) else it.copy(isBalancePending = false)
                    }
                }
            }
        }
        if (isVolume) volumeJob = job else balanceJob = job
        return job
    }

    fun setVolume(index: Int) {
        queueControlUpdate(isVolume = true) {
            val clampedIndex = index.coerceIn(0, _uiState.value.maxVolumeIndex)
            sendCommand(4, DacVolume.registerValues[clampedIndex].toByte())
            syncVolume()
            updateActivePreset()
        }
    }

    fun adjustVolumeByHalfDb(stepDelta: Int) {
        launchDeviceOperation {
            val state = _uiState.value
            val raw = DacVolume.limit(state.rawVolumeReg - stepDelta.coerceIn(-1, 1), state.maxVolumeIndex)
            sendCommand(4, raw.toByte())
            syncVolume()
            updateActivePreset()
        }
    }

    fun setBalance(balance: Int) {
        queueControlUpdate(isVolume = false) {
            val safeBalance = balance.coerceIn(-10, 10)
            val amount = abs(safeBalance).toByte()
            sendCommand(5, if (safeBalance > 0) amount else 0, if (safeBalance < 0) amount else 0)
            syncVolume()
            updateActivePreset()
        }
    }

    fun setGain(isHigh: Boolean) = launchDeviceOperation {
        sendCommand(2, if (isHigh) 1 else 0)
        syncHardware()
    }

    fun setDigitalFilter(position: Int) = launchDeviceOperation {
        sendCommand(1, position.coerceIn(0, 4).toByte())
        syncHardware()
    }

    fun setLed(position: Int) = launchDeviceOperation {
        sendCommand(6, position.coerceIn(0, 2).toByte())
        syncHardware()
    }

    fun setMaxVolumeLimit(index: Int) {
        val safeIndex = index.coerceIn(10, 60)
        preferences.putInt("max_volume_index", safeIndex)
        _uiState.update { it.copy(maxVolumeIndex = safeIndex) }
        volumeJob?.cancel()
        if (_uiState.value.hasDeviceState) {
            launchDeviceOperation {
                syncVolume()
                updateActivePreset()
            }
        }
    }

    fun setStartupPreset(name: String) {
        if (name.isNotEmpty() && _presets.value.none { it.name == name }) return
        preferences.put("startup_preset_name", name)
        _uiState.update { it.copy(startupPresetName = name) }
    }

    fun saveCurrentPreset(name: String) {
        val state = _uiState.value
        if (!state.hasDeviceState) return showError("Connect the DAC before saving a preset.")
        val preset = try {
            PresetCodec.validate(state.toPreset(name))
        } catch (error: Exception) {
            showError(error.message ?: "Invalid preset.")
            return
        }
        launchPresetOperation {
            presetStore.savePreset(preset)
            refreshPresets()
            if (matchesCurrentState(preset)) {
                _uiState.update { it.copy(activePresetName = preset.name) }
            }
        }
    }

    fun applyPreset(preset: DacPreset) {
        if (!_uiState.value.hasDeviceState) {
            showError("Connect and sync the DAC before applying '${preset.name}'.")
            return
        }
        volumeJob?.cancel()
        balanceJob?.cancel()
        launchDeviceOperation {
            applyPresetLocked(preset)
        }
    }

    private suspend fun applyPresetLocked(preset: DacPreset) {
        PresetCodec.validate(preset)
        _uiState.update { it.copy(activePresetName = "") }
        sendCommand(4, 0xFF.toByte())
        val balance = preset.balanceBaseValue.coerceIn(-10, 10)
        val amount = abs(balance).toByte()
        sendCommand(5, if (balance > 0) amount else 0, if (balance < 0) amount else 0)
        sendCommand(2, if (preset.isHighGain) 1 else 0)
        sendCommand(1, preset.digitalFilterPos.coerceIn(0, 4).toByte())
        sendCommand(6, preset.ledPos.coerceIn(0, 2).toByte())
        val volume = DacVolume.limit(preset.volumeRegister, _uiState.value.maxVolumeIndex)
        sendCommand(4, volume.toByte())
        syncHardware()
        val expected = preset.copy(volumeIndex = DacVolume.closestIndex(volume), rawVolumeReg = volume)
        if (!matchesCurrentState(expected)) {
            throw IOException("The DAC did not confirm every preset setting.")
        }
        _uiState.update {
            it.copy(activePresetName = if (matchesCurrentState(preset)) preset.name else "")
        }
    }

    fun deletePreset(preset: DacPreset) = launchPresetOperation {
        presetStore.deletePreset(preset.name)
        if (_uiState.value.activePresetName == preset.name) {
            _uiState.update { it.copy(activePresetName = "") }
        }
        if (_uiState.value.startupPresetName == preset.name) {
            preferences.put("startup_preset_name", "")
            _uiState.update { it.copy(startupPresetName = "") }
        }
        refreshPresets()
    }

    fun importPreset(file: File) = launchPresetOperation {
        presetStore.importAndSave(file)
        refreshPresets()
    }

    fun exportPreset(file: File, preset: DacPreset) = launchPresetOperation {
        presetStore.exportTo(file, preset)
    }

    fun clearError() {
        _usbAccessDenied.value = false
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun reportError(message: String) = showError(message)

    private fun showError(message: String) = _uiState.update { it.copy(errorMessage = message) }

    private fun launchDeviceOperation(operation: suspend () -> Unit): Job = scope.launch {
        if (!_uiState.value.hasDeviceState) {
            showError("Connect and sync the DAC first.")
            return@launch
        }
        operationMutex.withLock {
            try {
                operation()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(
                        activePresetName = "",
                        errorMessage = error.message ?: "DAC command failed."
                    )
                }
            }
        }
    }

    private fun launchPresetOperation(operation: suspend () -> Unit): Job = scope.launch {
        presetMutex.withLock {
            try {
                operation()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                showError(error.message ?: "Cannot update presets.")
            }
        }
    }

    private fun refreshPresets() {
        _presets.value = presetStore.getAllPresets()
        updateActivePreset()
    }

    private fun matchesState(state: DacUiState, preset: DacPreset): Boolean {
        return state.hasDeviceState &&
            state.rawVolumeReg == preset.volumeRegister &&
            state.balanceBaseValue == preset.balanceBaseValue &&
            state.isHighGain == preset.isHighGain &&
            state.digitalFilterPos == preset.digitalFilterPos &&
            state.ledPos == preset.ledPos
    }

    private fun matchesCurrentState(preset: DacPreset): Boolean = matchesState(_uiState.value, preset)

    private fun updateActivePreset() {
        val activePreset = _presets.value.firstOrNull { it.name == _uiState.value.activePresetName }
        if (activePreset != null && !matchesCurrentState(activePreset)) {
            _uiState.update { it.copy(activePresetName = "") }
        }
    }

    private fun ByteArray.u8(index: Int): Int = get(index).toInt() and 0xFF

    override fun close() {
        monitorJob?.cancel()
        volumeJob?.cancel()
        balanceJob?.cancel()
        scope.cancel()
        runBlocking(ioDispatcher) {
            runCatching { transport.disconnect() }
            runCatching { transport.close() }
        }
        runCatching { preferences.flush() }
    }

    companion object {
        private const val MAX_POLL_FAILURES = 3

        private fun presetDirectory(): File {
            val dataHome = System.getenv("XDG_DATA_HOME")?.takeIf(String::isNotBlank)
                ?: File(System.getProperty("user.home"), ".local/share").absolutePath
            return File(dataHome, "magivant-dac/presets")
        }
    }
}

private fun DacUiState.toPreset(name: String): DacPreset = DacPreset(
    name = name.trim(),
    volumeIndex = volumeIndex,
    balanceBaseValue = balanceBaseValue,
    isHighGain = isHighGain,
    digitalFilterPos = digitalFilterPos,
    ledPos = ledPos,
    rawVolumeReg = rawVolumeReg,
    schemaVersion = 2
)
