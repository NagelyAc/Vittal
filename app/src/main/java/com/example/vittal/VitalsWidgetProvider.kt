package com.example.vittal


import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.util.Log
import android.widget.RemoteViews
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// 1. AppWidgetProvider es el 'receptor' de eventos del widget
class VitalsWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        // Ejecutar la actualización en un Scope separado para tareas asíncronas
        CoroutineScope(Dispatchers.IO).launch {
            for (appWidgetId in appWidgetIds) {
                updateAppWidget(context, appWidgetManager, appWidgetId)
            }
        }
    }
}

// 2. Función de actualización del contenido (ejecutada en Coroutine/Background)
private suspend fun updateAppWidget(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetId: Int
) {
    val views = RemoteViews(context.packageName, R.layout.widget_vitals)

    // --- LÓGICA DE OBTENCIÓN DE DATOS (REUTILIZADA DE SignosVitalesActivity) ---
    var bpmText = "--"
    var spo2Text = "--%"
    var updateSource = "Error: Sin datos"
    val sdf = SimpleDateFormat("HH:mm:ss a", Locale.getDefault())

    val response = ApiClient.fetchLatestData() // Intenta con la API

    if (response != null) {
        // Éxito con API
        val bpm = response.vitals.bpm
        val spo2 = response.vitals.spo2
        bpmText = if (bpm > 0) "BPM: $bpm" else "BPM: --"
        spo2Text = if (spo2 > 0) "SpO2: $spo2%" else "SpO2: --%"
        updateSource = "Servidor: ${sdf.format(Date())}"

    } else {
        // Fallo con API, intenta con datos BLE (Respaldo)
        val rawBleData = BluetoothActivity.latestData

        if (!rawBleData.isNullOrEmpty()) {
            val dataMap = parseBleData(rawBleData) // Reutiliza el parser
            if (dataMap["type"] == "vitals") {
                val bpm = dataMap["bpm"]?.toIntOrNull() ?: 0
                val spo2 = dataMap["spo2"]?.toIntOrNull() ?: 0
                bpmText = if (bpm > 0) "BPM: $bpm" else "BPM: --"
                spo2Text = if (spo2 > 0) "SpO2: $spo2%" else "SpO2: --%"
                updateSource = "BLE: ${sdf.format(Date())}"
            } else {
                updateSource = "BLE: Sin Vitals"
            }
        }
    }

    // 3. Aplicar los datos a la interfaz remota
    views.setTextViewText(R.id.text_bpm, bpmText)
    views.setTextViewText(R.id.text_spo2, spo2Text)
    views.setTextViewText(R.id.text_last_updated, updateSource)

    // 4. Configurar el PendingIntent para el botón "SOS"
    // Al hacer clic, se abre la EmergenciaActivity
    val intentEmergencia = Intent(context, EmergenciaActivity::class.java)
    val pendingIntent: PendingIntent = PendingIntent.getActivity(
        context,
        0,
        intentEmergencia,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    views.setOnClickPendingIntent(R.id.button_emergency, pendingIntent)

    // 5. Publicar la actualización
    appWidgetManager.updateAppWidget(appWidgetId, views)
}

// 6. Función de utilidad (parser, copiada de SignosVitalesActivity)
private fun parseBleData(rawBleData: String): Map<String, String> {
    val cleanedData = rawBleData
        .replace("\"", "")
        .replace("{", "")
        .replace("}", "")
        .trim()

    return cleanedData.split(",").associate { item ->
        val parts = item.split(":", limit = 2)
        if (parts.size == 2) {
            parts[0].trim().lowercase(Locale.ROOT) to parts[1].trim()
        } else { "" to "" }
    }.filterKeys { it.isNotEmpty() }
}