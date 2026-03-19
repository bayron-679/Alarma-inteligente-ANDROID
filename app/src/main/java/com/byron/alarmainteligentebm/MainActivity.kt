package com.byron.alarmainteligentebm

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.SeekBar
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private val CODIGO_PERMISOS = 100
    private var servicioActivo = false

    @SuppressLint("MissingInflatedId")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        pedirPermisos()

        // 1. Buscamos SOLO los elementos que están en tu XML
        val btnToggle = findViewById<Button>(R.id.btnToggleServicio)
        val barraVolumen = findViewById<SeekBar>(R.id.barraVolumen)

        // 2. Lógica del Botón Toggle (Encender/Apagar)
        btnToggle.setOnClickListener {
            val intentServicio = Intent(this, ServicioEscucha::class.java)

            if (!servicioActivo) {
                // LEER VOLUMEN: Obtenemos el valor de la barra antes de iniciar
                val volumen = barraVolumen.progress / 100f
                intentServicio.putExtra("VOLUMEN_ALARMA", volumen)

                ContextCompat.startForegroundService(this, intentServicio)

                btnToggle.text = "Detener Alarma Inteligente"
                servicioActivo = true
                Toast.makeText(this, "Escucha iniciada al ${barraVolumen.progress}%", Toast.LENGTH_SHORT).show()
            } else {
                // DETENER: Apagamos el servicio
                stopService(intentServicio)
                btnToggle.text = "Iniciar Alarma Inteligente"
                servicioActivo = false
                Toast.makeText(this, "Servicio detenido", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun pedirPermisos() {
        val permisosNecesarios = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permisosNecesarios.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        val permisosFaltantes = permisosNecesarios.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (permisosFaltantes.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, permisosFaltantes.toTypedArray(), CODIGO_PERMISOS)
        }
    }
}