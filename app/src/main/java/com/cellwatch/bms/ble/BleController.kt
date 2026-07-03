package com.cellwatch.bms.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.Context
import android.os.Build
import com.cellwatch.bms.model.BmsState
import com.cellwatch.bms.model.Protocol
import com.cellwatch.bms.protocol.DalyProtocol
import com.cellwatch.bms.protocol.JbdProtocol
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class ScannedDevice(val name: String, val address: String, val device: BluetoothDevice)

private val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

/**
 * Owns the Bluetooth LE connection lifecycle: scanning, connecting, subscribing to
 * notifications, polling the BMS, and routing raw bytes into the active protocol parser.
 *
 * NOTE: this talks to real hardware over documented-but-community-reverse-engineered
 * protocols. It has been checked for byte-level correctness (checksums, signed fields,
 * bit layouts) offline, but has not been exercised against physical BMS boards in this
 * environment. Use the raw log panel in the app to debug against your specific device.
 */
class BleController(private val context: Context) {

    private val scope = CoroutineScope(Dispatchers.Main.immediate + SupervisorJob())
    private val bluetoothManager =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val adapter get() = bluetoothManager?.adapter

    private val _state = MutableStateFlow(BmsState())
    val state: StateFlow<BmsState> = _state.asStateFlow()

    private val _scanResults = MutableStateFlow<List<ScannedDevice>>(emptyList())
    val scanResults: StateFlow<List<ScannedDevice>> = _scanResults.asStateFlow()

    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning.asStateFlow()

    private var gatt: BluetoothGatt? = null
    private var writeChar: BluetoothGattCharacteristic? = null
    private var pollJob: Job? = null
    private var rxBuffer: ByteArray = ByteArray(0)

    private val jbd = JbdProtocol()
    private val daly = DalyProtocol()
    private var activeProtocol: Protocol = Protocol.JBD

    private val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.US)
    private fun now() = timeFmt.format(Date())

    private fun log(line: String) {
        val updated = (_state.value.log + "[${now()}] $line").takeLast(200)
        _state.value = _state.value.copy(log = updated)
    }

    private fun toHex(bytes: ByteArray) = bytes.joinToString(" ") { "%02X".format(it) }

    private fun concat(a: ByteArray, b: ByteArray): ByteArray {
        val out = ByteArray(a.size + b.size)
        System.arraycopy(a, 0, out, 0, a.size)
        System.arraycopy(b, 0, out, a.size, b.size)
        return out
    }

    private val scanCallback = object : ScanCallback() {
        @SuppressLint("MissingPermission")
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device
            val name = device.name ?: result.scanRecord?.deviceName ?: "Unnamed device"
            val addr = device.address
            val existing = _scanResults.value
            if (existing.none { it.address == addr }) {
                _scanResults.value = existing + ScannedDevice(name, addr, device)
            }
        }

        override fun onScanFailed(errorCode: Int) {
            log("Scan failed: error code $errorCode")
            _scanning.value = false
        }
    }

    @SuppressLint("MissingPermission")
    fun startScan() {
        val a = adapter
        if (a == null || !a.isEnabled) {
            log("Bluetooth is off or unavailable on this device")
            return
        }
        _scanResults.value = emptyList()
        _scanning.value = true
        log("Scanning for nearby BLE devices…")
        a.bluetoothLeScanner?.startScan(scanCallback)
        scope.launch {
            delay(12_000)
            stopScan()
        }
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        if (_scanning.value) {
            adapter?.bluetoothLeScanner?.stopScan(scanCallback)
            _scanning.value = false
        }
    }

    @SuppressLint("MissingPermission")
    fun connect(target: ScannedDevice, protocol: Protocol) {
        stopScan()
        activeProtocol = protocol
        rxBuffer = ByteArray(0)
        _state.value = _state.value.copy(
            connecting = true,
            connected = false,
            protocol = protocol,
            deviceName = target.name
        )
        log("Connecting to ${target.name} (${target.address})…")
        gatt = target.device.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
    }

    @SuppressLint("MissingPermission")
    fun disconnect() {
        pollJob?.cancel()
        pollJob = null
        gatt?.disconnect()
        gatt?.close()
        gatt = null
        writeChar = null
        jbd // no-op, keep reference alive
        val keepLog = _state.value.log
        _state.value = BmsState(log = keepLog)
    }

    private fun profileFor(protocol: Protocol): Triple<String, String, String> = when (protocol) {
        Protocol.JBD -> Triple(jbd.serviceUuid, jbd.notifyUuid, jbd.writeUuid)
        Protocol.DALY -> Triple(daly.serviceUuid, daly.notifyUuid, daly.writeUuid)
    }

    private val gattCallback = object : BluetoothGattCallback() {

        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> {
                    log("Link established, discovering services…")
                    g.discoverServices()
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    log("Disconnected (status $status)")
                    pollJob?.cancel()
                    pollJob = null
                    _state.value = _state.value.copy(connected = false, connecting = false)
                }
            }
        }

        @SuppressLint("MissingPermission")
        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                log("Service discovery failed (status $status)")
                return
            }
            val (serviceUuid, notifyUuid, writeUuidStr) = profileFor(activeProtocol)
            val service = g.getService(UUID.fromString(serviceUuid))
            if (service == null) {
                log("Service $serviceUuid not found on this device — try Custom mode")
                return
            }
            val notify = service.getCharacteristic(UUID.fromString(notifyUuid))
            val write = service.getCharacteristic(UUID.fromString(writeUuidStr))
            if (notify == null || write == null) {
                log("Expected characteristics missing — try Custom mode")
                return
            }
            writeChar = write
            g.setCharacteristicNotification(notify, true)
            val cccd = notify.getDescriptor(CCCD_UUID)
            if (cccd != null) {
                if (Build.VERSION.SDK_INT >= 33) {
                    g.writeDescriptor(cccd, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
                } else {
                    @Suppress("DEPRECATION")
                    cccd.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                    @Suppress("DEPRECATION")
                    g.writeDescriptor(cccd)
                }
            }
            _state.value = _state.value.copy(connected = true, connecting = false)
            log("Subscribed to notifications — starting poll")
            startPolling()
        }

        override fun onCharacteristicChanged(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            handleIncoming(value)
        }

        @Suppress("DEPRECATION")
        override fun onCharacteristicChanged(g: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
            if (Build.VERSION.SDK_INT < 33) {
                handleIncoming(characteristic.value ?: return)
            }
        }
    }

    private fun handleIncoming(data: ByteArray) {
        log("« " + toHex(data))
        rxBuffer = concat(rxBuffer, data)
        rxBuffer = when (activeProtocol) {
            Protocol.JBD -> jbd.consume(rxBuffer) { f -> _state.value = jbd.parseFrame(f, _state.value) }
            Protocol.DALY -> daly.consume(rxBuffer) { f -> _state.value = daly.parseFrame(f, _state.value) }
        }
        if (rxBuffer.size > 4096) rxBuffer = rxBuffer.copyOfRange(rxBuffer.size - 512, rxBuffer.size)
    }

    private fun startPolling() {
        pollJob?.cancel()
        pollJob = scope.launch {
            while (isActive) {
                val requests = when (activeProtocol) {
                    Protocol.JBD -> jbd.pollRequests()
                    Protocol.DALY -> daly.pollRequests()
                }
                for (req in requests) {
                    writeRaw(req)
                    delay(220)
                }
                delay(1200)
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun writeRaw(bytes: ByteArray) {
        val g = gatt ?: return
        val ch = writeChar ?: return
        log("» " + toHex(bytes))
        if (Build.VERSION.SDK_INT >= 33) {
            g.writeCharacteristic(ch, bytes, BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT)
        } else {
            @Suppress("DEPRECATION")
            ch.value = bytes
            @Suppress("DEPRECATION")
            g.writeCharacteristic(ch)
        }
    }

    /** Charge/discharge FET control is currently implemented for JBD boards only. */
    fun setChargeFet(enable: Boolean) {
        if (activeProtocol != Protocol.JBD) {
            log("Charge switch control isn't implemented for this protocol yet")
            return
        }
        val dischargeOn = _state.value.dischargeFetOn ?: true
        writeRaw(jbd.mosControlFrame(chargeOn = enable, dischargeOn = dischargeOn))
    }

    fun setDischargeFet(enable: Boolean) {
        if (activeProtocol != Protocol.JBD) {
            log("Discharge switch control isn't implemented for this protocol yet")
            return
        }
        val chargeOn = _state.value.chargeFetOn ?: true
        writeRaw(jbd.mosControlFrame(chargeOn = chargeOn, dischargeOn = enable))
    }

    /**
     * AutoBalance is a vendor-specific extension with no single standardized command
     * across JBD firmware revisions, so this only tracks UI state rather than sending
     * an unverified write. Wire up a confirmed command byte for your board if you have one.
     */
    fun setAutoBalance(enable: Boolean) {
        log("AutoBalance toggled in UI (no verified over-the-wire command for this board)")
        _state.value = _state.value.copy(autoBalanceEnabled = enable)
    }

    /** Heating control isn't reported by the standard JBD basic-info frame, so it stays disabled. */
    fun setHeating(enable: Boolean) {
        if (!_state.value.heatingSupported) return
        _state.value = _state.value.copy(heatingOn = enable)
    }
}
