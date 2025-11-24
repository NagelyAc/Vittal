package com.example.vittal

import android.Manifest
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCharacteristic
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.MenuItem
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.core.app.ActivityCompat
import org.json.JSONObject

class ConfigWifiActivity : AppCompatActivity() {

    private lateinit var editSsid: EditText
    private lateinit var editPassword: EditText
    private lateinit var btnGuardarWifi: Button
    private lateinit var txtWifiStatus: TextView
    private lateinit var toolbar: Toolbar

    private val CONFIG_SERVICE_UUID = java.util.UUID.fromString("9A000001-B5A3-F393-E0A9-E50E24DCCA9E")
    private val CONFIG_WIFI_CHAR_UUID = java.util.UUID.fromString("9A000002-B5A3-F393-E0A9-E50E24DCCA9E")

    private val TAG = "ConfigWifiActivity"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_config_wifi)

        toolbar = findViewById(R.id.toolbar_config_wifi)
        setSupportActionBar(toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        editSsid = findViewById(R.id.editSsid)
        editPassword = findViewById(R.id.editPassword)
        btnGuardarWifi = findViewById(R.id.btnGuardarWifi)
        txtWifiStatus = findViewById(R.id.txtWifiStatus)

        btnGuardarWifi.setOnClickListener {
            val ssid = editSsid.text.toString()
            val pass = editPassword.text.toString()

            if (ssid.isEmpty() || pass.isEmpty()) {
                Toast.makeText(this, "SSID y Contraseña no pueden estar vacíos", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            enviarCredenciales(ssid, pass)
        }
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) {
            onBackPressedDispatcher.onBackPressed()
            return true
        }
        return super.onOptionsItemSelected(item)
    }

    private fun enviarCredenciales(ssid: String, pass: String) {
        val gatt = BluetoothActivity.bluetoothGatt
        if (gatt == null) {
            txtWifiStatus.text = "Error: La pulsera no está conectada por BLE."
            return
        }

        txtWifiStatus.text = "Buscando servicio de configuración..."
        val configService = gatt.getService(CONFIG_SERVICE_UUID)
        if (configService == null) {
            txtWifiStatus.text = "Error: El servicio de configuración no se encontró."
            return
        }

        val wifiCharacteristic = configService.getCharacteristic(CONFIG_WIFI_CHAR_UUID)
        if (wifiCharacteristic == null) {
            txtWifiStatus.text = "Error: La característica de Wi-Fi no se encontró."
            return
        }

        txtWifiStatus.text = "Enviando credenciales..."

        try {
            val json = JSONObject().apply {
                put("ssid", ssid)
                put("pass", pass)
            }
            val payload = json.toString().toByteArray(Charsets.UTF_8)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                    txtWifiStatus.text = "Error: Faltan permisos de Bluetooth."
                    return
                }
            }

            wifiCharacteristic.value = payload
            wifiCharacteristic.writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT

            @Suppress("DEPRECATION")
            val success = gatt.writeCharacteristic(wifiCharacteristic)

            if (success) {
                txtWifiStatus.text = "¡Credenciales enviadas!\nLa pulsera se reiniciará."
                Toast.makeText(this, "Datos enviados. La pulsera se reiniciará.", Toast.LENGTH_LONG).show()
            } else {
                txtWifiStatus.text = "Error al enviar datos."
            }

        } catch (e: Exception) {
            Log.e(TAG, "Error al crear JSON o enviar", e)
            txtWifiStatus.text = "Error: ${e.message}"
        }
    }
}