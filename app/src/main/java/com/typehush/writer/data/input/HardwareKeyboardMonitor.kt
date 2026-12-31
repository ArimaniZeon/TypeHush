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

enum class HardwareKeyboardRecognition {
    NONE,
    SYSTEM_STANDARD,
    NON_STANDARD_HID
}

data class HardwareKeyboardStatus(
    val isConnected: Boolean = false,
    val detectedDeviceName: String? = null,
    val recognition: HardwareKeyboardRecognition = HardwareKeyboardRecognition.NONE,
    val diagnosticDetail: String = ""
) {
    val isSystemRecognized: Boolean
        get() = recognition == HardwareKeyboardRecognition.SYSTEM_STANDARD

    val isNonStandardHid: Boolean
        get() = recognition == HardwareKeyboardRecognition.NON_STANDARD_HID

    companion object {
        /**
         * Determines whether TypeHush should suppress the soft virtual keyboard on focus.
         *
         * - SYSTEM_STANDARD (e.g. Logitech K760, recognized under Android Settings -> Physical Keyboard):
         *   Gboard natively enters bottom-right floating-pill mode, so suppressing soft IME is safe.
         * - NON_STANDARD_HID (e.g. foldable BLE keyboards where Android shows Physical Keyboard = Not connected):
         *   Gboard cannot enter floating-pill mode and needs its IME window alive for CJK composing;
         *   do NOT auto-suppress unless the user explicitly enables manual forceHardwareKeyboardMode.
         */
        fun shouldSuppressSoftVirtualKeyboard(
            recognition: HardwareKeyboardRecognition,
            hideVirtualKeyboardSetting: Boolean,
            forceHardwareKeyboardMode: Boolean
        ): Boolean {
            if (!hideVirtualKeyboardSetting) return false
            return recognition == HardwareKeyboardRecognition.SYSTEM_STANDARD || forceHardwareKeyboardMode
        }
    }
}

/**
 * Monitors external Bluetooth / USB physical keyboards in real time via Android's InputManager,
 * Configuration, and actual incoming hardware KeyEvents.
 *
 * Distinguishes between:
 * - SYSTEM_STANDARD keyboards (KEYBOARD_TYPE_ALPHABETIC / Configuration.KEYBOARD_QWERTY) that
 *   Android lists under Physical Keyboard and Gboard switches into floating-pill mode for.
 * - NON_STANDARD_HID keyboards (e.g. BLE foldable keyboards with non-alphabetic HID descriptors)
 *   that Android marks as "Not connected" under Physical Keyboard yet still deliver physical keystrokes.
 */
class HardwareKeyboardMonitor(
    private val context: Context
) : InputManager.InputDeviceListener {

    private val inputManager = context.getSystemService(Context.INPUT_SERVICE) as? InputManager
    private val mainHandler = Handler(Looper.getMainLooper())

    // Latched device info when a real non-virtual physical keyboard KeyEvent is observed
    private var latchedKeyboardDeviceId: Int? = null
    private var latchedKeyboardName: String? = null
    private var latchedIsSystemStandard: Boolean = false
    private var latchedKeyboardTypeLabel: String = "UNKNOWN"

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
     * Called from Activity.dispatchKeyEvent so even exotic BLE HID keyboards that Android
     * fails to list under System Physical Keyboard are immediately recognized on the first keypress.
     */
    fun notifyHardwareKeyEvent(event: KeyEvent) {
        if (event.deviceId <= 0) return
        val device = event.device ?: return
        if (device.isVirtual) return
        val isKeyboardSource = (event.source and InputDevice.SOURCE_KEYBOARD) == InputDevice.SOURCE_KEYBOARD
        if (!isKeyboardSource) return

        // Ignore device hardware volume/power/media buttons
        if (isSystemButtonOnly(event.keyCode)) return

        val isStandard = device.keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC
        val typeLabel = keyboardTypeLabel(device.keyboardType)
        latchedKeyboardDeviceId = event.deviceId
        latchedKeyboardName = device.name?.takeIf { it.isNotBlank() } ?: "外接藍牙鍵盤"
        latchedIsSystemStandard = isStandard
        latchedKeyboardTypeLabel = typeLabel

        val targetRecognition = if (isStandard) {
            HardwareKeyboardRecognition.SYSTEM_STANDARD
        } else {
            HardwareKeyboardRecognition.NON_STANDARD_HID
        }
        val current = _status.value
        if (!current.isConnected || (targetRecognition == HardwareKeyboardRecognition.SYSTEM_STANDARD && !current.isSystemRecognized)) {
            val cfgLabel = configKeyboardLabel(context.resources.configuration.keyboard)
            _status.value = HardwareKeyboardStatus(
                isConnected = true,
                detectedDeviceName = latchedKeyboardName,
                recognition = targetRecognition,
                diagnosticDetail = "HID=$typeLabel · 系統=$cfgLabel"
            )
        }
    }

    override fun onInputDeviceAdded(deviceId: Int) = refresh()

    override fun onInputDeviceRemoved(deviceId: Int) {
        if (latchedKeyboardDeviceId == deviceId) {
            latchedKeyboardDeviceId = null
            latchedKeyboardName = null
            latchedIsSystemStandard = false
            latchedKeyboardTypeLabel = "UNKNOWN"
        }
        refresh()
    }

    override fun onInputDeviceChanged(deviceId: Int) = refresh()

    private fun detectStatus(config: Configuration): HardwareKeyboardStatus {
        val cfgLabel = configKeyboardLabel(config.keyboard)
        val mgr = inputManager
        var firstNonStandardDevice: InputDevice? = null

        if (mgr != null) {
            val deviceIds = mgr.inputDeviceIds
            // Verify latched device is still connected
            val latchedId = latchedKeyboardDeviceId
            if (latchedId != null && latchedId !in deviceIds) {
                latchedKeyboardDeviceId = null
                latchedKeyboardName = null
                latchedIsSystemStandard = false
                latchedKeyboardTypeLabel = "UNKNOWN"
            }

            // Pass 1: Prioritize standard full alphabetic keyboards recognized by Android & Gboard
            for (id in deviceIds) {
                val device = mgr.getInputDevice(id) ?: continue
                if (isSystemStandardPhysicalKeyboard(device)) {
                    return HardwareKeyboardStatus(
                        isConnected = true,
                        detectedDeviceName = device.name?.takeIf { it.isNotBlank() } ?: "外接實體鍵盤",
                        recognition = HardwareKeyboardRecognition.SYSTEM_STANDARD,
                        diagnosticDetail = "HID=${keyboardTypeLabel(device.keyboardType)} · 系統=$cfgLabel"
                    )
                }
                if (firstNonStandardDevice == null && isNonStandardPhysicalKeyboard(device)) {
                    firstNonStandardDevice = device
                }
            }
        }

        // Configuration check: Android officially reports a physical QWERTY/12-key keyboard
        val hasConfigKeyboard = config.keyboard == Configuration.KEYBOARD_QWERTY ||
            config.keyboard == Configuration.KEYBOARD_12KEY
        if (hasConfigKeyboard) {
            return HardwareKeyboardStatus(
                isConnected = true,
                detectedDeviceName = firstNonStandardDevice?.name?.takeIf { it.isNotBlank() }
                    ?: latchedKeyboardName
                    ?: "系統外接鍵盤",
                recognition = HardwareKeyboardRecognition.SYSTEM_STANDARD,
                diagnosticDetail = "HID=CONFIG · 系統=$cfgLabel"
            )
        }

        // Pass 2: Non-standard HID physical keyboard (e.g. foldable BLE keyboard where Android
        // Settings -> Physical Keyboard shows "Not connected", yet QWERTY keys exist)
        if (firstNonStandardDevice != null) {
            return HardwareKeyboardStatus(
                isConnected = true,
                detectedDeviceName = firstNonStandardDevice.name?.takeIf { it.isNotBlank() } ?: "外接藍牙鍵盤",
                recognition = HardwareKeyboardRecognition.NON_STANDARD_HID,
                diagnosticDetail = "HID=${keyboardTypeLabel(firstNonStandardDevice.keyboardType)} · 系統=$cfgLabel"
            )
        }

        if (latchedKeyboardDeviceId != null) {
            return HardwareKeyboardStatus(
                isConnected = true,
                detectedDeviceName = latchedKeyboardName ?: "外接藍牙鍵盤",
                recognition = if (latchedIsSystemStandard) {
                    HardwareKeyboardRecognition.SYSTEM_STANDARD
                } else {
                    HardwareKeyboardRecognition.NON_STANDARD_HID
                },
                diagnosticDetail = "HID=$latchedKeyboardTypeLabel · 系統=$cfgLabel"
            )
        }

        return HardwareKeyboardStatus(
            isConnected = false,
            detectedDeviceName = null,
            recognition = HardwareKeyboardRecognition.NONE,
            diagnosticDetail = "系統=$cfgLabel"
        )
    }

    private fun isSystemStandardPhysicalKeyboard(device: InputDevice): Boolean {
        if (device.isVirtual || device.id <= 0) return false
        val hasKeyboardSource = (device.sources and InputDevice.SOURCE_KEYBOARD) == InputDevice.SOURCE_KEYBOARD
        return hasKeyboardSource && device.keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC
    }

    private fun isNonStandardPhysicalKeyboard(device: InputDevice): Boolean {
        if (device.isVirtual || device.id <= 0) return false
        val hasKeyboardSource = (device.sources and InputDevice.SOURCE_KEYBOARD) == InputDevice.SOURCE_KEYBOARD
        if (!hasKeyboardSource) return false

        // Foldable BLE keyboards (or combo keyboard+touchpad HID devices) often report
        // KEYBOARD_TYPE_NON_ALPHABETIC even though they expose full QWERTY typing keys.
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

    private fun keyboardTypeLabel(keyboardType: Int): String = when (keyboardType) {
        InputDevice.KEYBOARD_TYPE_ALPHABETIC -> "ALPHABETIC"
        InputDevice.KEYBOARD_TYPE_NON_ALPHABETIC -> "NON_ALPHABETIC"
        InputDevice.KEYBOARD_TYPE_NONE -> "NONE"
        else -> "TYPE_$keyboardType"
    }

    private fun configKeyboardLabel(configKeyboard: Int): String = when (configKeyboard) {
        Configuration.KEYBOARD_QWERTY -> "QWERTY"
        Configuration.KEYBOARD_12KEY -> "12KEY"
        Configuration.KEYBOARD_NOKEYS -> "NOKEYS"
        else -> "UNDEFINED"
    }
}

