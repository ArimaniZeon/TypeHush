package com.typehush.writer.data.system

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.typehush.writer.data.model.DoNotDisturbMode

/**
 * Manages optional Android Do Not Disturb (Notification Policy) silencing during writing.
 *
 * Uses INTERRUPTION_FILTER_ALARMS so all app notifications, calls, and heads-up popups are
 * silenced while system alarms continue to ring safely. Automatically remembers and restores
 * the user's original interruption filter whenever Focus Mode ends or the app leaves foreground.
 */
class DoNotDisturbController(
    private val context: Context
) {
    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager

    private var silencedByTypeHush: Boolean = false
    private var savedPreviousFilter: Int? = null

    fun hasPolicyAccess(): Boolean {
        return runCatching {
            notificationManager?.isNotificationPolicyAccessGranted == true
        }.getOrDefault(false)
    }

    fun openPolicyAccessSettings(): Boolean {
        val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    /**
     * Applies [shouldSilence] if permission is granted. Returns true when notifications
     * are currently actively silenced by TypeHush.
     */
    fun applyDesiredState(shouldSilence: Boolean): Boolean {
        val nm = notificationManager ?: return false
        if (!hasPolicyAccess()) {
            silencedByTypeHush = false
            savedPreviousFilter = null
            return false
        }

        if (shouldSilence) {
            if (!silencedByTypeHush) {
                runCatching {
                    savedPreviousFilter = nm.currentInterruptionFilter
                    nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALARMS)
                    silencedByTypeHush = true
                }
            }
        } else {
            restoreIfSilenced()
        }
        return silencedByTypeHush
    }

    /**
     * Unconditionally restores the user's original Android notification state if TypeHush
     * was the one that enabled Do Not Disturb.
     */
    fun restoreIfSilenced() {
        if (!silencedByTypeHush) return
        val nm = notificationManager
        val restoreTo = savedPreviousFilter ?: NotificationManager.INTERRUPTION_FILTER_ALL
        if (nm != null && hasPolicyAccess()) {
            runCatching {
                nm.setInterruptionFilter(restoreTo)
            }
        }
        silencedByTypeHush = false
        savedPreviousFilter = null
    }

    companion object {
        /**
         * Pure decision rule for whether Android notifications should be silenced right now.
         */
        fun shouldEnableDoNotDisturb(
            mode: DoNotDisturbMode,
            isFocusModeActive: Boolean,
            isAppInForeground: Boolean
        ): Boolean {
            if (!isAppInForeground) return false
            return when (mode) {
                DoNotDisturbMode.OFF -> false
                DoNotDisturbMode.ALWAYS_IN_APP -> true
                DoNotDisturbMode.FOCUS_MODE_ONLY -> isFocusModeActive
            }
        }
    }
}
