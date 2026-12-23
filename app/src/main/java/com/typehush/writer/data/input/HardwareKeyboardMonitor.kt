package com.typehush.writer.data.input

import android.content.Context
import android.content.res.Configuration
import android.hardware.input.InputManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.InputDevice
import android.view.KeyEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class HardwareKeyboardStatus(
    val isConnected: Boolean = false,
    val detectedDeviceName: String? = null
)

/**
 * Monitors external Bluetooth / USB physical keyboards in real time via Android's InputManager,
 * Configuration, and actual incoming hardware KeyEvents (supporting foldable Bluetooth keyboards
 * with built-in touchpads that may report non-standard keyboardType flags).
 */
class HardwareKeyboardMonitor(
    private val context: Context
) : InputManager.InputDeviceListener {

    private val inputManager = context.getSystemService(Context.INPUT_SERVICE) as? InputManager
    private val mainHandler = Handler(Looper.getMainLooper())

    // Latched device ID when a real non-virtual physical keyboard KeyEvent is observed
    private var latchedKeyboardDeviceId: Int? = null
    private var latchedKeyboardName: String? = null

    private val _status = MutableStateFlow(detectStatus(context.resources.configuration))
    val status: StateFlow<HardwareKeyboardStatus> = _status.asStateFlow()

    val isConnected: Boolean
        get() = _status.value.isConnected

    fun start() {
        refresh()
        inputManager?.registerInputDeviceListener(this, mainHandler)
    }

    fun stop() {
        inputManager?.unregisterInputDeviceListener(this)
    }

    fun onConfigurationChanged(newConfig: Configuration) {
        _status.value = detectStatus(newConfig)
    }

    fun refresh() {
        _status.value = detectStatus(context.resources.configuration)
    }

    /**
     * Called from Activity.dispatchKeyEvent so even exotic Bluetooth HID keyboards that
     * misreport InputDevice.keyboardType are immediately recognized on the first keypress.
     */
    fun notifyHardwareKeyEvent(event: KeyEvent) {
        if (event.deviceId <= 0) return
        val device = event.device ?: return
        if (device.isVirtual) return
        val isKeyboardSource = (event.source and InputDevice.SOURCE_KEYBOARD) == InputDevice.SOURCE_KEYBOARD
        if (!isKeyboardSource) return

        // Ignore device hardware volume/power/back buttons
        if (isSystemButtonOnly(event.keyCode)) return

        latchedKeyboardDeviceId = event.deviceId
        latchedKeyboardName = device.name?.takeIf { it.isNotBlank() } ?: "外接藍牙鍵盤"
        if (!_status.value.isConnected) {
            _status.value = HardwareKeyboardStatus(
                isConnected = true,
                detectedDeviceName = latchedKeyboardName
            )
        }
    }

    override fun onInputDeviceAdded(deviceId: Int) = refresh()

    override fun onInputDeviceRemoved(deviceId: Int) {
        if (latchedKeyboardDeviceId == deviceId) {
            latchedKeyboardDeviceId = null
            latchedKeyboardName = null
        }
        refresh()
    }

    override fun onInputDeviceChanged(deviceId: Int) = refresh()

    private fun detectStatus(config: Configuration): HardwareKeyboardStatus {
        val mgr = inputManager
        if (mgr != null) {
            val deviceIds = mgr.inputDeviceIds
            // Verify latched device is still connected
            val latchedId = latchedKeyboardDeviceId
            if (latchedId != null && latchedId !in deviceIds) {
                latchedKeyboardDeviceId = null
                latchedKeyboardName = null
            }

            for (id in deviceIds) {
                val device = mgr.getInputDevice(id) ?: continue
                if (isPhysicalTextKeyboard(device)) {
                    return HardwareKeyboardStatus(
                        isConnected = true,
                        detectedDeviceName = device.name?.takeIf { it.isNotBlank() } ?: "外接實體鍵盤"
                    )
                }
            }

            if (latchedKeyboardDeviceId != null) {
                return HardwareKeyboardStatus(
                    isConnected = true,
                    detectedDeviceName = latchedKeyboardName ?: "外接藍牙鍵盤"
                )
            }
        }

        // Configuration fallback (do NOT require hardKeyboardHidden == NO, as MIUI/HyperOS
        // often flips hardKeyboardHidden when system "show on-screen keyboard" is toggled)
        val hasConfigKeyboard = config.keyboard == Configuration.KEYBOARD_QWERTY ||
            config.keyboard == Configuration.KEYBOARD_12KEY
        if (hasConfigKeyboard) {
            return HardwareKeyboardStatus(
                isConnected = true,
                detectedDeviceName = "系統外接鍵盤"
            )
        }

        return HardwareKeyboardStatus(isConnected = false, detectedDeviceName = null)
    }

    private fun isPhysicalTextKeyboard(device: InputDevice): Boolean {
        if (device.isVirtual || device.id <= 0) return false
        val hasKeyboardSource = (device.sources and InputDevice.SOURCE_KEYBOARD) == InputDevice.SOURCE_KEYBOARD
        if (!hasKeyboardSource) return false

        // Standard alphabetic hardware keyboard
        if (device.keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC) {
            return true
        }

        // Foldable Bluetooth keyboards (especially combo keyboard+touchpad HID devices)
        // sometimes report KEYBOARD_TYPE_NON_ALPHABETIC even though they have full QWERTY keys.
        val hasTypingKeys = runCatching {
            device.hasKeys(
                KeyEvent.KEYCODE_Q,
                KeyEvent.KEYCODE_W,
                KeyEvent.KEYCODE_E,
                KeyEvent.KEYCODE_ENTER
            ).all { it }
        }.getOrDefault(false)
        if (hasTypingKeys) return true

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && device.isExternal) {
            val hasBasicTextKeys = runCatching {
                device.hasKeys(KeyEvent.KEYCODE_A, KeyEvent.KEYCODE_SPACE).all { it }
            }.getOrDefault(false)
            if (hasBasicTextKeys) return true
        }

        return false
    }

    private fun isSystemButtonOnly(keyCode: Int): Boolean {
        return keyCode == KeyEvent.KEYCODE_VOLUME_UP ||
            keyCode == KeyEvent.KEYCODE_VOLUME_DOWN ||
            keyCode == KeyEvent.KEYCODE_VOLUME_MUTE ||
            keyCode == KeyEvent.KEYCODE_POWER ||
            keyCode == KeyEvent.KEYCODE_HEADSETHOOK ||
            keyCode == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
    }
}
