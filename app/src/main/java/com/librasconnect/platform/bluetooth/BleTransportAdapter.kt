package com.librasconnect.platform.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothStatusCodes
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.location.LocationManager
import android.os.Build
import androidx.core.location.LocationManagerCompat
import com.librasconnect.domain.model.BleCharacteristicInfo
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

internal enum class CccdWriteMode {
    ENABLE_NOTIFY,
    ENABLE_INDICATE,
    DISABLE
}

internal interface BleGattConnection {
    fun open(): Boolean
    fun requestMtu(mtu: Int): Boolean
    fun discoverServices(): Boolean
    fun setCharacteristicNotification(
        serviceUuid: String,
        characteristicUuid: String,
        enable: Boolean
    ): Boolean
    fun hasCccdDescriptor(serviceUuid: String, characteristicUuid: String): Boolean
    fun writeCccd(
        serviceUuid: String,
        characteristicUuid: String,
        mode: CccdWriteMode
    ): Boolean
    fun disconnect()
    fun close()
}

internal interface BleGattListener {
    fun onConnectionStateChange(connection: BleGattConnection, status: Int, connected: Boolean)
    fun onMtuChanged(connection: BleGattConnection, mtu: Int, status: Int)
    fun onServicesDiscovered(
        connection: BleGattConnection,
        status: Int,
        characteristics: List<BleCharacteristicInfo>
    )
    fun onCccdWriteCompleted(connection: BleGattConnection, status: Int)
    fun onCharacteristicNotification(
        connection: BleGattConnection,
        characteristicUuid: String,
        bytes: ByteArray
    )
}

internal interface BleScanListener {
    fun onDeviceFound(address: String, name: String?, rssi: Int)
    fun onScanFailed(errorCode: Int)
}

internal interface BleTransportAdapter {
    fun hasPermissions(): Boolean
    fun isBluetoothSupported(): Boolean
    fun isBluetoothEnabled(): Boolean
    fun isLocationRequiredAndDisabled(): Boolean
    fun startScan(listener: BleScanListener): Result<Unit>
    fun stopScan()
    fun resolveDeviceName(address: String): String?
    fun createConnection(address: String, listener: BleGattListener): Result<BleGattConnection>
}

internal class AndroidBleTransportAdapter(
    context: Context
) : BleTransportAdapter {

    private val appContext: Context = context.applicationContext
    private val bluetoothManager: BluetoothManager? =
        appContext.getSystemService(BluetoothManager::class.java)
    private val bluetoothAdapter: BluetoothAdapter?
        get() = bluetoothManager?.adapter

    private val bluetoothDeviceCache = ConcurrentHashMap<String, BluetoothDevice>()
    private val scanLock = Any()
    private var activeScanner: BluetoothLeScanner? = null
    private var activeScanCallback: ScanCallback? = null

    override fun hasPermissions(): Boolean =
        BlePermissions.hasRequiredPermissions(appContext)

    override fun isBluetoothSupported(): Boolean =
        bluetoothAdapter != null

    override fun isBluetoothEnabled(): Boolean =
        bluetoothAdapter?.isEnabled == true

    override fun isLocationRequiredAndDisabled(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) return false
        val locationManager = appContext.getSystemService(LocationManager::class.java) ?: return false
        return !LocationManagerCompat.isLocationEnabled(locationManager)
    }

    @SuppressLint("MissingPermission")
    override fun startScan(listener: BleScanListener): Result<Unit> = synchronized(scanLock) {
        stopScanLocked()

        val scanner = bluetoothAdapter?.bluetoothLeScanner
            ?: return Result.failure(IllegalStateException("Scanner BLE indisponível no momento."))

        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                handleScanResult(result, listener)
            }

            override fun onBatchScanResults(results: MutableList<ScanResult>) {
                results.forEach { handleScanResult(it, listener) }
            }

            override fun onScanFailed(errorCode: Int) {
                synchronized(scanLock) {
                    activeScanCallback = null
                    activeScanner = null
                }
                listener.onScanFailed(errorCode)
            }
        }

        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        return runCatching {
            scanner.startScan(null, settings, callback)
            activeScanner = scanner
            activeScanCallback = callback
        }
    }

    override fun stopScan() {
        synchronized(scanLock) {
            stopScanLocked()
        }
    }

    @SuppressLint("MissingPermission")
    override fun resolveDeviceName(address: String): String? {
        val cached = bluetoothDeviceCache[address] ?: return null
        return runCatching { cached.name?.takeIf { it.isNotBlank() } }.getOrNull()
    }

    override fun createConnection(
        address: String,
        listener: BleGattListener
    ): Result<BleGattConnection> {
        val adapter = bluetoothAdapter
            ?: return Result.failure(IllegalStateException("Bluetooth não suportado neste aparelho."))

        val device = bluetoothDeviceCache[address]
            ?: runCatching { adapter.getRemoteDevice(address) }.getOrNull()
            ?: return Result.failure(IllegalArgumentException("Dispositivo BLE inválido: $address"))

        return Result.success(RealBleGattConnection(appContext, device, listener))
    }

    @SuppressLint("MissingPermission")
    private fun stopScanLocked() {
        val scanner = activeScanner
        val callback = activeScanCallback
        activeScanner = null
        activeScanCallback = null
        if (scanner != null && callback != null) {
            runCatching { scanner.stopScan(callback) }
        }
    }

    @SuppressLint("MissingPermission")
    private fun handleScanResult(result: ScanResult, listener: BleScanListener) {
        val device = result.device ?: return
        val address = device.address ?: return
        bluetoothDeviceCache[address] = device

        val advertisedName = result.scanRecord?.deviceName?.takeIf { it.isNotBlank() }
        val deviceName = advertisedName
            ?: runCatching { device.name?.takeIf { it.isNotBlank() } }.getOrNull()

        listener.onDeviceFound(address = address, name = deviceName, rssi = result.rssi)
    }

    private class RealBleGattConnection(
        private val appContext: Context,
        private val device: BluetoothDevice,
        private val listener: BleGattListener
    ) : BleGattConnection {

        @Volatile
        private var gattRef: BluetoothGatt? = null

        private val gattCallback = object : BluetoothGattCallback() {
            override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
                attachIfUnset(gatt)
                val isConnected = newState == BluetoothProfile.STATE_CONNECTED
                listener.onConnectionStateChange(this@RealBleGattConnection, status, isConnected)
            }

            override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
                attachIfUnset(gatt)
                listener.onMtuChanged(this@RealBleGattConnection, mtu, status)
            }

            override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
                attachIfUnset(gatt)
                val characteristics = if (status == BluetoothGatt.GATT_SUCCESS) {
                    gatt.services.orEmpty().flatMap { service ->
                        service.characteristics.orEmpty().mapNotNull { characteristic ->
                            val properties = characteristic.properties
                            val supportsNotify =
                                (properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0
                            val supportsIndicate =
                                (properties and BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0
                            if (supportsNotify || supportsIndicate) {
                                BleCharacteristicInfo(
                                    serviceUuid = service.uuid.toString(),
                                    characteristicUuid = characteristic.uuid.toString(),
                                    supportsNotify = supportsNotify,
                                    supportsIndicate = supportsIndicate
                                )
                            } else {
                                null
                            }
                        }
                    }
                } else {
                    emptyList()
                }
                listener.onServicesDiscovered(this@RealBleGattConnection, status, characteristics)
            }

            override fun onDescriptorWrite(
                gatt: BluetoothGatt,
                descriptor: BluetoothGattDescriptor,
                status: Int
            ) {
                attachIfUnset(gatt)
                if (descriptor.uuid == CCCD_UUID) {
                    listener.onCccdWriteCompleted(this@RealBleGattConnection, status)
                }
            }

            override fun onCharacteristicChanged(
                gatt: BluetoothGatt,
                characteristic: BluetoothGattCharacteristic,
                value: ByteArray
            ) {
                attachIfUnset(gatt)
                listener.onCharacteristicNotification(
                    this@RealBleGattConnection,
                    characteristic.uuid.toString(),
                    value.copyOf()
                )
            }

            @Deprecated("Deprecated in API 33, mantido para Android 8 a 12")
            override fun onCharacteristicChanged(
                gatt: BluetoothGatt,
                characteristic: BluetoothGattCharacteristic
            ) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return
                attachIfUnset(gatt)
                @Suppress("DEPRECATION")
                val rawBytes = characteristic.value?.copyOf() ?: return
                listener.onCharacteristicNotification(
                    this@RealBleGattConnection,
                    characteristic.uuid.toString(),
                    rawBytes
                )
            }
        }

        @SuppressLint("MissingPermission")
        override fun open(): Boolean = runCatching {
            val opened = device.connectGatt(
                appContext,
                false,
                gattCallback,
                BluetoothDevice.TRANSPORT_LE
            )
            if (opened != null) {
                attachIfUnset(opened)
                true
            } else {
                false
            }
        }.getOrDefault(false)

        @SuppressLint("MissingPermission")
        override fun requestMtu(mtu: Int): Boolean =
            runCatching { gattRef?.requestMtu(mtu) == true }.getOrDefault(false)

        @SuppressLint("MissingPermission")
        override fun discoverServices(): Boolean =
            runCatching { gattRef?.discoverServices() == true }.getOrDefault(false)

        @SuppressLint("MissingPermission")
        override fun setCharacteristicNotification(
            serviceUuid: String,
            characteristicUuid: String,
            enable: Boolean
        ): Boolean = runCatching {
            val characteristic = findCharacteristic(serviceUuid, characteristicUuid) ?: return false
            gattRef?.setCharacteristicNotification(characteristic, enable) == true
        }.getOrDefault(false)

        override fun hasCccdDescriptor(serviceUuid: String, characteristicUuid: String): Boolean =
            findCharacteristic(serviceUuid, characteristicUuid)?.getDescriptor(CCCD_UUID) != null

        @SuppressLint("MissingPermission")
        override fun writeCccd(
            serviceUuid: String,
            characteristicUuid: String,
            mode: CccdWriteMode
        ): Boolean = runCatching {
            val gatt = gattRef ?: return false
            val descriptor = findCharacteristic(serviceUuid, characteristicUuid)
                ?.getDescriptor(CCCD_UUID)
                ?: return false

            val value = when (mode) {
                CccdWriteMode.ENABLE_NOTIFY -> BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                CccdWriteMode.ENABLE_INDICATE -> BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
                CccdWriteMode.DISABLE -> BluetoothGattDescriptor.DISABLE_NOTIFICATION_VALUE
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                gatt.writeDescriptor(descriptor, value) == BluetoothStatusCodes.SUCCESS
            } else {
                @Suppress("DEPRECATION")
                descriptor.value = value
                @Suppress("DEPRECATION")
                gatt.writeDescriptor(descriptor)
            }
        }.getOrDefault(false)

        @SuppressLint("MissingPermission")
        override fun disconnect() {
            runCatching { gattRef?.disconnect() }
        }

        @SuppressLint("MissingPermission")
        override fun close() {
            val current = gattRef
            gattRef = null
            runCatching { current?.close() }
        }

        private fun attachIfUnset(gatt: BluetoothGatt) {
            if (gattRef == null) {
                gattRef = gatt
            }
        }

        private fun findCharacteristic(
            serviceUuid: String,
            characteristicUuid: String
        ): BluetoothGattCharacteristic? = runCatching {
            gattRef?.getService(UUID.fromString(serviceUuid))
                ?.getCharacteristic(UUID.fromString(characteristicUuid))
        }.getOrNull()
    }

    companion object {
        private val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
    }
}
