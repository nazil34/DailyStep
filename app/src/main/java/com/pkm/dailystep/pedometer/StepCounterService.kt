package com.pkm.dailystep.pedometer

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.edit
import com.pkm.dailystep.MainActivity
import com.pkm.dailystep.R
import com.pkm.dailystep.StepRepository
import kotlin.math.roundToInt

class StepCounterService : Service(), SensorEventListener {

    private lateinit var sensorManager: SensorManager
    private var stepCounterSensor: Sensor? = null
    private var previousTotalSteps = 0f

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "onCreate: Service sedang dibuat.")
        sensorManager = getSystemService(SENSOR_SERVICE) as SensorManager
        stepCounterSensor = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)

        if (stepCounterSensor == null) {
            Log.e(TAG, "onCreate: GAGAL, Sensor Step Counter tidak ditemukan!")
            stopSelf()
        } else {
            Log.d(TAG, "onCreate: Sensor ditemukan. Mencoba mendaftarkan listener...")
            // [PERUBAHAN] Pindahkan pendaftaran listener ke onCreate
            val isListenerRegistered = sensorManager.registerListener(this, stepCounterSensor, SensorManager.SENSOR_DELAY_UI)
            if (isListenerRegistered) {
                Log.d(TAG, "onCreate: Sensor Listener BERHASIL terdaftar.")
            } else {
                Log.e(TAG, "onCreate: Sensor Listener GAGAL terdaftar.")
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.d(TAG, "onStartCommand: Service dimulai.")
        createNotificationChannel()

        try {
            startForeground(NOTIFICATION_ID, createNotification())
            Log.d(TAG, "onStartCommand: startForeground SUKSES.")
        } catch (e: Exception) {
            Log.e(TAG, "onStartCommand: GAGAL menjalankan startForeground!", e)
        }

        previousTotalSteps = getSharedPreferences("step_prefs", Context.MODE_PRIVATE)
            .getFloat("previous_steps", 0f)
        Log.d(TAG, "onStartCommand: Memuat previousTotalSteps = $previousTotalSteps")

        // [PERUBAHAN] Pendaftaran listener sudah dipindahkan ke onCreate

        return START_STICKY
    }

    override fun onSensorChanged(event: SensorEvent?) {
        event?.let {
            if (it.sensor.type == Sensor.TYPE_STEP_COUNTER) {
                val newTotalSteps = it.values[0]

                Log.d(TAG, "📥 Sensor update: newTotalSteps = $newTotalSteps | baseline = $previousTotalSteps")

                // kalau sensor reset (misal restart HP) → baseline ikut direset
                if (previousTotalSteps == 0f || newTotalSteps < previousTotalSteps) {
                    previousTotalSteps = newTotalSteps
                    saveBaselineSteps(previousTotalSteps)
                    Log.d(TAG, "🔄 Baseline direset: previousTotalSteps = $previousTotalSteps")
                }

                val delta = (newTotalSteps - previousTotalSteps).roundToInt()
                Log.d(TAG, "➗ Delta langkah dihitung: ($newTotalSteps - $previousTotalSteps) = $delta")

                if (delta >= 0) {
                    StepRepository.updateSteps(delta)
                    Log.d(TAG, "✅ StepRepository.updateSteps($delta) dipanggil")
                }
            }
        }
    }


    private fun saveBaselineSteps(steps: Float) {
        getSharedPreferences("step_prefs", Context.MODE_PRIVATE).edit {
            putFloat("previous_steps", steps)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Step Counter",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun createNotification(): android.app.Notification {
        val intent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE)

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Daily Step Aktif")
            .setContentText("Menghitung langkah harian Anda...")
            .setSmallIcon(R.drawable.ic_steps_total)
            .setContentIntent(pendingIntent)
            .build()
    }

    override fun onDestroy() {
        super.onDestroy()
        Log.w(TAG, "onDestroy: Service dihancurkan!")
        sensorManager.unregisterListener(this)
    }

    override fun onBind(intent: Intent?): IBinder? = null
    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    companion object {
        private const val TAG = "StepServiceDebug"
        const val NOTIFICATION_ID = 1
        const val CHANNEL_ID = "StepCounterChannel"
    }
}