package com.librasconnect.platform.bluetooth

import android.bluetooth.BluetoothGatt
import com.librasconnect.domain.model.BleCharacteristicInfo
import com.librasconnect.domain.model.BleRawPacket
import com.librasconnect.domain.model.ConnectionState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AndroidBleGloveClientTest {

    private val customCharA = BleCharacteristicInfo(
        serviceUuid = "12340000-0000-1000-8000-00805f9b34fb",
        characteristicUuid = "12340001-0000-1000-8000-00805f9b34fb",
        supportsNotify = true,
        supportsIndicate = false
    )

    private val customCharB = BleCharacteristicInfo(
        serviceUuid = "12340000-0000-1000-8000-00805f9b34fb",
        characteristicUuid = "12340002-0000-1000-8000-00805f9b34fb",
        supportsNotify = true,
        supportsIndicate = false
    )

    private val systemServiceChangedChar = BleCharacteristicInfo(
        serviceUuid = "00001801-0000-1000-8000-00805f9b34fb",
        characteristicUuid = "00002a05-0000-1000-8000-00805f9b34fb",
        supportsNotify = false,
        supportsIndicate = true
    )

    @Test
    fun `callback atrasado de GATT antigo nao altera nem limpa uma conexao nova`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val clientScope = TestScope(dispatcher)
        val transport = FakeBleTransportAdapter()
        val client = createClient(transport, clientScope)

        val packets = mutableListOf<BleRawPacket>()
        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            client.incomingPackets.collect { packets.add(it) }
        }

        // Conexao 1
        client.connect("AA:BB:CC:DD:EE:01")
        val oldConn = transport.connections[0]
        val oldListener = transport.listeners[0]
        oldListener.onConnectionStateChange(oldConn, BluetoothGatt.GATT_SUCCESS, true)
        oldListener.onMtuChanged(oldConn, 247, BluetoothGatt.GATT_SUCCESS)
        oldListener.onServicesDiscovered(oldConn, BluetoothGatt.GATT_SUCCESS, listOf(customCharA))
        assertTrue(client.connectionState.value is ConnectionState.Connected)

        // Inicia Conexao 2 (desacopla a antiga graciosamente)
        client.connect("AA:BB:CC:DD:EE:02")
        val newConn = transport.connections[1]
        val newListener = transport.listeners[1]
        newListener.onConnectionStateChange(newConn, BluetoothGatt.GATT_SUCCESS, true)
        newListener.onMtuChanged(newConn, 247, BluetoothGatt.GATT_SUCCESS)
        newListener.onServicesDiscovered(newConn, BluetoothGatt.GATT_SUCCESS, listOf(customCharB))
        assertEquals(ConnectionState.Connected("AA:BB:CC:DD:EE:02"), client.connectionState.value)
        assertEquals(listOf(customCharB), client.discoveredCharacteristics.value)

        // Callbacks atrasados da Conexao 1 chegam agora: devem ser ignorados e fechar oldConn
        oldListener.onCharacteristicNotification(oldConn, customCharA.characteristicUuid, "LIXO".toByteArray())
        oldListener.onConnectionStateChange(oldConn, 133, false)

        assertTrue(oldConn.closed)
        assertFalse(newConn.closed)
        assertEquals(ConnectionState.Connected("AA:BB:CC:DD:EE:02"), client.connectionState.value)
        assertEquals(listOf(customCharB), client.discoveredCharacteristics.value)
        assertTrue(packets.isEmpty())

        collectJob.cancel()
        client.close()
    }

    @Test
    fun `falha ao habilitar CCCD preserva o estado Connected e expoe characteristicError`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val clientScope = TestScope(dispatcher)
        val transport = FakeBleTransportAdapter()
        val client = createClient(transport, clientScope)

        client.connect("AA:BB:CC:DD:EE:01")
        val conn = transport.connections.single()
        val listener = transport.listeners.single()
        listener.onConnectionStateChange(conn, BluetoothGatt.GATT_SUCCESS, true)
        listener.onMtuChanged(conn, 247, BluetoothGatt.GATT_SUCCESS)
        listener.onServicesDiscovered(conn, BluetoothGatt.GATT_SUCCESS, listOf(customCharA, customCharB))

        // Caso 1: writeCccd falha imediatamente
        conn.failNextCccdWrite = true
        client.selectCharacteristic(customCharA.serviceUuid, customCharA.characteristicUuid)

        assertTrue(client.connectionState.value is ConnectionState.Connected)
        assertNull(client.selectedCharacteristic.value)
        assertNotNull(client.characteristicError.value)
        assertFalse(conn.closed)

        // Caso 2: writeCccd inicia mas callback retorna status de erro GATT (ex: 133)
        client.selectCharacteristic(customCharB.serviceUuid, customCharB.characteristicUuid)
        listener.onCccdWriteCompleted(conn, 133)

        assertTrue(client.connectionState.value is ConnectionState.Connected)
        assertNull(client.selectedCharacteristic.value)
        assertNotNull(client.characteristicError.value)
        assertFalse(conn.closed)

        client.close()
    }

    @Test
    fun `fallback de MTU inicia discoverServices uma unica vez e timeout cobre descoberta de servicos`() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            val clientScope = TestScope(dispatcher)
            val transport = FakeBleTransportAdapter()
            val client = createClient(
                transport = transport,
                scope = clientScope,
                connectTimeoutMillis = 10_000L,
                mtuFallbackMillis = 2_000L
            )

            client.connect("AA:BB:CC:DD:EE:01")
            val conn = transport.connections.single()
            val listener = transport.listeners.single()

            // Conectou no nivel GATT e pediu MTU, mas onMtuChanged nao chegou
            listener.onConnectionStateChange(conn, BluetoothGatt.GATT_SUCCESS, true)
            assertEquals(0, conn.discoverServicesCount)

            // Apos 2s de fallback de MTU, discoverServices deve iniciar exatamente 1 vez
            advanceTimeBy(2_001L)
            assertEquals(1, conn.discoverServicesCount)

            // Se onMtuChanged chegar atrasado depois do fallback, discoverServices NAO pode rodar 2 vezes
            listener.onMtuChanged(conn, 23, BluetoothGatt.GATT_SUCCESS)
            assertEquals(1, conn.discoverServicesCount)

            // Se onServicesDiscovered nunca chegar ate os 10s totais, o timeout encerra a conexao com erro
            advanceTimeBy(8_500L)
            assertTrue(client.connectionState.value is ConnectionState.Error)
            assertTrue(conn.closed)

            client.close()
        }

    @Test
    fun `bloqueia operacoes CCCD concorrentes e desabilita CCCD anterior ao trocar caracteristica`() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            val clientScope = TestScope(dispatcher)
            val transport = FakeBleTransportAdapter()
            val client = createClient(transport, clientScope)

            client.connect("AA:BB:CC:DD:EE:01")
            val conn = transport.connections.single()
            val listener = transport.listeners.single()
            listener.onConnectionStateChange(conn, BluetoothGatt.GATT_SUCCESS, true)
            listener.onMtuChanged(conn, 247, BluetoothGatt.GATT_SUCCESS)
            listener.onServicesDiscovered(
                conn,
                BluetoothGatt.GATT_SUCCESS,
                listOf(systemServiceChangedChar, customCharA, customCharB)
            )

            // Verifica tambem priorizacao: customizadas vem antes de 0x2A05 do sistema
            assertEquals(
                listOf(customCharA, customCharB, systemServiceChangedChar),
                client.discoveredCharacteristics.value
            )
            assertTrue(systemServiceChangedChar.isStandardGattService)
            assertNotNull(systemServiceChangedChar.standardLabel)

            // Inicia habilitacao de customCharA (pendente ate onCccdWriteCompleted)
            client.selectCharacteristic(customCharA.serviceUuid, customCharA.characteristicUuid)
            assertEquals(1, conn.cccdWrites.size)
            assertEquals(customCharA.characteristicUuid to CccdWriteMode.ENABLE_NOTIFY, conn.cccdWrites.last())

            // Tentativa concorrente enquanto customCharA ainda nao concluiu: deve ser bloqueada
            client.selectCharacteristic(customCharB.serviceUuid, customCharB.characteristicUuid)
            assertEquals(1, conn.cccdWrites.size)
            assertNotNull(client.characteristicError.value)
            assertTrue(client.connectionState.value is ConnectionState.Connected)

            // Conclui customCharA
            listener.onCccdWriteCompleted(conn, BluetoothGatt.GATT_SUCCESS)
            assertEquals(customCharA, client.selectedCharacteristic.value)
            assertNull(client.characteristicError.value)

            // Agora troca de customCharA para customCharB: deve desabilitar A primeiro e so depois habilitar B
            client.selectCharacteristic(customCharB.serviceUuid, customCharB.characteristicUuid)
            assertEquals(2, conn.cccdWrites.size)
            assertEquals(customCharA.characteristicUuid to CccdWriteMode.DISABLE, conn.cccdWrites.last())

            listener.onCccdWriteCompleted(conn, BluetoothGatt.GATT_SUCCESS)
            assertEquals(3, conn.cccdWrites.size)
            assertEquals(customCharB.characteristicUuid to CccdWriteMode.ENABLE_NOTIFY, conn.cccdWrites.last())

            listener.onCccdWriteCompleted(conn, BluetoothGatt.GATT_SUCCESS)
            assertEquals(customCharB, client.selectedCharacteristic.value)

            client.close()
        }

    @Test
    fun `desconexao graciosa aguarda callback ou fecha por timeout e verifica localizacao no Android 8 a 11`() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            val clientScope = TestScope(dispatcher)
            val transport = FakeBleTransportAdapter()
            val client = createClient(
                transport = transport,
                scope = clientScope,
                disconnectCloseTimeoutMillis = 1_500L
            )

            // Localizacao desligada (cenario Android 8-11)
            transport.locationRequiredAndDisabled = true
            client.startScan()
            assertTrue(client.connectionState.value is ConnectionState.Error)
            transport.locationRequiredAndDisabled = false

            // Conecta e desconecta manualmente sem resposta de callback -> fecha apos timeout de 1.5s
            client.connect("AA:BB:CC:DD:EE:01")
            val conn = transport.connections.single()
            val listener = transport.listeners.single()
            listener.onConnectionStateChange(conn, BluetoothGatt.GATT_SUCCESS, true)
            listener.onMtuChanged(conn, 247, BluetoothGatt.GATT_SUCCESS)
            listener.onServicesDiscovered(conn, BluetoothGatt.GATT_SUCCESS, listOf(customCharA))

            client.disconnect()
            assertEquals(ConnectionState.Disconnected, client.connectionState.value)
            assertTrue(conn.disconnectCalled)
            assertFalse(conn.closed)

            advanceTimeBy(1_501L)
            advanceUntilIdle()
            assertTrue(conn.closed)

            client.close()
        }

    private fun createClient(
        transport: FakeBleTransportAdapter,
        scope: TestScope,
        connectTimeoutMillis: Long = 15_000L,
        mtuFallbackMillis: Long = 3_000L,
        disconnectCloseTimeoutMillis: Long = 1_500L
    ): AndroidBleGloveClient = AndroidBleGloveClient(
        transport = transport,
        scope = scope,
        connectTimeoutMillis = connectTimeoutMillis,
        mtuFallbackMillis = mtuFallbackMillis,
        disconnectCloseTimeoutMillis = disconnectCloseTimeoutMillis,
        clock = { 1000L }
    )

    private class FakeBleTransportAdapter : BleTransportAdapter {
        var permissionsGranted: Boolean = true
        var bluetoothSupported: Boolean = true
        var bluetoothEnabled: Boolean = true
        var locationRequiredAndDisabled: Boolean = false

        val connections = mutableListOf<FakeBleGattConnection>()
        val listeners = mutableListOf<BleGattListener>()

        override fun hasPermissions(): Boolean = permissionsGranted
        override fun isBluetoothSupported(): Boolean = bluetoothSupported
        override fun isBluetoothEnabled(): Boolean = bluetoothEnabled
        override fun isLocationRequiredAndDisabled(): Boolean = locationRequiredAndDisabled

        override fun startScan(listener: BleScanListener): Result<Unit> = Result.success(Unit)
        override fun stopScan() = Unit
        override fun resolveDeviceName(address: String): String? = null

        override fun createConnection(
            address: String,
            listener: BleGattListener
        ): Result<BleGattConnection> {
            val connection = FakeBleGattConnection()
            connections.add(connection)
            listeners.add(listener)
            return Result.success(connection)
        }
    }

    private class FakeBleGattConnection : BleGattConnection {
        var opened: Boolean = false
        var disconnectCalled: Boolean = false
        var closed: Boolean = false
        var discoverServicesCount: Int = 0
        var failNextCccdWrite: Boolean = false
        val cccdWrites = mutableListOf<Pair<String, CccdWriteMode>>()

        override fun open(): Boolean {
            opened = true
            return true
        }

        override fun requestMtu(mtu: Int): Boolean = true

        override fun discoverServices(): Boolean {
            discoverServicesCount++
            return true
        }

        override fun setCharacteristicNotification(
            serviceUuid: String,
            characteristicUuid: String,
            enable: Boolean
        ): Boolean = true

        override fun hasCccdDescriptor(serviceUuid: String, characteristicUuid: String): Boolean = true

        override fun writeCccd(
            serviceUuid: String,
            characteristicUuid: String,
            mode: CccdWriteMode
        ): Boolean {
            if (failNextCccdWrite) {
                failNextCccdWrite = false
                return false
            }
            cccdWrites.add(characteristicUuid to mode)
            return true
        }

        override fun disconnect() {
            disconnectCalled = true
        }

        override fun close() {
            closed = true
        }
    }
}
