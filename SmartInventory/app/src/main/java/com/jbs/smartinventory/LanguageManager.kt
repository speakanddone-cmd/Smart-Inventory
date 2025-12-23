package com.jbs.smartinventory

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import android.os.Build
import java.util.*

object LanguageManager {
    var selectedLanguage: String = "en"

    fun setAppLocale(context: Context, languageCode: String): Context {
        selectedLanguage = languageCode
        val locale = Locale(languageCode)
        Locale.setDefault(locale)

        val config = Configuration()
        config.setLocale(locale)

        saveLanguagePreference(context, languageCode)

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            context.createConfigurationContext(config)
        } else {
            context.resources.updateConfiguration(config, context.resources.displayMetrics)
            context
        }
    }

    fun applySavedLanguage(base: Context): Context {
        val prefs = base.getSharedPreferences("AppPrefs", Context.MODE_PRIVATE)
        val langCode = prefs.getString("app_language", "en") ?: "en"
        selectedLanguage = langCode
        return setAppLocale(base, langCode)
    }

    private fun saveLanguagePreference(context: Context, languageCode: String) {
        val prefs: SharedPreferences = context.getSharedPreferences("AppPrefs", Context.MODE_PRIVATE)
        prefs.edit().putString("app_language", languageCode).apply()
    }

    fun getLanguageCode(langName: String): String {
        return when (langName.lowercase(Locale.getDefault())) {
            "english" -> "en"
            "hindi" -> "hi"
            "marathi" -> "mr"
            "gujarati" -> "gu"
            else -> "en"
        }
    }
}
