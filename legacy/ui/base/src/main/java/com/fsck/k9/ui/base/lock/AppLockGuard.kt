package com.fsck.k9.ui.base.lock

import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner

/**
 * Shows the app lock while the app is locked and asks for authentication as soon as an activity of
 * the app is shown again.
 */
internal class AppLockGuard(
    private val activity: FragmentActivity,
    private val appLockManager: AppLockManager,
) : DefaultLifecycleObserver {
    private var overlay: AppLockOverlay? = null
    private var promptShown = false

    override fun onStart(owner: LifecycleOwner) {
        appLockManager.onActivityStarted()
        if (appLockManager.isLocked()) {
            showLock()
        }
    }

    override fun onStop(owner: LifecycleOwner) {
        appLockManager.onActivityStopped(changingConfigurations = activity.isChangingConfigurations)
    }

    private fun showLock() {
        val overlay = overlay ?: AppLockOverlay(activity) { requestAuthentication() }
            .also { overlay = it }
        overlay.show()
        if (!promptShown) {
            requestAuthentication()
        }
    }

    private fun requestAuthentication() {
        promptShown = true
        val prompt = BiometricPrompt(
            activity,
            ContextCompat.getMainExecutor(activity),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    promptShown = false
                    appLockManager.unlock()
                    overlay?.hide()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    promptShown = false
                }
            },
        )
        prompt.authenticate(AppLockOverlay.buildPromptInfo(activity))
    }
}
