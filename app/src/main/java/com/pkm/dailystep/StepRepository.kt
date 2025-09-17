package com.pkm.dailystep

import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

object StepRepository {

    // _steps bersifat private agar hanya bisa diubah dari dalam repository ini.
    private val _steps = MutableStateFlow(0)

    // steps diekspos sebagai StateFlow yang tidak bisa diubah (read-only) ke luar.
    val steps: StateFlow<Int> = _steps

    fun updateSteps(newSteps: Int) {
        Log.d("StepRepoDebug", "UpdateSteps terpanggil, tambah $newSteps")
        _steps.value += newSteps
    }

}