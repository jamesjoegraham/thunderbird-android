package net.thunderbird.core.preference.privacy

const val PRIVACY_SETTINGS_DEFAULT_HIDE_TIME_ZONE = false
const val PRIVACY_SETTINGS_DEFAULT_HIDE_USER_AGENT = false
const val PRIVACY_SETTINGS_DEFAULT_INCOGNITO_KEYBOARD = false
const val PRIVACY_SETTINGS_DEFAULT_APP_LOCK = false
const val PRIVACY_SETTINGS_DEFAULT_REPLY_SUGGESTION = false
const val PRIVACY_SETTINGS_DEFAULT_BRAND_LOGO = true

data class PrivacySettings(
    val isHideTimeZone: Boolean = PRIVACY_SETTINGS_DEFAULT_HIDE_TIME_ZONE,
    val isHideUserAgent: Boolean = PRIVACY_SETTINGS_DEFAULT_HIDE_USER_AGENT,
    val isIncognitoKeyboardEnabled: Boolean = PRIVACY_SETTINGS_DEFAULT_INCOGNITO_KEYBOARD,
    val isAppLockEnabled: Boolean = PRIVACY_SETTINGS_DEFAULT_APP_LOCK,
    val isReplySuggestionEnabled: Boolean = PRIVACY_SETTINGS_DEFAULT_REPLY_SUGGESTION,
    val isBrandLogoEnabled: Boolean = PRIVACY_SETTINGS_DEFAULT_BRAND_LOGO,
)
