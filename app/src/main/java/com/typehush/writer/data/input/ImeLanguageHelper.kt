package com.typehush.writer.data.input

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import com.typehush.writer.domain.InputLanguagePreset

data class SystemImeStatus(
    val activeImeLabel: String = "系統輸入法",
    val currentLocaleTag: String? = null,
    val isGboardActive: Boolean = false,
    val showVirtualKeyboardWithHardKeyboard: Boolean = false
)

/**
 * Bridges Android's InputMethodManager and physical keyboard settings so TypeHush can:
 * - Detect whether Android's system "Show virtual keyboard with physical keyboard" switch is ON
 *   (which forces Gboard into touch mode instead of physical-keyboard mode).
 * - Open Android's Physical Keyboard Settings in one tap.
 * - Open Android's native IME picker dialog (usable via keyboard arrows + Enter without virtual keyboard).
 */
object ImeLanguageHelper {

    private const val SECURE_SHOW_IME_WITH_HARD_KEYBOARD = "show_ime_with_hard_keyboard"

    fun readSystemImeStatus(context: Context): SystemImeStatus {
        val resolver = context.contentResolver
        val defaultImeId = runCatching {
            Settings.Secure.getString(resolver, Settings.Secure.DEFAULT_INPUT_METHOD)
        }.getOrNull().orEmpty()

        val isGboard = defaultImeId.contains("com.google.android.inputmethod", ignoreCase = true)

        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        val subtype = runCatching { imm?.currentInputMethodSubtype }.getOrNull()
        val localeTag = subtype?.let { st ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && !st.languageTag.isNullOrBlank()) {
                st.languageTag
            } else {
                @Suppress("DEPRECATION")
                st.locale.takeIf { it.isNotBlank() }
            }
        }

        val imeLabel = when {
            isGboard -> "Gboard"
            defaultImeId.isNotBlank() -> {
                val matched = runCatching {
                    imm?.enabledInputMethodList?.firstOrNull { it.id == defaultImeId }
                        ?.loadLabel(context.packageManager)
                        ?.toString()
                }.getOrNull()
                matched?.takeIf { it.isNotBlank() } ?: "系統輸入法"
            }
            else -> "系統輸入法"
        }

        // 1 = explicitly ON (forces full on-screen keyboard on Xiaomi HyperOS / Android),
        // 0 = OFF (true physical keyboard mode), -1 = unset.
        val showWithHardRaw = runCatching {
            Settings.Secure.getInt(resolver, SECURE_SHOW_IME_WITH_HARD_KEYBOARD, -1)
        }.getOrDefault(-1)

        return SystemImeStatus(
            activeImeLabel = imeLabel,
            currentLocaleTag = localeTag,
            isGboardActive = isGboard,
            showVirtualKeyboardWithHardKeyboard = showWithHardRaw == 1
        )
    }

    fun showInputMethodPicker(context: Context) {
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        runCatching { imm?.showInputMethodPicker() }
    }

    fun openPhysicalKeyboardSettings(context: Context): Boolean {
        val hardKeyboardIntent = Intent(Settings.ACTION_HARD_KEYBOARD_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val openedHard = runCatching {
            context.startActivity(hardKeyboardIntent)
            true
        }.getOrDefault(false)
        if (openedHard) return true

        val fallbackIntent = Intent(Settings.ACTION_INPUT_METHOD_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(fallbackIntent)
            true
        }.getOrDefault(false)
    }

    fun detectCurrentPreset(status: SystemImeStatus): InputLanguagePreset? {
        return InputLanguagePreset.fromLocaleTag(status.currentLocaleTag)
    }
}
