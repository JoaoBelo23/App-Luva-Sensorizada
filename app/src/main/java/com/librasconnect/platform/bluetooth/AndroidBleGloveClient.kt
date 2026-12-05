package com.librasconnect.platform.bluetooth

import android.bluetooth.BluetoothGatt
import android.content.Context
import com.librasconnect.domain.bluetooth.BleGloveClient
import com.librasconnect.domain.model.BleCharacteristicInfo
import com.librasconnect.domain.model.BleDeviceInfo
import com.librasconnect.domain.model.BleRawPacket
import com.librasconnect.domain.model.ConnectionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/**
 * Implementacao Android de [BleGloveClient] endurecida contra:
 * - Callbacks atrasados de instancias antigas de BluetoothGatt.
 * - Travamento em negocicao de MTU ou descoberta de servicos (timeout completo + fallback de MTU + discoverServices unico).
 * - Escritas CCCD concorrentes e falha de CCCD derrubando o estado Connected.
 * - Desconexao abrupta sem aguardar STATE_DISCONNECTED (desconexao graciosa com timeout de close).
 * - Ausencia de Localizacao ativa em Android 8 a 11.
 */
class AndroidBleGloveClient internal constructor(
    private val transport: BleTransportAdapter,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    private val scanTimeoutMillis: Long = DEFAULT_SCAN_TIMEOUT_MILLIS,
    private val connectTimeoutMillis: Long = DEFAULT_CONNECT_TIMEOUT_MILLIS,
    private val mtuFallbackMillis: Long = DEFAULT_MTU_FALLBACK_MILLIS,
    private val cccdTimeoutMillis: Long = DEFAULT_CCCD_TIMEOUT_MILLIS,
    private val disconnectCloseTimeoutMillis: Long = DEFAULT_DISCONNECT_CLOSE_TIMEOUT_MILLIS,
    private val clock: () -> Long = System::currentTimeMillis
) : BleGloveClient {

    constructor(context: Context) : this(
        transport = AndroidBleTransportAdapter(context.applicationContext)
    )

    private sealed interface CccdOperation {
        data object Idle : CccdOperation
        data class DisablingPrevious(
            val previous: BleCharacteristicInfo,
            val nextTarget: BleCharacteristicInfo
        ) : CccdOperation

        data class EnablingTarget(
            val target: BleCharacteristicInfo
        ) : CccdOperation
    }

    private val stateLock = Any()

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    override val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _discoveredDevices = MutableStateFlow<List<BleDeviceInfo>>(emptyList())
    override val discoveredDevices: StateFlow<List<BleDeviceInfo>> = _discoveredDevices.asStateFlow()

    private val _discoveredCharacteristics =
        MutableStateFlow<List<BleCharacteristicInfo>>(emptyList())
    override val discoveredCharacteristics: StateFlow<List<BleCharacteristicInfo>> =
        _discoveredCharacteristics.asStateFlow()

    private val _selectedCharacteristic = MutableStateFlow<BleCharacteristicInfo?>(null)
    override val selectedCharacteristic: StateFlow<BleCharacteristicInfo?> =
        _selectedCharacteristic.asStateFlow()

    private val _characteristicError = MutableStateFlow<String?>(null)
    override val characteristicError: StateFlow<String?> = _characteristicError.asStateFlow()

    private val _incomingPackets = MutableSharedFlow<BleRawPacket>(extraBufferCapacity = 64)
    override val incomingPackets: Flow<BleRawPacket> = _incomingPackets.asSharedFlow()

    private val discoveredDeviceMap = ConcurrentHashMap<String, BleDeviceInfo>()

    private var isScanning: Boolean = false
    private var scanTimeoutJob: Job? = null
    private var connectTimeoutJob: Job? = null
    private var mtuFallbackJob: Job? = null
    private var cccdTimeoutJob: Job? = null

    private var activeGatt: BleGattConnection? = null
    private val closingGatts = mutableSetOf<BleGattConnection>()
    private var serviceDiscoveryStarted: Boolean = false
    private var cccdOperation: CccdOperation = CccdOperation.Idle
    private var connectedDeviceLabel: String = "Dispositivo BLE"

    private val scanListener = object : BleScanListener {
        override fun onDeviceFound(address: String, name: String?, rssi: Int) {
            val resolvedName = name?.takeIf { it.isNotBlank() }
                ?: discoveredDeviceMap[address]?.name

            discoveredDeviceMap[address] = BleDeviceInfo(
                address = address,
                name = resolvedName,
                rssi = rssi
            )

            _discoveredDevices.value = discoveredDeviceMap.values
                .sortedWith(
                    compareByDescending<BleDeviceInfo> { !it.name.isNullOrBlank() }
                        .thenByDescending { it.rssi ?: Int.MIN_VALUE }
                        .thenBy { it.address }
                )
        }

        override fun onScanFailed(errorCode: Int) {
            synchronized(stateLock) {
                isScanning = false
                scanTimeoutJob?.cancel()
                scanTimeoutJob = null
            }
            _connectionState.value = ConnectionState.Error(
                "Falha ao procurar dispositivos BLE (código $errorCode)."
            )
        }
    }

    private val gattListener = object : BleGattListener {
        override fun onConnectionStateChange(
            connection: BleGattConnection,
            status: Int,
            connected: Boolean
        ) {
            val shouldHandle: Boolean
            synchronized(stateLock) {
                if (connection !== activeGatt) {
                    closingGatts.remove(connection)
                    runCatching { connection.close() }
                    return
                }
                shouldHandle = true
            }
            if (!shouldHandle) return

            if (status == BluetoothGatt.GATT_SUCCESS && connected) {
                val mtuRequested = connection.requestMtu(PREFERRED_MTU)
                if (mtuRequested) {
                    scheduleMtuFallback(connection)
                } else {
                    startServiceDiscoveryOnce(connection)
                }
                return
            }

            abortActiveConnection(
                expected = connection,
                errorMessage = if (status != BluetoothGatt.GATT_SUCCESS) {
                    "Conexão BLE encerrada (código $status)."
                } else {
                    "Conexão perdida com o dispositivo."
                }
            )
        }

        override fun onMtuChanged(connection: BleGattConnection, mtu: Int, status: Int) {
            synchronized(stateLock) {
                if (connection !== activeGatt) {
                    closingGatts.remove(connection)
                    runCatching { connection.close() }
                    return
                }
                mtuFallbackJob?.cancel()
                mtuFallbackJob = null
            }
            startServiceDiscoveryOnce(connection)
        }

        override fun onServicesDiscovered(
            connection: BleGattConnection,
            status: Int,
            characteristics: List<BleCharacteristicInfo>
        ) {
            val label: String
            synchronized(stateLock) {
                if (connection !== activeGatt) {
                    closingGatts.remove(connection)
                    runCatching { connection.close() }
                    return
                }
                connectTimeoutJob?.cancel()
                connectTimeoutJob = null
                mtuFallbackJob?.cancel()
                mtuFallbackJob = null
                label = connectedDeviceLabel
            }

            if (status != BluetoothGatt.GATT_SUCCESS) {
                abortActiveConnection(
                    expected = connection,
                    errorMessage = "Falha ao descobrir serviços BLE (código $status)."
                )
                return
            }

            // Prioriza caracteristicas customizadas (ESP32) acima de servicos padrao GATT (0x1800 / 0x1801 / 0x2A05).
            val orderedCharacteristics = characteristics.sortedWith(
                compareBy<BleCharacteristicInfo> { it.isStandardGattService }
                    .thenBy { it.serviceUuid }
                    .thenBy { it.characteristicUuid }
            )

            _discoveredCharacteristics.value = orderedCharacteristics
            _selectedCharacteristic.value = null
            _characteristicError.value = null
            _connectionState.value = ConnectionState.Connected(label)
        }

        override fun onCccdWriteCompleted(connection: BleGattConnection, status: Int) {
            val currentOp: CccdOperation
            synchronized(stateLock) {
                if (connection !== activeGatt) {
                    closingGatts.remove(connection)
                    runCatching { connection.close() }
                    return
                }
                cccdTimeoutJob?.cancel()
                cccdTimeoutJob = null
                currentOp = cccdOperation
                cccdOperation = CccdOperation.Idle
            }

            when (currentOp) {
                is CccdOperation.Idle -> Unit

                is CccdOperation.DisablingPrevious -> {
                    _selectedCharacteristic.value = null
                    enableTargetCharacteristic(connection, currentOp.nextTarget)
                }

                is CccdOperation.EnablingTarget -> {
                    if (status == BluetoothGatt.GATT_SUCCESS) {
                        _selectedCharacteristic.value = currentOp.target
                        _characteristicError.value = null
                    } else {
                        connection.setCharacteristicNotification(
                            currentOp.target.serviceUuid,
                            currentOp.target.characteristicUuid,
                            false
                        )
                        _characteristicError.value =
                            "Falha ao habilitar notificações (CCCD código $status). Selecione outra característica ou tente novamente."
                    }
                }
            }
        }

        override fun onCharacteristicNotification(
            connection: BleGattConnection,
            characteristicUuid: String,
            bytes: ByteArray
        ) {
            synchronized(stateLock) {
                if (connection !== activeGatt) {
                    closingGatts.remove(connection)
                    runCatching { connection.close() }
                    return
                }
            }

            _incomingPackets.tryEmit(
                BleRawPacket(
                    characteristicUuid = characteristicUuid,
                    bytes = bytes,
                    receivedAtMillis = clock()
                )
            )
        }
    }

    override suspend fun startScan() {
        if (!transport.hasPermissions()) {
            _connectionState.value = ConnectionState.PermissionRequired
            return
        }
        if (!transport.isBluetoothSupported()) {
            _connectionState.value = ConnectionState.Error("Bluetooth não suportado neste aparelho.")
            return
        }
        if (!transport.isBluetoothEnabled()) {
            _connectionState.value = ConnectionState.BluetoothDisabled
            return
        }
        if (transport.isLocationRequiredAndDisabled()) {
            _connectionState.value = ConnectionState.Error(
                "Ative a Localização (GPS) do aparelho para procurar dispositivos BLE neste Android."
            )
            return
        }

        stopScanInternal()

        discoveredDeviceMap.clear()
        _discoveredDevices.value = emptyList()
        _characteristicError.value = null

        val result = transport.startScan(scanListener)
        result.fold(
            onSuccess = {
                synchronized(stateLock) {
                    isScanning = true
                    scanTimeoutJob?.cancel()
                    scanTimeoutJob = scope.launch {
                        delay(scanTimeoutMillis)
                        stopScanInternal()
                        if (_connectionState.value is ConnectionState.Scanning) {
                            _connectionState.value = ConnectionState.Disconnected
                        }
                    }
                }
                _connectionState.value = ConnectionState.Scanning
            },
            onFailure = { exception ->
                synchronized(stateLock) {
                    isScanning = false
                }
                if (exception is SecurityException) {
                    _connectionState.value = ConnectionState.PermissionRequired
                } else {
                    _connectionState.value = ConnectionState.Error(
                        exception.message ?: "Não foi possível iniciar a busca BLE."
                    )
                }
            }
        )
    }

    override suspend fun stopScan() {
        stopScanInternal()
        if (_connectionState.value is ConnectionState.Scanning) {
            _connectionState.value = ConnectionState.Disconnected
        }
    }

    override suspend fun connect(deviceAddress: String) {
        if (!transport.hasPermissions()) {
            _connectionState.value = ConnectionState.PermissionRequired
            return
        }
        if (!transport.isBluetoothSupported()) {
            _connectionState.value = ConnectionState.Error("Bluetooth não suportado neste aparelho.")
            return
        }
        if (!transport.isBluetoothEnabled()) {
            _connectionState.value = ConnectionState.BluetoothDisabled
            return
        }

        stopScanInternal()
        detachAndGracefullyCloseActiveGatt()

        val connectionResult = transport.createConnection(deviceAddress, gattListener)
        val connection = connectionResult.getOrElse { error ->
            _connectionState.value = ConnectionState.Error(
                error.message ?: "Dispositivo BLE inválido: $deviceAddress"
            )
            return
        }

        val resolvedLabel = discoveredDeviceMap[deviceAddress]?.displayName
            ?: transport.resolveDeviceName(deviceAddress)
            ?: deviceAddress

        synchronized(stateLock) {
            activeGatt = connection
            connectedDeviceLabel = resolvedLabel
            serviceDiscoveryStarted = false
            cccdOperation = CccdOperation.Idle
            connectTimeoutJob?.cancel()
            mtuFallbackJob?.cancel()
            cccdTimeoutJob?.cancel()
        }

        _discoveredCharacteristics.value = emptyList()
        _selectedCharacteristic.value = null
        _characteristicError.value = null
        _connectionState.value = ConnectionState.Connecting

        val opened = connection.open()
        if (!opened) {
            abortActiveConnection(
                expected = connection,
                errorMessage = "Falha ao abrir conexão GATT."
            )
            return
        }

        synchronized(stateLock) {
            if (activeGatt === connection && _connectionState.value !is ConnectionState.Connected) {
                connectTimeoutJob?.cancel()
                connectTimeoutJob = scope.launch {
                    delay(connectTimeoutMillis)
                    val timedOut = synchronized(stateLock) {
                        activeGatt === connection &&
                            _connectionState.value !is ConnectionState.Connected
                    }
                    if (timedOut) {
                        abortActiveConnection(
                            expected = connection,
                            errorMessage = "Tempo esgotado ao conectar e descobrir serviços de $resolvedLabel."
                        )
                    }
                }
            }
        }
    }

    override suspend fun selectCharacteristic(serviceUuid: String, characteristicUuid: String) {
        if (!transport.hasPermissions()) {
            _characteristicError.value = "Permissões Bluetooth ausentes."
            return
        }

        val targetInfo = _discoveredCharacteristics.value.firstOrNull {
            it.serviceUuid.equals(serviceUuid, ignoreCase = true) &&
                it.characteristicUuid.equals(characteristicUuid, ignoreCase = true)
        }
        if (targetInfo == null) {
            _characteristicError.value = "Característica BLE não encontrada."
            return
        }

        val currentSelected = _selectedCharacteristic.value
        if (currentSelected != null &&
            currentSelected.serviceUuid.equals(serviceUuid, ignoreCase = true) &&
            currentSelected.characteristicUuid.equals(characteristicUuid, ignoreCase = true)
        ) {
            _characteristicError.value = null
            return
        }

        val connection: BleGattConnection
        synchronized(stateLock) {
            val gatt = activeGatt
            if (gatt == null || _connectionState.value !is ConnectionState.Connected) {
                _characteristicError.value = "Nenhum dispositivo BLE conectado."
                return
            }
            if (cccdOperation !is CccdOperation.Idle) {
                _characteristicError.value =
                    "Aguarde a configuração atual de notificações terminar."
                return
            }
            connection = gatt
        }

        _characteristicError.value = null

        if (currentSelected != null) {
            connection.setCharacteristicNotification(
                currentSelected.serviceUuid,
                currentSelected.characteristicUuid,
                false
            )
            if (connection.hasCccdDescriptor(
                    currentSelected.serviceUuid,
                    currentSelected.characteristicUuid
                )
            ) {
                synchronized(stateLock) {
                    if (activeGatt !== connection) return
                    cccdOperation = CccdOperation.DisablingPrevious(
                        previous = currentSelected,
                        nextTarget = targetInfo
                    )
                    scheduleCccdTimeoutLocked(connection)
                }
                val disableStarted = connection.writeCccd(
                    currentSelected.serviceUuid,
                    currentSelected.characteristicUuid,
                    CccdWriteMode.DISABLE
                )
                if (!disableStarted) {
                    synchronized(stateLock) {
                        cccdTimeoutJob?.cancel()
                        cccdTimeoutJob = null
                        cccdOperation = CccdOperation.Idle
                    }
                    _selectedCharacteristic.value = null
                    enableTargetCharacteristic(connection, targetInfo)
                }
                return
            } else {
                _selectedCharacteristic.value = null
            }
        }

        enableTargetCharacteristic(connection, targetInfo)
    }

    override suspend fun disconnect() {
        stopScanInternal()
        detachAndGracefullyCloseActiveGatt()
        _connectionState.value = ConnectionState.Disconnected
    }

    override fun close() {
        stopScanInternal()
        val toClose = mutableListOf<BleGattConnection>()
        synchronized(stateLock) {
            connectTimeoutJob?.cancel()
            connectTimeoutJob = null
            mtuFallbackJob?.cancel()
            mtuFallbackJob = null
            cccdTimeoutJob?.cancel()
            cccdTimeoutJob = null
            serviceDiscoveryStarted = false
            cccdOperation = CccdOperation.Idle
            activeGatt?.let { toClose.add(it) }
            activeGatt = null
            toClose.addAll(closingGatts)
            closingGatts.clear()
        }
        toClose.forEach { runCatching { it.close() } }
        clearCharacteristicFlows()
        _discoveredDevices.value = emptyList()
        _connectionState.value = ConnectionState.Disconnected
        scope.cancel()
    }

    private fun enableTargetCharacteristic(
        connection: BleGattConnection,
        target: BleCharacteristicInfo
    ) {
        val localEnabled = connection.setCharacteristicNotification(
            target.serviceUuid,
            target.characteristicUuid,
            true
        )
        if (!localEnabled) {
            _characteristicError.value =
                "Não foi possível ativar notificações localmente para esta característica."
            return
        }

        if (!connection.hasCccdDescriptor(target.serviceUuid, target.characteristicUuid)) {
            _selectedCharacteristic.value = target
            _characteristicError.value = null
            return
        }

        val mode = if (target.supportsNotify) {
            CccdWriteMode.ENABLE_NOTIFY
        } else {
            CccdWriteMode.ENABLE_INDICATE
        }

        synchronized(stateLock) {
            if (activeGatt !== connection) return
            cccdOperation = CccdOperation.EnablingTarget(target)
            scheduleCccdTimeoutLocked(connection)
        }

        val writeStarted = connection.writeCccd(
            target.serviceUuid,
            target.characteristicUuid,
            mode
        )
        if (!writeStarted) {
            synchronized(stateLock) {
                cccdTimeoutJob?.cancel()
                cccdTimeoutJob = null
                cccdOperation = CccdOperation.Idle
            }
            connection.setCharacteristicNotification(
                target.serviceUuid,
                target.characteristicUuid,
                false
            )
            _characteristicError.value =
                "Falha ao enviar configuração CCCD (0x2902). Verifique outra característica ou tente novamente."
        }
    }

    private fun scheduleCccdTimeoutLocked(connection: BleGattConnection) {
        cccdTimeoutJob?.cancel()
        cccdTimeoutJob = scope.launch {
            delay(cccdTimeoutMillis)
            val timedOutOp = synchronized(stateLock) {
                if (activeGatt === connection && cccdOperation !is CccdOperation.Idle) {
                    val op = cccdOperation
                    cccdOperation = CccdOperation.Idle
                    op
                } else {
                    null
                }
            }
            if (timedOutOp != null) {
                _characteristicError.value =
                    "Tempo esgotado ao configurar notificações (CCCD)."
            }
        }
    }

    private fun scheduleMtuFallback(connection: BleGattConnection) {
        synchronized(stateLock) {
            if (activeGatt !== connection) return
            mtuFallbackJob?.cancel()
            mtuFallbackJob = scope.launch {
                delay(mtuFallbackMillis)
                startServiceDiscoveryOnce(connection)
            }
        }
    }

    private fun startServiceDiscoveryOnce(connection: BleGattConnection) {
        val shouldStart = synchronized(stateLock) {
            if (activeGatt !== connection || serviceDiscoveryStarted) {
                false
            } else {
                serviceDiscoveryStarted = true
                mtuFallbackJob?.cancel()
                mtuFallbackJob = null
                true
            }
        }
        if (!shouldStart) return

        val started = connection.discoverServices()
        if (!started) {
            abortActiveConnection(
                expected = connection,
                errorMessage = "Não foi possível descobrir os serviços BLE."
            )
        }
    }

    private fun stopScanInternal() {
        val wasScanning = synchronized(stateLock) {
            scanTimeoutJob?.cancel()
            scanTimeoutJob = null
            val active = isScanning
            isScanning = false
            active
        }
        if (wasScanning) {
            transport.stopScan()
        }
    }

    private fun detachAndGracefullyCloseActiveGatt() {
        val gattToDisconnect: BleGattConnection?
        synchronized(stateLock) {
            connectTimeoutJob?.cancel()
            connectTimeoutJob = null
            mtuFallbackJob?.cancel()
            mtuFallbackJob = null
            cccdTimeoutJob?.cancel()
            cccdTimeoutJob = null
            serviceDiscoveryStarted = false
            cccdOperation = CccdOperation.Idle
            gattToDisconnect = activeGatt
            activeGatt = null
            if (gattToDisconnect != null) {
                closingGatts.add(gattToDisconnect)
            }
        }

        clearCharacteristicFlows()

        if (gattToDisconnect != null) {
            runCatching { gattToDisconnect.disconnect() }
            scope.launch {
                delay(disconnectCloseTimeoutMillis)
                val stillPendingClose = synchronized(stateLock) {
                    closingGatts.remove(gattToDisconnect)
                }
                if (stillPendingClose) {
                    runCatching { gattToDisconnect.close() }
                }
            }
        }
    }

    private fun abortActiveConnection(expected: BleGattConnection, errorMessage: String) {
        val wasActive = synchronized(stateLock) {
            if (activeGatt !== expected) {
                closingGatts.remove(expected)
                false
            } else {
                connectTimeoutJob?.cancel()
                connectTimeoutJob = null
                mtuFallbackJob?.cancel()
                mtuFallbackJob = null
                cccdTimeoutJob?.cancel()
                cccdTimeoutJob = null
                serviceDiscoveryStarted = false
                cccdOperation = CccdOperation.Idle
                activeGatt = null
                true
            }
        }

        runCatching { expected.close() }

        if (wasActive) {
            clearCharacteristicFlows()
            _connectionState.value = ConnectionState.Error(errorMessage)
        }
    }

    private fun clearCharacteristicFlows() {
        _discoveredCharacteristics.value = emptyList()
        _selectedCharacteristic.value = null
        _characteristicError.value = null
    }

    companion object {
        private const val PREFERRED_MTU = 247
        private const val DEFAULT_SCAN_TIMEOUT_MILLIS = 15_000L
        private const val DEFAULT_CONNECT_TIMEOUT_MILLIS = 15_000L
        private const val DEFAULT_MTU_FALLBACK_MILLIS = 3_000L
        private const val DEFAULT_CCCD_TIMEOUT_MILLIS = 5_000L
        private const val DEFAULT_DISCONNECT_CLOSE_TIMEOUT_MILLIS = 1_500L
    }
}
