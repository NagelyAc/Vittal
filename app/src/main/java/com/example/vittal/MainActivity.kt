package com.example.vittal

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.example.vittal.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnBluetooth.setOnClickListener {
            startActivity(Intent(this, BluetoothActivity::class.java))
        }

        binding.btnSignos.setOnClickListener {
            startActivity(Intent(this, SignosVitalesActivity::class.java))
        }

        binding.btnMapa.setOnClickListener {
            startActivity(Intent(this, MapaActivity::class.java))
        }

        binding.btnEmergencia.setOnClickListener {
            startActivity(Intent(this, EmergenciaActivity::class.java))
        }

        binding.btnConfigWifi.setOnClickListener {
            startActivity(Intent(this, ConfigWifiActivity::class.java))
        }

        binding.btnAnimatedVisibility.setOnClickListener {
            startActivity(Intent(this, AnimatedVisibilityActivity::class.java))
        }
    }
}