package com.fsck.k9.ui.base.lock

import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.fsck.k9.ui.base.R
import com.google.android.material.R as MaterialR

/**
 * Full screen view that hides the app content while the app lock is active.
 *
 * It sits on top of the activity content and is removed once the user authenticated successfully.
 */
internal class AppLockOverlay(
    private val activity: FragmentActivity,
    private val onUnlockRequested: () -> Unit,
) {
    private var overlayView: View? = null

    fun show() {
        if (overlayView != null) return

        val root = activity.findViewById<ViewGroup>(android.R.id.content)
        val overlay = buildOverlay()
        root.addView(
            overlay,
            ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT),
        )
        overlayView = overlay
    }

    fun hide() {
        val overlay = overlayView ?: return
        (overlay.parent as? ViewGroup)?.removeView(overlay)
        overlayView = null
    }

    private fun buildOverlay(): View {
        val background = resolveThemeColor(MaterialR.attr.colorSurface)
        val foreground = resolveThemeColor(MaterialR.attr.colorOnSurface)

        val container = FrameLayout(activity).apply {
            setBackgroundColor(background)
            isClickable = true
            isFocusable = true
        }

        val content = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(24), dp(24), dp(24))
        }

        val title = TextView(activity).apply {
            text = activity.getString(R.string.app_lock_title)
            setTextColor(foreground)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
            gravity = Gravity.CENTER
        }

        val hint = TextView(activity).apply {
            text = activity.getString(R.string.app_lock_hint)
            setTextColor(foreground)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(24))
        }

        val button = Button(activity).apply {
            text = activity.getString(R.string.app_lock_unlock_action)
            isAllCaps = false
            setOnClickListener { onUnlockRequested() }
        }

        content.addView(title)
        content.addView(hint)
        content.addView(button)

        container.addView(
            content,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER,
            ),
        )

        return container
    }

    private fun resolveThemeColor(attribute: Int): Int {
        val typedValue = TypedValue()
        activity.theme.resolveAttribute(attribute, typedValue, true)
        return typedValue.data
    }

    private fun dp(value: Int): Int = (value * activity.resources.displayMetrics.density).toInt()

    companion object {
        fun buildPromptInfo(activity: FragmentActivity): BiometricPrompt.PromptInfo {
            return BiometricPrompt.PromptInfo.Builder()
                .setTitle(activity.getString(R.string.app_lock_prompt_title))
                .setSubtitle(activity.getString(R.string.app_lock_prompt_subtitle))
                .setAllowedAuthenticators(
                    BiometricManager.Authenticators.BIOMETRIC_STRONG or
                        BiometricManager.Authenticators.BIOMETRIC_WEAK or
                        BiometricManager.Authenticators.DEVICE_CREDENTIAL,
                )
                .setConfirmationRequired(false)
                .build()
        }
    }
}
