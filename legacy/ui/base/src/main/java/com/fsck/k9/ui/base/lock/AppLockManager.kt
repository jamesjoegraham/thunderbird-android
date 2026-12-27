package com.fsck.k9.ui.base.lock

import net.thunderbird.core.preference.GeneralSettingsManager

/**
 * Tracks whether the app content is locked and needs an unlock before it is shown again.
 *
 * The app starts out locked (when the app lock is enabled) and is locked again as soon as no
 * activity of the app is started anymore. Configuration changes (e.g. rotating the device) do not
 * lock the app.
 */
class AppLockManager(
    private val generalSettingsManager: GeneralSettingsManager,
) {
    private var startedActivityCount = 0
    private var locked = true

    fun isAppLockEnabled(): Boolean = generalSettingsManager.getConfig().privacy.isAppLockEnabled

    fun isLocked(): Boolean = locked && isAppLockEnabled()

    fun onActivityStarted() {
        startedActivityCount++
    }

    fun onActivityStopped(changingConfigurations: Boolean) {
        startedActivityCount = (startedActivityCount - 1).coerceAtLeast(0)
        if (startedActivityCount == 0 && !changingConfigurations && isAppLockEnabled()) {
            locked = true
        }
    }

    fun unlock() {
        locked = false
    }
}
