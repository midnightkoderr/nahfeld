package com.nahfeld.automation

import android.content.Context
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Runs a [Action.direct] action. Android may ignore an app that is no longer visible, so call this
 * before anything else is opened.
 *
 * @return false if it did not work
 */
suspend fun Action.perform(context: Context): Boolean = try {
    when (this) {
        Action.ToggleTorch -> toggleTorch(context.getSystemService(CameraManager::class.java))
        is Action.SetVolume -> {
            val audio = context.getSystemService(AudioManager::class.java)
            val volume = (audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC) * percent / 100f).roundToInt()
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, volume, AudioManager.FLAG_SHOW_UI)
            true
        }
        else -> false
    }
} catch (_: CameraAccessException) {
    false
} catch (_: IllegalArgumentException) {
    false
} catch (_: SecurityException) {
    false
}

/** The torch needs no permission. It goes out if Android ends the app. */
private suspend fun toggleTorch(cameras: CameraManager): Boolean {
    val id = cameras.cameraIdList.firstOrNull {
        cameras.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
    } ?: return false
    // Registering reports the current state at once.
    val on = CompletableDeferred<Boolean>()
    val callback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId == id) on.complete(enabled)
        }
    }
    cameras.registerTorchCallback(callback, Handler(Looper.getMainLooper()))
    val wasOn = try {
        // Nothing is reported while another app uses the camera.
        withTimeoutOrNull(1.seconds) { on.await() }
    } finally {
        cameras.unregisterTorchCallback(callback)
    } ?: return false
    cameras.setTorchMode(id, !wasOn)
    return true
}
