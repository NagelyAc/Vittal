package com.example.vittal

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.MenuItem
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.core.app.ActivityCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.Marker
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.material.floatingactionbutton.FloatingActionButton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale // <-- Import que faltaba

class MapaActivity : AppCompatActivity(), OnMapReadyCallback {
    private lateinit var mMap: GoogleMap
    private lateinit var fusedLocation: FusedLocationProviderClient
    private lateinit var toolbar: Toolbar
    private lateinit var btnUbicar: FloatingActionButton
    private lateinit var btnRuta: FloatingActionButton

    private var pulseraMarker: Marker? = null

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var runnable: Runnable

    private val TAG = "MapaActivity_DEBUG"

    // --- Definición de una clase de datos sencilla para manejar la ubicación
    // (Movida a ApiClient.kt, pero la dejamos aquí por si acaso, aunque
    //  es mejor usar la de ApiClient.kt, como hacemos ahora)
    // data class LocationData(val lat: Double, val lon: Double, val name: String?)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_mapa)

        toolbar = findViewById(R.id.toolbar_mapa)
        setSupportActionBar(toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        fusedLocation = LocationServices.getFusedLocationProviderClient(this)

        btnUbicar = findViewById(R.id.btnUbicar)
        btnRuta = findViewById(R.id.btnRuta)

        val mapFragment = supportFragmentManager.findFragmentById(R.id.map) as SupportMapFragment
        mapFragment.getMapAsync(this)

        btnUbicar.setOnClickListener { centrarEnMovil() }
        btnRuta.setOnClickListener { crearRutaHaciaPulsera() }

        runnable = object : Runnable {
            override fun run() {
                CoroutineScope(Dispatchers.IO).launch {
                    Log.d(TAG, "--- Buscando datos del SERVIDOR ---")

                    // 1. INTENTAR CONEXIÓN POR API (Método principal: Wi-Fi)
                    val response = ApiClient.fetchLatestData() // Devuelve ServerResponse?

                    withContext(Dispatchers.Main) {
                        // --- ¡¡LÓGICA CORREGIDA!! ---
                        // Ya no usamos 'as? Map', usamos el objeto 'response' directamente
                        if (response != null) {
                            // Éxito de la API
                            Log.i(TAG, "¡ÉXITO! Datos del servidor: ${response.location}")
                            actualizarMarcadorPulsera(response.location, "API (Servidor)")

                        } else {
                            // FALLO DE API, RECURRIR A BLE (Método secundario)
                            Log.e(TAG, "Error: No se pudo conectar al servidor. Intentando con datos BLE.")
                            updateMarkerWithBleData()
                        }
                    }
                }

                handler.postDelayed(this, 4000)
            }
        }
    }

    override fun onMapReady(googleMap: GoogleMap) {
        mMap = googleMap

        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
            != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.ACCESS_FINE_LOCATION), 1)
            return
        }

        mMap.isMyLocationEnabled = true
        centrarEnMovil()
    }

    override fun onResume() {
        super.onResume()
        handler.post(runnable)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(runnable)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) {
            onBackPressedDispatcher.onBackPressed()
            return true
        }
        return super.onOptionsItemSelected(item)
    }

    /**
     * Intenta actualizar el marcador usando datos recibidos por Bluetooth.
     * El parser limpia las comillas y busca 'lat' y 'lon' en el formato:
     * "type":"location","lat":-16.430671,"lon":-71.518723}
     */
    private suspend fun updateMarkerWithBleData() {
        val rawBleData = BluetoothActivity.latestData

        withContext(Dispatchers.Main) {
            if (rawBleData.isNullOrEmpty()) {
                Log.w(TAG, "FALLO BLE: latestData está vacía o nula.")
                pulseraMarker?.remove()
                pulseraMarker = null
                return@withContext
            }

            Log.d(TAG, "DATOS BLE CRUDOS RECIBIDOS: $rawBleData")

            // --- NUEVO PARSEO PARA EL FORMATO JSON-LIKE ---
            val cleanedData = rawBleData
                .replace("\"", "")
                .replace("{", "")
                .replace("}", "")
                .trim()

            val dataMap = cleanedData.split(",").associate { item ->
                val parts = item.split(":", limit = 2)
                if (parts.size == 2) {
                    parts[0].trim().lowercase(Locale.ROOT) to parts[1].trim()
                } else {
                    "" to ""
                }
            }.filterKeys { it.isNotEmpty() }

            Log.d(TAG, "MAPA DE DATOS BLE PARSEADO: $dataMap")

            // 3. Busca coordenadas (usamos 'lat' y 'lon' en minúsculas)
            val lat = dataMap["lat"]?.toDoubleOrNull() ?: 0.0
            val lon = dataMap["lon"]?.toDoubleOrNull() ?: 0.0

            if (lat != 0.0 && lon != 0.0) {
                // Creamos un objeto LocationData temporal
                val locationData = LocationData(lat, lon, null)
                actualizarMarcadorPulsera(locationData, "BLE (Directo)")
            } else {
                Log.w(TAG, "Los datos BLE no contienen 'lat'/'lon' válidos.")
                pulseraMarker?.remove()
                pulseraMarker = null
            }
        }
    }

    // Esta función ahora recibe el objeto LocationData
    private fun actualizarMarcadorPulsera(locationData: LocationData, source: String) {
        val lat = locationData.lat
        val lon = locationData.lon
        val name = "⌚ Pulsera Vittal"

        Log.i(TAG, "Actualizando marcador: Lat: $lat, Lon: $lon. Fuente: $source")

        if (lat != 0.0 && lon != 0.0) {
            val posPulsera = LatLng(lat, lon)

            if (pulseraMarker == null) {
                pulseraMarker = mMap.addMarker(
                    MarkerOptions().position(posPulsera).title(name)
                        .snippet("Fuente: $source")
                        .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED))
                )
            } else {
                pulseraMarker?.position = posPulsera
                pulseraMarker?.title = name
                pulseraMarker?.snippet = "Fuente: $source"
            }
            // No centramos la cámara automáticamente, dejamos que el usuario lo haga
            // mMap.animateCamera(CameraUpdateFactory.newLatLngZoom(posPulsera, 15f))
        } else {
            Log.w(TAG, "Coordenadas recibidas ($source) son (0.0, 0.0), no se dibuja el pin.")
        }
    }

    private fun centrarEnMovil() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
            != PackageManager.PERMISSION_GRANTED) {
            return
        }

        fusedLocation.lastLocation.addOnSuccessListener { location: Location? ->
            location?.let {
                val posMovil = LatLng(it.latitude, it.longitude)
                // Centramos en el marcador de la pulsera si existe, si no, en el móvil
                mMap.animateCamera(CameraUpdateFactory.newLatLngZoom(pulseraMarker?.position ?: posMovil, 15f))
            }
        }
    }

    private fun crearRutaHaciaPulsera() {
        Log.d(TAG, "Botón 'Crear Ruta' presionado.")

        if (pulseraMarker == null) {
            Toast.makeText(this, "Aún no se recibe la ubicación de la pulsera", Toast.LENGTH_SHORT).show()
            return
        }
        val posPulsera = pulseraMarker!!.position

        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            return
        }

        fusedLocation.lastLocation.addOnSuccessListener { location: Location? ->
            if (location == null) {
                Toast.makeText(this, "No se pudo obtener la ubicación del móvil", Toast.LENGTH_SHORT).show()
                return@addOnSuccessListener
            }

            val gmmIntentUri = Uri.parse("google.navigation:q=${posPulsera.latitude},${posPulsera.longitude}")
            val mapIntent = Intent(Intent.ACTION_VIEW, gmmIntentUri)
            mapIntent.setPackage("com.google.android.apps.maps")

            if (mapIntent.resolveActivity(packageManager) != null) {
                startActivity(mapIntent)
            } else {
                Toast.makeText(this, "Google Maps no está instalado", Toast.LENGTH_SHORT).show()
            }
        }
    }
}