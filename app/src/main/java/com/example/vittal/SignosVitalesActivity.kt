package com.example.vittal

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.MenuItem
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class SignosVitalesActivity : AppCompatActivity() {

    private lateinit var txtBpmValue: TextView
    private lateinit var txtSpo2Value: TextView
    private lateinit var txtLastUpdated: TextView
    private lateinit var toolbar: Toolbar

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var runnable: Runnable

    private val TAG = "SignosVitales_DEBUG"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_signos_vitales)

        toolbar = findViewById(R.id.toolbar_signos)
        setSupportActionBar(toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        txtBpmValue = findViewById(R.id.txtBpmValue)
        txtSpo2Value = findViewById(R.id.txtSpo2Value)
        txtLastUpdated = findViewById(R.id.txtLastUpdated)

        Toast.makeText(this, "Conectando al servidor...", Toast.LENGTH_SHORT).show()

        runnable = object : Runnable {
            override fun run() {

                CoroutineScope(Dispatchers.IO).launch {
                    Log.d(TAG, "--- Buscando datos del SERVIDOR ---")
                    val response = ApiClient.fetchLatestData()

                    withContext(Dispatchers.Main) {
                        if (response != null) {
                            // --- ÉXITO DE API ---
                            Log.i(TAG, "¡ÉXITO! Datos del servidor: ${response.vitals}")
                            actualizarUIConServidor(response)
                        } else {
                            // --- FALLO DE API, USAR RESPALDO BLE ---
                            Log.e(TAG, "Error: No se pudo conectar al servidor. Intentando con datos BLE.")
                            actualizarUIConBLE()
                        }
                    }
                }
                handler.postDelayed(this, 4000)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        handler.post(runnable)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(runnable)
    }

    /**
     * Actualiza la UI con datos del SERVIDOR (API)
     */
    private fun actualizarUIConServidor(response: ServerResponse) {
        val bpm = response.vitals.bpm
        val spo2 = response.vitals.spo2

        txtBpmValue.text = if (bpm > 0) "$bpm" else "--"
        txtSpo2Value.text = if (spo2 > 0) "$spo2" else "--"

        val sdf = SimpleDateFormat("HH:mm:ss a", Locale.getDefault())
        txtLastUpdated.text = "Actualizado (Servidor): ${sdf.format(Date())}"

        if(response.alert.event == "fall") {
            mostrarAlertaCaida()
        }
    }

    /**
     * FUNCIÓN DE RESPALDO: Actualiza la UI con datos de BLUETOOTH
     * Parsea: {"type":"vitals","bpm":58,"spo2":96}
     */
    private suspend fun actualizarUIConBLE() {
        val rawBleData = BluetoothActivity.latestData

        withContext(Dispatchers.Main) {
            if (rawBleData.isNullOrEmpty()) {
                Log.w(TAG, "FALLO BLE: latestData está vacía o nula.")
                txtBpmValue.text = "--"
                txtSpo2Value.text = "--"
                txtLastUpdated.text = "Error: API y BLE fallaron"
                return@withContext
            }

            Log.d(TAG, "DATOS BLE CRUDOS RECIBIDOS: $rawBleData")

            // Parsea el JSON-like: {"type":"vitals","bpm":58,"spo2":96}
            val cleanedData = rawBleData
                .replace("\"", "")
                .replace("{", "")
                .replace("}", "")
                .trim()

            val dataMap = cleanedData.split(",").associate { item ->
                val parts = item.split(":", limit = 2)
                if (parts.size == 2) {
                    parts[0].trim().lowercase(Locale.ROOT) to parts[1].trim()
                } else { "" to "" }
            }.filterKeys { it.isNotEmpty() }

            Log.d(TAG, "MAPA DE DATOS BLE PARSEADO: $dataMap")

            // Comprueba que sea un mensaje de "vitals"
            if (dataMap["type"] == "vitals") {
                val bpm = dataMap["bpm"]?.toIntOrNull() ?: 0
                val spo2 = dataMap["spo2"]?.toIntOrNull() ?: 0

                txtBpmValue.text = if (bpm > 0) "$bpm" else "--"
                txtSpo2Value.text = if (spo2 > 0) "$spo2" else "--"

                val sdf = SimpleDateFormat("HH:mm:ss a", Locale.getDefault())
                txtLastUpdated.text = "Actualizado (BLE): ${sdf.format(Date())}"
                Log.i(TAG, "¡ÉXITO! Datos de BLE (Vitals) mostrados.")
            } else {
                // Si el último dato BLE fue de 'location', los signos vitales
                // quedan en 'desconocido' hasta que llegue un 'vitals'.
                Log.w(TAG, "Datos BLE recibidos no son 'vitals' (Tipo: ${dataMap["type"]}). Ignorando.")
                txtBpmValue.text = "--"
                txtSpo2Value.text = "--"
                txtLastUpdated.text = "BLE: Esperando Vitals..."
            }
        }
    }


    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) {
            onBackPressedDispatcher.onBackPressed()
            return true
        }
        return super.onOptionsItemSelected(item)
    }

    private fun mostrarAlertaCaida() {
        if (!isFinishing) {
            AlertDialog.Builder(this)
                .setTitle("🚨 ¡ALERTA DE CAÍDA!")
                .setMessage("Se ha detectado una posible caída (reportada por el servidor).")
                .setPositiveButton("Entendido") { dialog, _ ->
                    dialog.dismiss()
                }
                .setIcon(android.R.drawable.ic_dialog_alert)
                .show()
        }
    }
}