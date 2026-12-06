package com.cardify.hcedemo

import android.content.Context
import android.content.SharedPreferences

enum class NfcMode {
    URL,
    VCARD
}

data class VCardProfile(
    val name: String = DEFAULT_NAME,
    val phone: String = DEFAULT_PHONE,
    val email: String = DEFAULT_EMAIL,
    val company: String = DEFAULT_COMPANY,
    val website: String = DEFAULT_WEBSITE
) {
    fun toVCard3String(): String {
        return buildString {
            appendLine("BEGIN:VCARD")
            appendLine("VERSION:3.0")
            appendLine("FN:$name")
            appendLine("N:$name;;;;")
            appendLine("ORG:$company")
            appendLine("TEL;TYPE=CELL:$phone")
            appendLine("EMAIL;TYPE=INTERNET:$email")
            appendLine("URL:$website")
            append("END:VCARD")
        }
    }

    companion object {
        const val DEFAULT_NAME = "Md Rakib Sordar"
        const val DEFAULT_PHONE = "+8801700000000"
        const val DEFAULT_EMAIL = "rakib@ixorasolution.com"
        const val DEFAULT_COMPANY = "iXora Solution Ltd"
        const val DEFAULT_WEBSITE = "https://ixorasolution.com"
    }
}

class CardifyPrefs(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getMode(): NfcMode {
        val raw = prefs.getString(KEY_MODE, NfcMode.URL.name)
        return runCatching { NfcMode.valueOf(raw ?: NfcMode.URL.name) }
            .getOrDefault(NfcMode.URL)
    }

    fun getUrl(): String {
        return prefs.getString(KEY_URL, DEFAULT_URL) ?: DEFAULT_URL
    }

    fun getVCardProfile(): VCardProfile {
        return VCardProfile(
            name = prefs.getString(KEY_VCARD_NAME, VCardProfile.DEFAULT_NAME) ?: VCardProfile.DEFAULT_NAME,
            phone = prefs.getString(KEY_VCARD_PHONE, VCardProfile.DEFAULT_PHONE) ?: VCardProfile.DEFAULT_PHONE,
            email = prefs.getString(KEY_VCARD_EMAIL, VCardProfile.DEFAULT_EMAIL) ?: VCardProfile.DEFAULT_EMAIL,
            company = prefs.getString(KEY_VCARD_COMPANY, VCardProfile.DEFAULT_COMPANY) ?: VCardProfile.DEFAULT_COMPANY,
            website = prefs.getString(KEY_VCARD_WEBSITE, VCardProfile.DEFAULT_WEBSITE) ?: VCardProfile.DEFAULT_WEBSITE
        )
    }

    fun saveAndActivate(mode: NfcMode, url: String, vCard: VCardProfile) {
        val cleanUrl = url.trim().ifEmpty { DEFAULT_URL }
        val payload = when (mode) {
            NfcMode.URL -> cleanUrl
            NfcMode.VCARD -> vCard.toVCard3String()
        }
        prefs.edit()
            .putString(KEY_MODE, mode.name)
            .putString(KEY_URL, cleanUrl)
            .putString(KEY_VCARD_NAME, vCard.name.trim())
            .putString(KEY_VCARD_PHONE, vCard.phone.trim())
            .putString(KEY_VCARD_EMAIL, vCard.email.trim())
            .putString(KEY_VCARD_COMPANY, vCard.company.trim())
            .putString(KEY_VCARD_WEBSITE, vCard.website.trim())
            .putString(KEY_ACTIVE_PAYLOAD, payload)
            .apply()
    }

    fun getActivePayload(): String {
        val saved = prefs.getString(KEY_ACTIVE_PAYLOAD, null)
        if (!saved.isNullOrEmpty()) return saved
        return when (getMode()) {
            NfcMode.URL -> getUrl()
            NfcMode.VCARD -> getVCardProfile().toVCard3String()
        }
    }

    companion object {
        const val PREFS_NAME = "cardify_hce_prefs"
        const val DEFAULT_URL = "https://cardify.app/u/rakib-sordar"

        private const val KEY_MODE = "active_mode"
        private const val KEY_URL = "profile_url"
        private const val KEY_VCARD_NAME = "vcard_name"
        private const val KEY_VCARD_PHONE = "vcard_phone"
        private const val KEY_VCARD_EMAIL = "vcard_email"
        private const val KEY_VCARD_COMPANY = "vcard_company"
        private const val KEY_VCARD_WEBSITE = "vcard_website"
        private const val KEY_ACTIVE_PAYLOAD = "active_payload"
    }
}
