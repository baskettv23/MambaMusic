package com.mambamusic.app.ui

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.mambamusic.app.data.UpdateInfo
import com.mambamusic.app.data.Updater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

sealed class UpdateStatus {
    data object Idle : UpdateStatus()
    data object Checking : UpdateStatus()
    data object UpToDate : UpdateStatus()
    data object Error : UpdateStatus()
    data class Available(val info: UpdateInfo) : UpdateStatus()
    data class Downloading(val info: UpdateInfo, val progress: Float) : UpdateStatus()
    data class Ready(val info: UpdateInfo, val file: File) : UpdateStatus()
}

/** Estado de las actualizaciones, compartido entre Ajustes y el aviso al abrir. */
object UpdateUi {
    var status by mutableStateOf<UpdateStatus>(UpdateStatus.Idle)
    var showPrompt by mutableStateOf(false)
    private var checkedOnOpen = false

    suspend fun check(silent: Boolean = false) {
        if (status is UpdateStatus.Checking || status is UpdateStatus.Downloading) return
        if (!silent) status = UpdateStatus.Checking
        val result = withContext(Dispatchers.IO) { runCatching { Updater.check() } }
        status = when {
            result.isFailure -> if (silent) UpdateStatus.Idle else UpdateStatus.Error
            result.getOrNull() == null -> if (silent) UpdateStatus.Idle else UpdateStatus.UpToDate
            else -> UpdateStatus.Available(result.getOrNull()!!)
        }
    }

    suspend fun checkOnOpen() {
        if (checkedOnOpen) return
        checkedOnOpen = true
        check(silent = true)
        if (status is UpdateStatus.Available) showPrompt = true
    }

    suspend fun downloadAndInstall(context: Context, info: UpdateInfo) {
        val current = status
        if (current is UpdateStatus.Ready && current.info == info) {
            install(context, current.file)
            return
        }
        status = UpdateStatus.Downloading(info, 0f)
        val result = withContext(Dispatchers.IO) {
            runCatching {
                Updater.download(context, info) { p ->
                    status = UpdateStatus.Downloading(info, p)
                }
            }
        }
        val file = result.getOrNull()
        if (file == null) {
            status = UpdateStatus.Error
            return
        }
        status = UpdateStatus.Ready(info, file)
        install(context, file)
    }

    private fun install(context: Context, file: File) {
        if (Updater.canInstall(context)) Updater.install(context, file)
        else Updater.openInstallPermission(context)
    }
}
