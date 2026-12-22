package com.example.player

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.example.domain.model.AudioOutputType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Zero-permission Audio Output Route detector using Android's AudioManager.AudioDeviceCallback.
 * Automatically identifies Speaker, Wired Headphones / USB-C DAC, Bluetooth Audio, or Car Audio
 * so Mangina can seamlessly switch saved Equalizer & Bass Boost profiles per device.
 */
class AudioDeviceProfileMonitor(
    context: Context,
    private val onOutputChanged: (AudioOutputType) -> Unit = {}
) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val _currentOutput = MutableStateFlow(detectCurrentOutput())
    val currentOutput: StateFlow<AudioOutputType> = _currentOutput.asStateFlow()

    private val callback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            refreshOutput()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            refreshOutput()
        }
    }

    private var registered = false

    fun start() {
        if (registered) return
        runCatching {
            audioManager?.registerAudioDeviceCallback(callback, Handler(Looper.getMainLooper()))
            registered = true
            refreshOutput()
        }
    }

    fun stop() {
        if (!registered) return
        runCatching {
            audioManager?.unregisterAudioDeviceCallback(callback)
        }
        registered = false
    }

    fun refreshOutput(): AudioOutputType {
        val detected = detectCurrentOutput()
        if (detected != _currentOutput.value) {
            _currentOutput.value = detected
            onOutputChanged(detected)
        }
        return detected
    }

    private fun detectCurrentOutput(): AudioOutputType {
        val mgr = audioManager ?: return AudioOutputType.SPEAKER
        val devices = runCatching { mgr.getDevices(AudioManager.GET_DEVICES_OUTPUTS) }.getOrNull()
            ?: return AudioOutputType.SPEAKER

        var hasBluetooth = false
        var hasWired = false
        var hasCar = false

        for (d in devices) {
            val productName = d.productName?.toString()?.lowercase().orEmpty()
            if (productName.contains("car") || productName.contains("auto") || productName.contains("toyota") ||
                productName.contains("honda") || productName.contains("hyundai") || productName.contains("kia") ||
                productName.contains("mazda") || productName.contains("skoda") || productName.contains("bmw") ||
                productName.contains("mercedes") || productName.contains("android auto")
            ) {
                hasCar = true
            }
            when (d.type) {
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> hasBluetooth = true
                AudioDeviceInfo.TYPE_WIRED_HEADSET,
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                AudioDeviceInfo.TYPE_USB_HEADSET,
                AudioDeviceInfo.TYPE_USB_DEVICE -> hasWired = true
                else -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                        (d.type == AudioDeviceInfo.TYPE_BLE_HEADSET || d.type == AudioDeviceInfo.TYPE_BLE_SPEAKER)
                    ) {
                        hasBluetooth = true
                    }
                }
            }
        }

        return when {
            hasCar -> AudioOutputType.CAR
            hasBluetooth -> AudioOutputType.BLUETOOTH
            hasWired -> AudioOutputType.WIRED
            else -> AudioOutputType.SPEAKER
        }
    }
}