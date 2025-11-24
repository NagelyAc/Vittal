package com.example.vittal

import io.ktor.client.*
import io.ktor.client.engine.android.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.json.JSONObject
import io.ktor.client.call.body // Import para .body()

// --- 1. Definir las estructuras de datos que esperamos del servidor ---
@Serializable
data class VitalsData(
    val bpm: Int = 0,
    val spo2: Int = 0,
    val timestamp: String? = null
)

@Serializable
data class LocationData(
    val lat: Double = 0.0,
    val lon: Double = 0.0,
    val timestamp: String? = null
)

@Serializable
data class AlertData(
    val event: String? = null,
    val timestamp: String? = null
)

@Serializable
data class ServerResponse(
    val vitals: VitalsData,
    val location: LocationData,
    val alert: AlertData
)

// --- 2. Crear el cliente que se conecta al servidor ---

object ApiClient {

    // La URL de tu servidor Node.js
    private const val BASE_URL = "http://192.99.154.157:3000"

    // Configurar el cliente Ktor
    private val client = HttpClient(Android) {
        install(ContentNegotiation) {
            json(Json {
                prettyPrint = true
                isLenient = true
                ignoreUnknownKeys = true // Ignora campos que no necesitamos
            })
        }
    }

    // --- 3. Función para OBTENER los datos ---

    suspend fun fetchLatestData(): ServerResponse? {
        return try {
            // Llama a la URL: http://192.99.154.157:3000/obtener_datos
            val response: ServerResponse = client.get("$BASE_URL/obtener_datos").body()
            response
        } catch (e: Exception) {
            // Si el servidor está caído o no hay internet
            e.printStackTrace()
            null
        }
    }
}