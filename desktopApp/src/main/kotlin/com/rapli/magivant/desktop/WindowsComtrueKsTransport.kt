package com.rapli.magivant.desktop

import com.rapli.magivant.usb.DacProtocol
import com.sun.jna.Library
import com.sun.jna.Memory
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.Structure
import com.sun.jna.platform.win32.Guid
import com.sun.jna.platform.win32.Kernel32
import com.sun.jna.platform.win32.SetupApi
import com.sun.jna.platform.win32.WinBase
import com.sun.jna.platform.win32.WinError
import com.sun.jna.platform.win32.WinNT
import com.sun.jna.ptr.IntByReference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder

internal object ComtrueKsProtocol {
    const val KSCATEGORY_DEVICECONTROL_GUID = "{50894FA4-9206-4A91-8728-CF6F268F271D}"
    const val IOCTL_KS_PROPERTY = 0x002F0003

    const val PROP_ID_DEVICE_DESCRIPTOR = 0
    const val PROP_ID_VENDOR_CONTROL = 7

    const val KSPROPERTY_TYPE_GET = 1
    const val KSPROPERTY_TYPE_SET = 2

    const val URB_FUNCTION_VENDOR_OTHER: Byte = 0x20
    const val WRITE_REQUEST: Byte = 0xA0.toByte()
    const val READ_REQUEST: Byte = 0xA1.toByte()
    const val REQUEST_INDEX: Short = 2464 // 0x09A0
    const val DEVICE_DESCRIPTOR_SIZE = 18
    const val READ_RESPONSE_SIZE = 7
    const val VENDOR_PROP_SIZE = 48

    // Mixed-endian GUID bytes for {F6D7C04D-C5C3-4181-9ED7-504ABE0CDDFF}
    val KSPROPSETID_COMTRUE_BYTES: ByteArray = byteArrayOf(
        0x4D, 0xC0.toByte(), 0xD7.toByte(), 0xF6.toByte(),
        0xC3.toByte(), 0xC5.toByte(),
        0x81.toByte(), 0x41,
        0x9E.toByte(), 0xD7.toByte(),
        0x50, 0x4A, 0xBE.toByte(), 0x0C, 0xDD.toByte(), 0xFF.toByte()
    )

    fun buildDeviceDescriptorProperty(): ByteArray =
        ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN).apply {
            put(KSPROPSETID_COMTRUE_BYTES)
            putInt(PROP_ID_DEVICE_DESCRIPTOR)
            putInt(KSPROPERTY_TYPE_GET)
        }.array()

    fun buildVendorWriteProperty(payload: ByteArray): ByteArray {
        require(payload.size == 7) { "Vendor payload must be 7 bytes, got ${payload.size}" }
        return ByteBuffer.allocate(VENDOR_PROP_SIZE).order(ByteOrder.LITTLE_ENDIAN).apply {
            put(KSPROPSETID_COMTRUE_BYTES)
            putInt(PROP_ID_VENDOR_CONTROL)
            putInt(KSPROPERTY_TYPE_SET)
            put(URB_FUNCTION_VENDOR_OTHER)
            put(WRITE_REQUEST)
            putShort(0) // wValue
            putShort(REQUEST_INDEX) // wIndex = 0x09A0
            put(ByteArray(6)) // reserved zeros (0x1E..0x23)
            putInt(payload.size) // dataLength = 7 (0x24..0x27)
            put(payload) // 0x28..0x2E
            put(0) // 0x2F padding
        }.array()
    }

    fun buildVendorReadProperty(): ByteArray =
        ByteBuffer.allocate(VENDOR_PROP_SIZE).order(ByteOrder.LITTLE_ENDIAN).apply {
            put(KSPROPSETID_COMTRUE_BYTES)
            putInt(PROP_ID_VENDOR_CONTROL)
            putInt(KSPROPERTY_TYPE_GET)
            put(URB_FUNCTION_VENDOR_OTHER)
            put(READ_REQUEST)
            putShort(0) // wValue
            putShort(REQUEST_INDEX) // wIndex = 0x09A0
            put(ByteArray(6)) // reserved zeros (0x1E..0x23)
            putInt(0) // dataLength = 0 (0x24..0x27)
            put(ByteArray(7)) // 0x28..0x2E zeros
            put(0) // 0x2F padding
        }.array()

    fun parseDeviceDescriptorVidPid(descriptor: ByteArray): Pair<Int, Int>? {
        if (descriptor.size < 12) return null
        val buffer = ByteBuffer.wrap(descriptor).order(ByteOrder.LITTLE_ENDIAN)
        val vid = buffer.getShort(8).toInt() and 0xFFFF
        val pid = buffer.getShort(10).toInt() and 0xFFFF
        return vid to pid
    }
}

private interface WindowsSetupApiExt : Library {
    fun SetupDiGetDeviceInterfaceDetailW(
        deviceInfoSet: WinNT.HANDLE,
        deviceInterfaceData: SetupApi.SP_DEVICE_INTERFACE_DATA,
        deviceInterfaceDetailData: Pointer?,
        deviceInterfaceDetailDataSize: Int,
        requiredSize: IntByReference?,
        deviceInfoData: SetupApi.SP_DEVINFO_DATA?
    ): Boolean

    companion object {
        val INSTANCE: WindowsSetupApiExt by lazy {
            Native.load("setupapi", WindowsSetupApiExt::class.java)
        }
    }
}

private interface WindowsKernel32Ext : Library {
    fun DeviceIoControl(
        hDevice: WinNT.HANDLE,
        dwIoControlCode: Int,
        lpInBuffer: Pointer?,
        nInBufferSize: Int,
        lpOutBuffer: Pointer?,
        nOutBufferSize: Int,
        lpBytesReturned: IntByReference?,
        lpOverlapped: WinBase.OVERLAPPED?
    ): Boolean

    fun GetOverlappedResult(
        hFile: WinNT.HANDLE,
        lpOverlapped: WinBase.OVERLAPPED,
        lpNumberOfBytesTransferred: IntByReference,
        bWait: Boolean
    ): Boolean

    fun WaitForSingleObject(hHandle: WinNT.HANDLE, dwMilliseconds: Int): Int

    fun CancelIoEx(hFile: WinNT.HANDLE, lpOverlapped: WinBase.OVERLAPPED?): Boolean

    companion object {
        val INSTANCE: WindowsKernel32Ext by lazy {
            Native.load("kernel32", WindowsKernel32Ext::class.java)
        }
    }
}

class WindowsComtrueKsTransport : DesktopDacTransport {
    private val transferMutex = Mutex()

    @Volatile
    private var handle: WinNT.HANDLE? = null

    @Volatile
    private var activeProductId: Int = 0xF13B

    override suspend fun connect(): ConnectedDac? = withContext(Dispatchers.IO) {
        transferMutex.withLock {
            if (handle != null) return@withLock ConnectedDac(activeProductId)
            if (!DesktopPlatform.isWindows) {
                throw IOException("Windows USB KS transport is only available on Windows.")
            }

            val interfacePaths = enumerateDeviceControlPaths()
            if (interfacePaths.isEmpty()) {
                if (!WindowsDriverManager.isDriverInstalled()) {
                    throw UsbAccessDeniedException(
                        "Official Leteciel USB Audio driver (CTUAC2) is not installed. Click Install USB driver to enable DAC control."
                    )
                }
                return@withLock null
            }

            var lastError: IOException? = null
            for (path in interfacePaths) {
                val candidate = Kernel32.INSTANCE.CreateFile(
                    path,
                    WinNT.GENERIC_READ or WinNT.GENERIC_WRITE,
                    WinNT.FILE_SHARE_READ or WinNT.FILE_SHARE_WRITE,
                    null,
                    WinNT.OPEN_EXISTING,
                    WinNT.FILE_FLAG_OVERLAPPED,
                    null
                )
                if (candidate == null || candidate == WinBase.INVALID_HANDLE_VALUE) {
                    val code = Kernel32.INSTANCE.GetLastError()
                    lastError = if (code == WinError.ERROR_ACCESS_DENIED) {
                        UsbAccessDeniedException("Access denied opening Magivant DAC control interface (error $code).")
                    } else {
                        IOException("Cannot open DAC control interface (Win32 error $code).")
                    }
                    continue
                }

                try {
                    val descBytes = ioctlKsProperty(
                        deviceHandle = candidate,
                        inBuffer = ComtrueKsProtocol.buildDeviceDescriptorProperty(),
                        outBufferSize = ComtrueKsProtocol.DEVICE_DESCRIPTOR_SIZE
                    )
                    val vidPid = ComtrueKsProtocol.parseDeviceDescriptorVidPid(descBytes)
                    if (vidPid != null && DacProtocol.isSupported(vidPid.first, vidPid.second)) {
                        handle = candidate
                        activeProductId = vidPid.second
                        return@withLock ConnectedDac(activeProductId)
                    }
                    Kernel32.INSTANCE.CloseHandle(candidate)
                } catch (error: Exception) {
                    Kernel32.INSTANCE.CloseHandle(candidate)
                    lastError = error as? IOException ?: IOException(error.message, error)
                }
            }

            if (lastError != null) throw lastError
            null
        }
    }

    override suspend fun sendCommand(commandId: Byte, value1: Byte, value2: Byte, value3: Byte) =
        withContext(Dispatchers.IO) {
            transferMutex.withLock {
                val payload = DacProtocol.createPayload(commandId, value1, value2, value3)
                ioctlKsProperty(
                    deviceHandle = requireHandle(),
                    inBuffer = ComtrueKsProtocol.buildVendorWriteProperty(payload),
                    outBufferSize = 0
                )
                Unit
            }
        }

    override suspend fun readData(commandId: Byte): ByteArray = withContext(Dispatchers.IO) {
        transferMutex.withLock {
            val deviceHandle = requireHandle()
            val payload = DacProtocol.createPayload(commandId)
            ioctlKsProperty(
                deviceHandle = deviceHandle,
                inBuffer = ComtrueKsProtocol.buildVendorWriteProperty(payload),
                outBufferSize = 0
            )
            Thread.sleep(10)
            val response = ioctlKsProperty(
                deviceHandle = deviceHandle,
                inBuffer = ComtrueKsProtocol.buildVendorReadProperty(),
                outBufferSize = ComtrueKsProtocol.READ_RESPONSE_SIZE
            )
            if (response.size != ComtrueKsProtocol.READ_RESPONSE_SIZE) {
                throw IOException("DAC response failed (${response.size}/${ComtrueKsProtocol.READ_RESPONSE_SIZE} bytes)")
            }
            response
        }
    }

    override suspend fun disconnect() = withContext(Dispatchers.IO) {
        transferMutex.withLock { closeHandle() }
    }

    override fun close() {
        closeHandle()
    }

    private fun requireHandle(): WinNT.HANDLE =
        handle ?: throw IOException("The DAC is disconnected.")

    private fun closeHandle() {
        val current = handle
        handle = null
        if (current != null && current != WinBase.INVALID_HANDLE_VALUE) {
            Kernel32.INSTANCE.CloseHandle(current)
        }
    }

    private fun enumerateDeviceControlPaths(): List<String> {
        val guid = Guid.GUID(ComtrueKsProtocol.KSCATEGORY_DEVICECONTROL_GUID)
        val infoSet = SetupApi.INSTANCE.SetupDiGetClassDevs(
            guid,
            null,
            null,
            SetupApi.DIGCF_PRESENT or SetupApi.DIGCF_DEVICEINTERFACE
        )
        if (infoSet == null || infoSet == WinBase.INVALID_HANDLE_VALUE) {
            return emptyList()
        }

        val paths = mutableListOf<String>()
        try {
            var index = 0
            while (true) {
                val ifaceData = SetupApi.SP_DEVICE_INTERFACE_DATA().apply {
                    cbSize = size()
                }
                if (!SetupApi.INSTANCE.SetupDiEnumDeviceInterfaces(infoSet, null, guid, index, ifaceData)) {
                    break
                }
                index++

                val requiredSize = IntByReference(0)
                WindowsSetupApiExt.INSTANCE.SetupDiGetDeviceInterfaceDetailW(
                    infoSet,
                    ifaceData,
                    null,
                    0,
                    requiredSize,
                    null
                )
                val size = requiredSize.value
                if (size <= 4) continue

                val detailBuffer = Memory(size.toLong())
                // On 64-bit Windows, cbSize for SP_DEVICE_INTERFACE_DETAIL_DATA_W is 8; on 32-bit it is 6.
                val cbSize = if (Native.POINTER_SIZE == 8) 8 else 6
                detailBuffer.setInt(0, cbSize)

                val ok = WindowsSetupApiExt.INSTANCE.SetupDiGetDeviceInterfaceDetailW(
                    infoSet,
                    ifaceData,
                    detailBuffer,
                    size,
                    null,
                    null
                )
                if (!ok) continue

                val path = detailBuffer.getWideString(4)
                if (path.isNotBlank()) {
                    paths.add(path)
                }
            }
        } finally {
            SetupApi.INSTANCE.SetupDiDestroyDeviceInfoList(infoSet)
        }
        return paths
    }

    private fun ioctlKsProperty(
        deviceHandle: WinNT.HANDLE,
        inBuffer: ByteArray,
        outBufferSize: Int
    ): ByteArray {
        val inMem = Memory(inBuffer.size.toLong()).apply {
            write(0, inBuffer, 0, inBuffer.size)
        }
        val outMem = if (outBufferSize > 0) Memory(outBufferSize.toLong()) else null
        val bytesReturned = IntByReference(0)
        val event = Kernel32.INSTANCE.CreateEvent(null, true, false, null)
            ?: throw IOException("Cannot create overlapped I/O event (Win32 error ${Kernel32.INSTANCE.GetLastError()}).")
        try {
            val overlapped = WinBase.OVERLAPPED().apply {
                hEvent = event
                write()
            }
            val immediate = WindowsKernel32Ext.INSTANCE.DeviceIoControl(
                deviceHandle,
                ComtrueKsProtocol.IOCTL_KS_PROPERTY,
                inMem,
                inBuffer.size,
                outMem,
                outBufferSize,
                bytesReturned,
                overlapped
            )
            if (!immediate) {
                val err = Kernel32.INSTANCE.GetLastError()
                if (err != WinError.ERROR_IO_PENDING) {
                    throw IOException("DAC KS property I/O failed (Win32 error $err).")
                }
                val wait = WindowsKernel32Ext.INSTANCE.WaitForSingleObject(event, TIMEOUT_MS)
                if (wait != WinBase.WAIT_OBJECT_0) {
                    WindowsKernel32Ext.INSTANCE.CancelIoEx(deviceHandle, overlapped)
                    throw IOException("DAC KS property request timed out.")
                }
                val gotResult = WindowsKernel32Ext.INSTANCE.GetOverlappedResult(
                    deviceHandle,
                    overlapped,
                    bytesReturned,
                    false
                )
                if (!gotResult) {
                    val ovErr = Kernel32.INSTANCE.GetLastError()
                    throw IOException("DAC KS property overlapped read failed (Win32 error $ovErr).")
                }
            }

            if (outMem == null) return ByteArray(0)
            val count = bytesReturned.value.coerceIn(0, outBufferSize)
            return ByteArray(count).also { outMem.read(0, it, 0, count) }
        } finally {
            Kernel32.INSTANCE.CloseHandle(event)
        }
    }

    companion object {
        private const val TIMEOUT_MS = 3000
    }
}
