
package com.jbs.smartinventory

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.widget.Button
import android.widget.ImageButton
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import java.util.*

class MainActivity : AppCompatActivity() {

    private var langCode: String = "en-US"
    private val VOICE_TIMEOUT_MILLIS: Long = 30000
    private var isListening = false
    private val handler = android.os.Handler()

    private lateinit var db: FirebaseFirestore
    private lateinit var tts: TextToSpeech

    override fun attachBaseContext(newBase: Context) {
        val context = LanguageManager.applySavedLanguage(newBase)
        super.attachBaseContext(context)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        FirebaseApp.initializeApp(this)
        db = FirebaseFirestore.getInstance()

        val prefs = getSharedPreferences("AppPrefs", Context.MODE_PRIVATE)
        val langCode = prefs.getString("app_language", "en") ?: "en"

        tts = TextToSpeech(this) {
            if (it == TextToSpeech.SUCCESS) {
                tts.language = Locale(LanguageManager.getLanguageCode(langCode))
            }
        }

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), 1)
        }

        val micButton: ImageButton = findViewById(R.id.btnSpeakCommand)
        micButton.setOnClickListener {
            startVoiceRecognition()
        }

        findViewById<Button>(R.id.btnAdd).setOnClickListener {
            speak(getString(R.string.tts_add_opened))
            openScreen(AddProductActivity::class.java)
        }

        findViewById<Button>(R.id.btnSell).setOnClickListener {
            speak(getString(R.string.tts_sell_opened))
            openScreen(SellProductActivity::class.java)
        }

        findViewById<Button>(R.id.btnSearch).setOnClickListener {
            speak(getString(R.string.tts_search_opened))
            openScreen(SearchProductActivity::class.java)
        }

        findViewById<Button>(R.id.btnDailyReport).setOnClickListener {
            speak(getString(R.string.tts_daily_report))
            openScreen(DailyReportActivity::class.java)
        }

        findViewById<Button>(R.id.btnAnyDayReport).setOnClickListener {
            speak(getString(R.string.tts_any_day_report))
            openScreen(AnyDayReportActivity::class.java)
        }
    }

    private fun speak(message: String) {
        if (::tts.isInitialized) {
            tts.speak(message, TextToSpeech.QUEUE_FLUSH, null, null)
        }
    }

    private fun startVoiceRecognition() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, langCode)
        intent.putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak a command")
        intent.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 15000)
        intent.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 15000)
        intent.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 15000)

        try {
            startActivityForResult(intent, 1)
        } catch (e: Exception) {
            Toast.makeText(this, "Speech not supported", Toast.LENGTH_SHORT).show()
        }
    }

    private fun getSpeechLangCode(): String {
        val lang = getSharedPreferences("AppPrefs", Context.MODE_PRIVATE)
            .getString("app_language", "en") ?: "en"
        return when (lang.lowercase()) {
            "hi" -> "hi-IN"
            "mr" -> "mr-IN"
            "gu" -> "gu-IN"
            else -> "en-US"
        }
    }

    private fun openScreen(clazz: Class<*>) {
        val intent = Intent(this, clazz)
        intent.putExtra("speech_lang_code", getSpeechLangCode())
        startActivity(intent)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 1 && resultCode == Activity.RESULT_OK && data != null) {
            val spokenText = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.get(0)?.lowercase(Locale.getDefault()) ?: ""

            when {
                isAddCommand(spokenText) -> {
                    speak("Opening Add Screen")
                    openScreen(AddProductActivity::class.java)
                }
                isSellCommand(spokenText) -> {
                    speak("Opening Sell Screen")
                    openScreen(SellProductActivity::class.java)
                }
                spokenText.contains("search") -> {
                    speak("Opening Search Screen")
                    openScreen(SearchProductActivity::class.java)
                }
                spokenText.contains("daily") -> {
                    speak("Opening Daily Report")
                    openScreen(DailyReportActivity::class.java)
                }
                spokenText.contains("any") || spokenText.contains("report") -> {
                    speak("Opening Any Day Report")
                    openScreen(AnyDayReportActivity::class.java)
                }
                else -> {
                    speak("Command not recognized")
                }
            }
        }
    }

    private fun isAddCommand(input: String): Boolean {
        val keywords = listOf("add", "ad", "hat", "at", "and")
        return keywords.any { input.contains(it) }
    }

    private fun isSellCommand(input: String): Boolean {
        val keywords = listOf("sell", "cell", "sal", "shell", "self")
        return keywords.any { input.contains(it) }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 1 && grantResults.isNotEmpty() && grantResults[0] != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "Mic permission denied.", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::tts.isInitialized) tts.shutdown()
    }
}
