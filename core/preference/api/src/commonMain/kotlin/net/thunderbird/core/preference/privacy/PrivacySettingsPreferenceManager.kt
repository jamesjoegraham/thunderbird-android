package net.thunderbird.core.preference.privacy

import net.thunderbird.core.preference.PreferenceManager

enum class PrivacySettingKey(val value: String) {

    HideTimeZone("hideTimeZone"),
    HideUserAgent("hideUserAgent"),
    IncognitoKeyboard("incognitoKeyboard"),
    AppLock("appLock"),
    ReplySuggestion("replySuggestion"),
    BrandLogo("brandLogo"),
}

interface PrivacySettingsPreferenceManager : PreferenceManager<PrivacySettings>
