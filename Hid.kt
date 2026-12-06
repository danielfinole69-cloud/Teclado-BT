package com.example.tecladomousebt

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothHidDeviceAppSdpSettings
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import java.util.concurrent.Executors

object HidDescriptor {
    val bytes: ByteArray = intArrayOf(
        // Teclado (Report ID 1)
        0x05, 0x01, 0x09, 0x06, 0xA1, 0x01, 0x85, 0x01,
        0x05, 0x07, 0x19, 0xE0, 0x29, 0xE7, 0x15, 0x00, 0x25, 0x01,
        0x75, 0x01, 0x95, 0x08, 0x81, 0x02,
        0x95, 0x01, 0x75, 0x08, 0x81, 0x01,
        0x95, 0x06, 0x75, 0x08, 0x15, 0x00, 0x26, 0xFF, 0x00,
        0x05, 0x07, 0x19, 0x00, 0x2A, 0xFF, 0x00, 0x81, 0x00,
        0xC0,
        // Mouse (Report ID 2)
        0x05, 0x01, 0x09, 0x02, 0xA1, 0x01, 0x85, 0x02, 0x09, 0x01, 0xA1, 0x00,
        0x05, 0x09, 0x19, 0x01, 0x29, 0x03, 0x15, 0x00, 0x25, 0x01,
        0x95, 0x03, 0x75, 0x01, 0x81, 0x02,
        0x95, 0x01, 0x75, 0x05, 0x81, 0x03,
        0x05, 0x01, 0x09, 0x30, 0x09, 0x31, 0x09, 0x38,
        0x15, 0x81, 0x25, 0x7F, 0x75, 0x08, 0x95, 0x03, 0x81, 0x06,
        0xC0, 0xC0
    ).map { it.toByte() }.toByteArray()
}

@SuppressLint("MissingPermission")
class HidController(
    private val context: Context,
    private val onStatus: (String) -> Unit
) {
    private val adapter: BluetoothAdapter? =
        (context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter
    private var hid: BluetoothHidDevice? = null
    private val executor = Executors.newSingleThreadExecutor()

    @Volatile
    var host: BluetoothDevice? = null

    @Volatile
    var registered = false

    private val callback = object : BluetoothHidDevice.Callback() {
        override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, registered: Boolean) {
            this@HidController.registered = registered
            onStatus(
                if (registered) "Pronto. Pareie com o PC e toque no nome dele na lista."
                else "Perfil HID não registrado"
            )
        }

        override fun onConnectionStateChanged(device: BluetoothDevice?, state: Int) {
            if (device == null) return
            when (state) {
                BluetoothProfile.STATE_CONNECTED -> {
                    host = device
                    onStatus("Conectado a " + (device.name ?: device.address))
                }
                BluetoothProfile.STATE_CONNECTING -> onStatus("Conectando…")
                BluetoothProfile.STATE_DISCONNECTED -> {
                    if (host?.address == device.address) host = null
                    onStatus("Desconectado")
                }
            }
        }
    }

    fun isBluetoothOn(): Boolean = adapter?.isEnabled == true

    fun start() {
        val a = adapter
        if (a == null) {
            onStatus("Este aparelho não tem Bluetooth")
            return
        }
        a.getProfileProxy(context, object : BluetoothProfile.ServiceListener {
            override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
                if (profile == BluetoothProfile.HID_DEVICE) {
                    val h = proxy as BluetoothHidDevice
                    hid = h
                    val sdp = BluetoothHidDeviceAppSdpSettings(
                        "Teclado e Mouse BT",
                        "Teclado e mouse",
                        "Android",
                        BluetoothHidDevice.SUBCLASS1_COMBO,
                        HidDescriptor.bytes
                    )
                    val ok = h.registerApp(sdp, null, null, executor, callback)
                    if (!ok) onStatus("Falha ao registrar o perfil HID")
                }
            }

            override fun onServiceDisconnected(profile: Int) {
                hid = null
                registered = false
            }
        }, BluetoothProfile.HID_DEVICE)
    }

    fun stop() {
        try {
            hid?.unregisterApp()
        } catch (e: Exception) {
        }
        val h = hid
        if (h != null) {
            try {
                adapter?.closeProfileProxy(BluetoothProfile.HID_DEVICE, h)
            } catch (e: Exception) {
            }
        }
        hid = null
    }

    fun bondedDevices(): List<BluetoothDevice> =
        adapter?.bondedDevices?.toList() ?: emptyList()

    fun connect(device: BluetoothDevice) {
        hid?.connect(device)
    }

    fun disconnect() {
        val h = host
        if (h != null) hid?.disconnect(h)
    }

    private fun send(id: Int, data: ByteArray) {
        val h = host ?: return
        hid?.sendReport(h, id, data)
    }

    fun keyboardReport(modifiers: Int, vararg keys: Int) {
        val d = ByteArray(8)
        d[0] = modifiers.toByte()
        for (i in 0 until minOf(keys.size, 6)) d[2 + i] = keys[i].toByte()
        send(1, d)
    }

    fun mouseReport(buttons: Int, dx: Int, dy: Int, wheel: Int) {
        send(
            2,
            byteArrayOf(
                buttons.toByte(),
                dx.coerceIn(-127, 127).toByte(),
                dy.coerceIn(-127, 127).toByte(),
                wheel.coerceIn(-127, 127).toByte()
            )
        )
    }

    fun mouseMove(buttons: Int, dx: Int, dy: Int) {
        var x = dx
        var y = dy
        while (x != 0 || y != 0) {
            val sx = x.coerceIn(-127, 127)
            val sy = y.coerceIn(-127, 127)
            mouseReport(buttons, sx, sy, 0)
            x -= sx
            y -= sy
        }
    }
}
