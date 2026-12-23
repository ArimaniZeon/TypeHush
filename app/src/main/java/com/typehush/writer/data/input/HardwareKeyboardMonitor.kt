package com.typehush.writer.data.input

import android.content.Context
import android.content.res.Configuration
import android.hardware.input.InputManager
import android.os.Handler
import android.os.Looper
import android.view.InputDevice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Monitors external Bluetooth / USB physical keyboards in real time via Android's InputManager
 * and Configuration, emitting live connection state without requiring Activity restarts.
 */
class HardwareKeyboardMonitor(
    private val context: Context
) : InputManager.InputDeviceListener {

    private val inputManager = context.getSystemService(Context.INPUT_SERVICE) as? InputManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _isConnected = MutableStateFlow(detectHardwareKeyboard(context.resources.configuration))
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    fun start() {
        refresh()
        inputManager?.registerInputDeviceListener(this, mainHandler)
    }

    fun stop() {
        inputManager?.unregisterInputDeviceListener(this)
    }

    fun onConfigurationChanged(newConfig: Configuration) {
        _isConnected.value = detectHardwareKeyboard(newConfig)
    }

    fun refresh() {
        _isConnected.value = detectHardwareKeyboard(context.resources.configuration)
    }

    override fun onInputDeviceAdded(deviceId: Int) = refresh()
    override fun onInputDeviceRemoved(deviceId: Int) = refresh()
    override fun onInputDeviceChanged(deviceId: Int) = refresh()

    private fun detectHardwareKeyboard(config: Configuration): Boolean {
        val configHasHardKeyboard = config.keyboard != Configuration.KEYBOARD_NOKEYS &&
            config.hardKeyboardHidden == Configuration.HARDKEYBOARDHIDDEN_NO
        if (configHasHardKeyboard) return true

        val mgr = inputManager ?: return false
        return mgr.inputDeviceIds.any { id ->
            val device = mgr.getInputDevice(id) ?: return@any false
            isPhysicalAlphabeticKeyboard(device)
        }
    }

    private fun isPhysicalAlphabeticKeyboard(device: InputDevice): Boolean {
        if (device.isVirtual) return false
        if (device.keyboardType != InputDevice.KEYBOARD_TYPE_ALPHABETIC) return false
        val sources = device.sources
        val hasKeyboardSource = (sources and InputDevice.SOURCE_KEYBOARD) == InputDevice.SOURCE_KEYBOARD
        return hasKeyboardSource
    }
}
