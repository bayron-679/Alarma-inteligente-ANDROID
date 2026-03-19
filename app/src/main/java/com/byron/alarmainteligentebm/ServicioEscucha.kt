package com.byron.alarmainteligentebm

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaPlayer
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import org.tensorflow.lite.support.audio.TensorAudio
import org.tensorflow.lite.task.audio.classifier.AudioClassifier
import java.util.Timer
import java.util.TimerTask

class ServicioEscucha : Service() {

    private val CHANNEL_ID = "CanalEscuchaActiva"
    private var mediaPlayer: MediaPlayer? = null
    private var clasificador: AudioClassifier? = null
    private var tensorAudio: TensorAudio? = null
    private var audioRecord: AudioRecord? = null
    private var temporizador: Timer? = null

    private var contadorDetecciones = 0
    private var volumenAlarma: Float = 1.0f // Se recibe del MainActivity

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // 1. Recibimos el volumen enviado por el SeekBar
        volumenAlarma = intent?.getFloatExtra("VOLUMEN_ALARMA", 1.0f) ?: 1.0f
        Log.d("Alarma", "Volumen recibido en Servicio: $volumenAlarma")

        crearCanalNotificacion()

        val notificacion = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Alarma Inteligente Activa")
            .setContentText("Escuchando...")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

        startForeground(1, notificacion)
        iniciarEscucha()

        return START_STICKY
    }

    @SuppressLint("DiscouragedApi")
    private fun iniciarEscucha() {
        try {
            clasificador = AudioClassifier.createFromFile(this, "soundclassifier_with_metadata.tflite")
            tensorAudio = clasificador?.createInputTensorAudio()
            audioRecord = clasificador?.createAudioRecord()
            audioRecord?.startRecording()

            Log.d("Alarma", "Iniciando análisis cada 500ms...")

            temporizador = Timer()
            temporizador?.scheduleAtFixedRate(object : TimerTask() {
                override fun run() {
                    clasificarAudio()
                }
            }, 1, 500) // Cambiado a 500ms para dar tiempo a la IA
        } catch (e: Exception) {
            Log.e("Alarma", "Error en IA: ${e.message}")
        }
    }

    private fun clasificarAudio() {
        tensorAudio?.load(audioRecord)
        val resultados = clasificador?.classify(tensorAudio)

        var alarmaDetectadaEnEsteCiclo = false

        resultados?.let { clasificaciones ->
            for (clasificacion in clasificaciones) {
                for (categoria in clasificacion.categories) {
                    // Log para ver qué está pasando
                    if (categoria.score > 0.15f) {
                        Log.d("DepuracionIA", "Etiqueta: '${categoria.label}' | Score: ${categoria.score}")
                    }

                    // FILTRO: Bajamos a 0.95f porque en tu log vimos que bajó a 0.97f
                    if (categoria.label == "1 Sonido alarma" && categoria.score > 0.99f) {
                        dispararAlarma()
                    }
                }
            }
        }

//        if (alarmaDetectadaEnEsteCiclo) {
//            contadorDetecciones++
//            Log.d("Alarma", "Coincidencia: $contadorDetecciones/3")
//
//            if (contadorDetecciones >= 1) {
//                // Si llegamos a 3, disparamos la alarma con el volumen del SeekBar
//                dispararAlarma()
//            }
//        } else {
//            if (contadorDetecciones > 0) {
//                Log.d("Alarma", "Sonido interrumpido (Pájaro o ruido). Reiniciando.")
//                contadorDetecciones = 0
//            }
//        }
    }

    private fun dispararAlarma() {
        // Si ya está sonando, no hacemos nada
        if (mediaPlayer?.isPlaying == true) return

        try {
            Log.w("Alarma", "¡CONFIRMADO! Disparando sonido al volumen: $volumenAlarma")

            mediaPlayer?.release() // Limpiamos por si acaso
            mediaPlayer = MediaPlayer().apply {
                val atributos = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()

                setAudioAttributes(atributos)

                val afd = resources.openRawResourceFd(R.raw.ringtoncaralarm)
                setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                afd.close()

                isLooping = true
                prepare()

                // AQUÍ APLICAMOS EL VOLUMEN DEL SEEKBAR
                setVolume(volumenAlarma, volumenAlarma)

                start()
            }
        } catch (e: Exception) {
            Log.e("Alarma", "Error al reproducir: ${e.message}")
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        temporizador?.cancel()
        audioRecord?.stop()
        clasificador?.close()
        mediaPlayer?.stop()
        mediaPlayer?.release()
        Log.d("Alarma", "Servicio destruido.")
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun crearCanalNotificacion() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val canal = NotificationChannel(CHANNEL_ID, "Escucha Activa", NotificationManager.IMPORTANCE_LOW)
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(canal)
        }
    }
}