package com.example.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothServerSocket
import android.bluetooth.BluetoothSocket
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import com.example.model.BluetoothDeviceItem
import com.example.model.GameProtocol
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.IOException
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Real Android Bluetooth Classic (RFCOMM) star-topology transport.
 * Host listens on a shared service UUID and accepts multiple concurrent client sockets.
 * Guests discover nearby/paired Bluetooth devices and connect to the host's RFCOMM socket.
 */
class BluetoothGameTransport(
    private val appContext: Context,
) {
    private val transportScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private data class SocketChannel(
        val id: String,
        val socket: BluetoothSocket,
        val writer: BufferedWriter,
        val writeMutex: Mutex = Mutex(),
        var readJob: Job? = null,
    )

    @Volatile
    private var serverSocket: BluetoothServerSocket? = null
    private var acceptJob: Job? = null
    private val hostClients = ConcurrentHashMap<String, SocketChannel>()

    @Volatile
    private var guestChannel: SocketChannel? = null
    private var connectJob: Job? = null

    private var discoveryReceiver: BroadcastReceiver? = null

    private fun adapter(): BluetoothAdapter? = BluetoothPermissions.getBluetoothAdapter(appContext)

    @SuppressLint("MissingPermission")
    fun getPairedDevices(unnamedFallback: String): List<BluetoothDeviceItem> {
        if (!BluetoothPermissions.hasAllPermissions(appContext)) return emptyList()
        val btAdapter = adapter() ?: return emptyList()
        return try {
            btAdapter.bondedDevices
                .orEmpty()
                .map { device ->
                    BluetoothDeviceItem(
                        name = device.name?.takeIf { it.isNotBlank() } ?: unnamedFallback,
                        address = device.address,
                        isPaired = true,
                    )
                }
                .sortedBy { it.name.lowercase() }
        } catch (_: SecurityException) {
            emptyList()
        }
    }

    @SuppressLint("MissingPermission")
    fun startDiscovery(
        unnamedFallback: String,
        onDeviceFound: (BluetoothDeviceItem) -> Unit,
        onDiscoveryFinished: () -> Unit,
    ): Boolean {
        if (!BluetoothPermissions.hasAllPermissions(appContext)) return false
        val btAdapter = adapter() ?: return false
        stopDiscovery()

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                when (intent?.action) {
                    BluetoothDevice.ACTION_FOUND -> {
                        val device = IntentCompat.getParcelableExtra(
                            intent,
                            BluetoothDevice.EXTRA_DEVICE,
                            BluetoothDevice::class.java,
                        ) ?: return
                        val address = device.address ?: return
                        val deviceName = try {
                            device.name?.takeIf { it.isNotBlank() } ?: unnamedFallback
                        } catch (_: SecurityException) {
                            unnamedFallback
                        }
                        val paired = try {
                            device.bondState == BluetoothDevice.BOND_BONDED
                        } catch (_: SecurityException) {
                            false
                        }
                        onDeviceFound(
                            BluetoothDeviceItem(
                                name = deviceName,
                                address = address,
                                isPaired = paired,
                            ),
                        )
                    }
                    BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                        onDiscoveryFinished()
                    }
                }
            }
        }

        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_FOUND)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
        }
        discoveryReceiver = receiver
        ContextCompat.registerReceiver(
            appContext,
            receiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED,
        )

        return try {
            if (btAdapter.isDiscovering) {
                btAdapter.cancelDiscovery()
            }
            btAdapter.startDiscovery()
        } catch (_: SecurityException) {
            stopDiscovery()
            false
        }
    }

    @SuppressLint("MissingPermission")
    fun stopDiscovery() {
        discoveryReceiver?.let { receiver ->
            try {
                appContext.unregisterReceiver(receiver)
            } catch (_: IllegalArgumentException) {
                // Already unregistered
            }
            discoveryReceiver = null
        }
        try {
            val btAdapter = adapter()
            if (btAdapter != null && BluetoothPermissions.hasAllPermissions(appContext) && btAdapter.isDiscovering) {
                btAdapter.cancelDiscovery()
            }
        } catch (_: SecurityException) {
            // Ignored
        }
    }

    @SuppressLint("MissingPermission")
    fun startHostServer(
        onClientConnected: (clientId: String) -> Unit,
        onClientMessage: (clientId: String, message: GameProtocol.Message) -> Unit,
        onClientDisconnected: (clientId: String) -> Unit,
        onServerError: () -> Unit,
    ) {
        closeConnections()
        val btAdapter = adapter()
        if (btAdapter == null || !BluetoothPermissions.hasAllPermissions(appContext)) {
            onServerError()
            return
        }

        acceptJob = transportScope.launch {
            val server = try {
                btAdapter.listenUsingRfcommWithServiceRecord(
                    GameProtocol.SERVICE_NAME,
                    GameProtocol.APP_UUID,
                )
            } catch (_: IOException) {
                onServerError()
                return@launch
            } catch (_: SecurityException) {
                onServerError()
                return@launch
            }

            serverSocket = server

            while (isActive) {
                val clientSocket = try {
                    server.accept()
                } catch (_: IOException) {
                    break
                }

                val clientId = "p_${UUID.randomUUID().toString().take(8)}"
                val channel = createChannel(clientId, clientSocket)
                if (channel == null) {
                    closeQuietly(clientSocket)
                    continue
                }

                hostClients[clientId] = channel
                onClientConnected(clientId)

                channel.readJob = transportScope.launch {
                    readLoop(
                        channel = channel,
                        onMessage = { msg -> onClientMessage(clientId, msg) },
                        onDisconnect = {
                            hostClients.remove(clientId)
                            closeQuietly(clientSocket)
                            onClientDisconnected(clientId)
                        },
                    )
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun connectToHost(
        deviceAddress: String,
        onConnected: () -> Unit,
        onHostMessage: (GameProtocol.Message) -> Unit,
        onDisconnected: () -> Unit,
        onConnectError: () -> Unit,
    ) {
        closeConnections()
        stopDiscovery()
        val btAdapter = adapter()
        if (btAdapter == null || !BluetoothPermissions.hasAllPermissions(appContext)) {
            onConnectError()
            return
        }

        connectJob = transportScope.launch {
            val socket = try {
                val device = btAdapter.getRemoteDevice(deviceAddress)
                if (btAdapter.isDiscovering) {
                    btAdapter.cancelDiscovery()
                }
                device.createRfcommSocketToServiceRecord(GameProtocol.APP_UUID).also {
                    it.connect()
                }
            } catch (_: Exception) {
                onConnectError()
                return@launch
            }

            val channel = createChannel("host", socket)
            if (channel == null) {
                closeQuietly(socket)
                onConnectError()
                return@launch
            }

            guestChannel = channel
            onConnected()

            channel.readJob = transportScope.launch {
                readLoop(
                    channel = channel,
                    onMessage = onHostMessage,
                    onDisconnect = {
                        if (guestChannel === channel) {
                            guestChannel = null
                        }
                        closeQuietly(socket)
                        onDisconnected()
                    },
                )
            }
        }
    }

    fun sendToClient(clientId: String, message: GameProtocol.Message) {
        val channel = hostClients[clientId] ?: return
        transportScope.launch {
            writeMessage(channel, message)
        }
    }

    fun broadcastToClients(message: GameProtocol.Message) {
        val channels = hostClients.values.toList()
        transportScope.launch {
            channels.forEach { channel ->
                writeMessage(channel, message)
            }
        }
    }

    fun sendToHost(message: GameProtocol.Message) {
        val channel = guestChannel ?: return
        transportScope.launch {
            writeMessage(channel, message)
        }
    }

    suspend fun broadcastHostClosedAndClose() {
        withContext(Dispatchers.IO) {
            val channels = hostClients.values.toList()
            channels.forEach { channel ->
                writeMessage(channel, GameProtocol.Message.HostClosed)
            }
            closeConnections()
        }
    }

    fun closeConnections() {
        acceptJob?.cancel()
        acceptJob = null
        connectJob?.cancel()
        connectJob = null

        serverSocket?.let {
            try {
                it.close()
            } catch (_: IOException) {
            }
        }
        serverSocket = null

        hostClients.values.forEach { channel ->
            channel.readJob?.cancel()
            closeQuietly(channel.socket)
        }
        hostClients.clear()

        guestChannel?.let { channel ->
            channel.readJob?.cancel()
            closeQuietly(channel.socket)
        }
        guestChannel = null
    }

    fun dispose() {
        stopDiscovery()
        closeConnections()
        transportScope.cancel()
    }

    private fun createChannel(id: String, socket: BluetoothSocket): SocketChannel? {
        return try {
            val writer = BufferedWriter(OutputStreamWriter(socket.outputStream, Charsets.UTF_8))
            SocketChannel(id = id, socket = socket, writer = writer)
        } catch (_: IOException) {
            null
        }
    }

    private suspend fun writeMessage(channel: SocketChannel, message: GameProtocol.Message) {
        val payload = GameProtocol.encode(message)
        channel.writeMutex.withLock {
            try {
                channel.writer.write(payload)
                channel.writer.newLine()
                channel.writer.flush()
            } catch (_: IOException) {
                // Reader loop will detect and handle disconnect
            }
        }
    }

    private fun readLoop(
        channel: SocketChannel,
        onMessage: (GameProtocol.Message) -> Unit,
        onDisconnect: () -> Unit,
    ) {
        try {
            val reader = BufferedReader(InputStreamReader(channel.socket.inputStream, Charsets.UTF_8))
            while (true) {
                val line = reader.readLine() ?: break
                val parsed = GameProtocol.decode(line)
                if (parsed != null) {
                    onMessage(parsed)
                }
            }
        } catch (_: IOException) {
            // Socket closed or lost
        } finally {
            onDisconnect()
        }
    }

    private fun closeQuietly(socket: BluetoothSocket) {
        try {
            socket.close()
        } catch (_: IOException) {
        }
    }
}
