package com.pkm.dailystep

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.StepsRecord
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.pkm.dailystep.databinding.ActivityMainBinding
import com.pkm.dailystep.pedometer.StepCounterService
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val DAILY_GOAL_STEPS = 6000
    private val mainViewModel: MainViewModel by viewModels()

    // Health Connect client
    private val healthConnectManager by lazy { HealthConnectManager(this) }

    // Launcher untuk izin Health Connect
    private val requestPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                mainViewModel.loadSteps()
            } else {
                Toast.makeText(this, "Izin dibutuhkan untuk membaca langkah", Toast.LENGTH_SHORT).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        if (isHealthConnectAvailable()) {
            // Gunakan Health Connect
            requestHealthConnectPermission()
        } else {
            // Fallback ke sensor
            requestSensorPermissionAndStartService()
        }

        observeStepCount()
    }

    /**
     * Cek apakah Health Connect tersedia di device
     */
    private fun isHealthConnectAvailable(): Boolean {
        return try {
            packageManager.getPackageInfo("com.google.android.apps.healthdata", 0)
            true
        } catch (e: PackageManager.NameNotFoundException) {
            false
        }
    }

    /**
     * Request izin Health Connect
     */
    private fun requestHealthConnectPermission() {
        val permissions = setOf(
            HealthPermission.getReadPermission(StepsRecord::class)
        )

        lifecycleScope.launch {
            val healthConnectClient = healthConnectManager.getClient()
            val granted = healthConnectClient.permissionController.getGrantedPermissions()

            if (granted.containsAll(permissions)) {
                mainViewModel.loadSteps()
            } else {
                // pake ActivityResultContract baru
                requestPermissionLauncher.launch(permissions as Intent)
            }
        }
    }



    /**
     * Request izin sensor & start service
     */
    private fun requestSensorPermissionAndStartService() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACTIVITY_RECOGNITION)
                != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf(Manifest.permission.ACTIVITY_RECOGNITION), 1)
            } else {
                startStepService()
            }
        } else {
            startStepService()
        }
    }

    private fun startStepService() {
        val serviceIntent = Intent(this, StepCounterService::class.java)
        startForegroundService(serviceIntent)
    }

    /**
     * Observasi data langkah (gabungan HC atau sensor)
     */
    private fun observeStepCount() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                // Health Connect
                launch {
                    mainViewModel.currentSteps.collect { updateUI(it) }
                }
                // Sensor fallback
                launch {
                    StepRepository.steps.collect { updateUI(it) }
                }
            }
        }
    }


    private fun updateUI(stepsTaken: Int) {
        val stepsRemaining = (DAILY_GOAL_STEPS - stepsTaken).coerceAtLeast(0)
        Log.d("StepUIDebug", "🖥 stepsTaken=$stepsTaken | stepsRemaining=$stepsRemaining")

        binding.tvStepRemaining.text = stepsRemaining.toString()

        val progressPercentage = (stepsTaken.toFloat() / DAILY_GOAL_STEPS) * 100
        binding.piCircularProgress.progress = progressPercentage.toInt()
    }
}
