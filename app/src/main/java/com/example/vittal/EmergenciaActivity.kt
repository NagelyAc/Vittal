package com.example.vittal

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.MenuItem
import android.widget.Button
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.core.app.ActivityCompat

class EmergenciaActivity : AppCompatActivity() {

    private var vibrator: Vibrator? = null
    private var ringtone: Ringtone? = null
    private var alertdialog: AlertDialog? = null
    private lateinit var toolbar: Toolbar

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_emergencia)

        toolbar = findViewById(R.id.toolbar_emergencia)
        setSupportActionBar(toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        val btnEmergencia = findViewById<Button>(R.id.btnLlamarEmer)
        btnEmergencia.setOnClickListener {
            iniciarAlerta()
            hacerLlamada()
        }
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) {
            onBackPressedDispatcher.onBackPressed()
            return true
        }
        return super.onOptionsItemSelected(item)
    }

    private fun iniciarAlerta() {
        try {
            vibrator = getSystemService(Vibrator::class.java)
            val pattern = longArrayOf(1000, 1500, 1000, 1500)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createWaveform(pattern, 0))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(pattern, 0)
            }

            val alarmUri: Uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ringtone = RingtoneManager.getRingtone(applicationContext, alarmUri)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                ringtone?.isLooping = true
            }
            ringtone?.play()

            alertdialog = AlertDialog.Builder(this)
                .setTitle("🚨 ¡ALERTA DE EMERGENCIA ENVIADA! 🚨")
                .setMessage("La pulsera ha enviado una alerta.\nLa alarma sonará hasta que confirmes.")
                .setCancelable(false)
                .setPositiveButton("ACUDIR A EMERGENCIA") { dialog, _ ->
                    detenerAlerta()
                    dialog.dismiss()
                }
                .setIcon(android.R.drawable.ic_dialog_alert)
                .show()

        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun detenerAlerta() {
        vibrator?.cancel()
        ringtone?.stop()
        vibrator = null
        ringtone = null
    }

    private fun hacerLlamada() {
        val intentLlamada = Intent(Intent.ACTION_CALL)
        intentLlamada.data = Uri.parse("tel:999999999") // ¡RECUERDA CAMBIAR ESTE NÚMERO!

        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED) {
            startActivity(intentLlamada)
        }
    }

    override fun onStop() {
        super.onStop()
        if (ringtone != null || vibrator != null) {
            detenerAlerta()
        }
        alertdialog?.dismiss()
    }
}