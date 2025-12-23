package com.jbs.smartinventory

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import androidx.appcompat.app.AppCompatActivity

class LanguageSelectorActivity : AppCompatActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LanguageManager.applySavedLanguage(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("AppPrefs", Context.MODE_PRIVATE)
        val phone = prefs.getString("user_phone_number", null)
        val language = prefs.getString("app_language", null)

        if (!phone.isNullOrEmpty() && !language.isNullOrEmpty()) {
            StoreManager.selectedStore = phone
            LanguageManager.setAppLocale(this, language)
            restartApp()
            return
        }

        setContentView(R.layout.activity_language_selector)

        findViewById<Button>(R.id.btnEnglish).setOnClickListener {
            saveAndRestart("en")
        }

        findViewById<Button>(R.id.btnHindi).setOnClickListener {
            saveAndRestart("hi")
        }

        findViewById<Button>(R.id.btnMarathi).setOnClickListener {
            saveAndRestart("mr")
        }

        findViewById<Button>(R.id.btnGujarati).setOnClickListener {
            saveAndRestart("gu")
        }
    }

    private fun saveAndRestart(langCode: String) {
        val prefs = getSharedPreferences("AppPrefs", Context.MODE_PRIVATE)
        prefs.edit().putString("app_language", langCode).apply()

        LanguageManager.setAppLocale(this, langCode)

        val intent = Intent(this, LoginActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }

    private fun restartApp() {
        val intent = Intent(this, MainActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }
}
