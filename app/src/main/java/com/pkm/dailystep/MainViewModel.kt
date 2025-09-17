package com.pkm.dailystep

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class MainViewModel(application: Application): AndroidViewModel(application) {
    private val healthConnectManager = HealthConnectManager(application)
    private val _currentSteps = MutableStateFlow(0)
    val currentSteps: StateFlow<Int> = _currentSteps

    fun loadSteps() {
        viewModelScope.launch {
            try {
                val steps = healthConnectManager.readTodaySteps()
                _currentSteps.value = steps.toInt()
            } catch (e: Exception) {
                Log.e("HealthConnect", "Gagal baca langkah", e)
            }
        }
    }
}
