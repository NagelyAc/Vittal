package com.example.vittal

import android.Manifest
import android.bluetooth.*
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.MenuItem
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.core.app.ActivityCompat

class BluetoothActivity : AppCompatActivity() {
    private lateinit var txtEstado: TextView
    private lateinit var btnBuscar: Button
    private lateinit var toolbar: Toolbar

    companion object {
        var bluetoothGatt: BluetoothGatt? = null
        const val DEVICE_ADDRESS = "94:A9:90:7C:22:DE" // REVISA QUE ESTA MAC SEA LA TUYA

        @Volatile var latestData: String? = null

        private const val TAG = "Bluetooth_DEBUG"
    }

    private val SERVICE_UUID = java.util.UUID.fromString("12345678-1234-1234-1234-1234567890AB")
    private val CHARACTERISTIC_UUID = java.util.UUID.fromString("87654321-4321-4321-4321-BA0987654321")
    private val CLIENT_CHARACTERISTIC_CONFIG_UUID = java.util.UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

    // UUIDs del servicio de Configuración
    private val CONFIG_SERVICE_UUID = java.util.UUID.fromString("9A000001-B5A3-F393-E0A9-E50E24DCCA9E")
    private val CONFIG_WIFI_CHAR_UUID = java.util.UUID.fromString("9A000002-B5A3-F393-E0A9-E50E24DCCA9E")


    private val bluetoothAdapter by lazy {
        (getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter
    }

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { perms ->
            val granted = perms.values.all { it }
            if (!granted)
                Toast.makeText(this, "Permisos Bluetooth requeridos", Toast.LENGTH_SHORT).show()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_bluetooth)

        toolbar = findViewById(R.id.toolbar_bluetooth)
        setSupportActionBar(toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        txtEstado = findViewById(R.id.txtEstadoBt)
        btnBuscar = findViewById(R.id.btnBuscarBt)

        requestPermissions()
        enableBluetooth()

        btnBuscar.setOnClickListener {
            if (bluetoothGatt == null) {
                connectToDevice()
            } else {
                Toast.makeText(this, "Ya estás conectado", Toast.LENGTH_SHORT).show()
            }
        }

        if (bluetoothGatt != null) {
            // Chequear el estado real de la conexión
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                    txtEstado.text = "⚠️ Permisos insuficientes"
                    return
                }
            }
            val manager = getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
            val connectedDevices = manager.getConnectedDevices(BluetoothProfile.GATT)
            if (connectedDevices.any { it.address == DEVICE_ADDRESS }) {
                txtEstado.text = "✅ Conectado al ESP32-C3"
            } else {
                txtEstado.text = "⚪ Desconectado"
                bluetoothGatt = null // Sincronizar estado
            }
        } else {
            txtEstado.text = "⚪ Desconectado"
        }
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) {
            onBackPressedDispatcher.onBackPressed()
            return true
        }
        return super.onOptionsItemSelected(item)
    }

    private fun requestPermissions() {
        val perms = mutableListOf(
            Manifest.permission.BLUETOOTH,
            Manifest.permission.BLUETOOTH_ADMIN,
            Manifest.permission.ACCESS_FINE_LOCATION
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            perms.add(Manifest.permission.BLUETOOTH_CONNECT)
            perms.add(Manifest.permission.BLUETOOTH_SCAN)
        }
        permissionLauncher.launch(perms.toTypedArray())
    }

    @Suppress("DEPRECATION")
    private fun enableBluetooth() {
        if (bluetoothAdapter == null || !bluetoothAdapter.isEnabled) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                    Toast.makeText(this, "Permiso BLUETOOTH_CONNECT requerido para habilitar Bluetooth", Toast.LENGTH_SHORT).show()
                    return
                }
            }
            startActivityForResult(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE), 1)
        }
    }

    private fun connectToDevice() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                Toast.makeText(this, "Faltan permisos de BLUETOOTH_CONNECT", Toast.LENGTH_SHORT).show()
                return
            }
        }

        try {
            val device = bluetoothAdapter.getRemoteDevice(DEVICE_ADDRESS)
            txtEstado.text = "🔄 Conectando al dispositivo..."

            // --- ¡¡LA CORRECCIÓN ESTÁ AQUÍ!! ---
            // Cambiamos 'this' por 'applicationContext'
            // Esto ata la conexión a la App, no a la Activity.
            bluetoothGatt = device.connectGatt(applicationContext, false, gattCallback)
            // --- FIN DE LA CORRECCIÓN ---

        } catch (e: Exception) {
            Log.e(TAG, "Error al iniciar conexión: ${e.message}", e)
            Toast.makeText(this, "Error al conectar: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            // Ya no usamos runOnUiThread aquí porque el contexto podría estar destruido
            // Solo actualizamos las variables estáticas
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                Log.i(TAG, "GATT Conectado, negociando MTU...")
                bluetoothGatt = gatt // Asignar el gatt estático

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    if (ActivityCompat.checkSelfPermission(applicationContext, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                        return
                    }
                }
                gatt.requestMtu(100)
            } else {
                Log.w(TAG, "GATT Desconectado.")
                gatt.close() // Cerrar la conexión actual
                bluetoothGatt = null // Poner el gatt estático a null
            }

            // Actualizar la UI de forma segura
            // (Esto solo funcionará si la Activity está visible)
            runOnUiThread {
                if (newState == BluetoothProfile.STATE_CONNECTED) {
                    txtEstado.text = "✅ Conectado, negociando MTU..."
                } else {
                    txtEstado.text = "❌ Desconectado"
                }
            }
        }

        override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
            super.onMtuChanged(gatt, mtu, status)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (ActivityCompat.checkSelfPermission(applicationContext, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                    return
                }
            }
            if (status == BluetoothGatt.GATT_SUCCESS) {
                Log.i(TAG, "MTU cambiado a $mtu. Descubriendo servicios...")
                gatt.discoverServices()
            } else {
                Log.w(TAG, "Error al cambiar MTU. Descubriendo servicios de todas formas...")
                gatt.discoverServices()
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                Log.i(TAG, "Servicios descubiertos.")
                val dataService = gatt.getService(SERVICE_UUID)
                val dataCharacteristic = dataService?.getCharacteristic(CHARACTERISTIC_UUID)
                if (dataCharacteristic != null) {
                    enableNotifications(gatt, dataCharacteristic)
                }

                val configService = gatt.getService(CONFIG_SERVICE_UUID)
                if (configService != null) {
                    Log.i(TAG, "¡Servicio de Configuración Wi-Fi encontrado!")
                }

                runOnUiThread { txtEstado.text = "📡 Notificaciones activadas" }
            }
        }

    override fun onCharacteristicChanged(
        gatt: BluetoothGatt,
        characteristic: BluetoothGattCharacteristic,
        value: ByteArray
    ) {
        val valor = value.decodeToString().trim()
        Log.d(TAG, "DATO BLE RECIBIDO: '$valor'")
        latestData = valor
    }
    }

    @Suppress("DEPRECATION")
    private fun enableNotifications(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                return
            }
        }
        gatt.setCharacteristicNotification(characteristic, true)
        val descriptor = characteristic.getDescriptor(CLIENT_CHARACTERISTIC_CONFIG_UUID)
        descriptor?.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
        gatt.writeDescriptor(descriptor)
    }

    override fun onDestroy() {
        super.onDestroy()
        // Ya no cerramos la conexión aquí, porque queremos que sea persistente.
        // La conexión solo se cierra/nulifica en el onConnectionStateChange.
    }
}