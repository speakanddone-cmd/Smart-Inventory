
package com.jbs.smartinventory

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.util.Log
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.firestore.FirebaseFirestore
import java.util.*

class SearchProductActivity : AppCompatActivity() {

    private val VOICE_TIMEOUT_MILLIS: Long = 30000
    private var isListening = false
    private val handler = android.os.Handler()

    private lateinit var tts: TextToSpeech
    private lateinit var db: FirebaseFirestore
    private lateinit var storeId: String

    private lateinit var editSearchProduct: EditText
    private lateinit var tvSearchProductResult: TextView
    private lateinit var tvSearchResultTitle: TextView
    private lateinit var btnSearchNow: Button

    private var langCode = "en-US"

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LanguageManager.applySavedLanguage(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_search_product)

        langCode = intent.getStringExtra("speech_lang_code") ?: "en-US"

        db = FirebaseFirestore.getInstance()
        storeId = getSharedPreferences("AppPrefs", Context.MODE_PRIVATE)
            .getString("user_phone_number", "") ?: ""

        tts = TextToSpeech(this) {
            if (it == TextToSpeech.SUCCESS) {
                tts.language = Locale.forLanguageTag(langCode)
            }
        }

        editSearchProduct = findViewById(R.id.editSearchProduct)
        tvSearchProductResult = findViewById(R.id.tvSearchProductResult)
        tvSearchResultTitle = findViewById(R.id.tvSearchResultTitle)
        btnSearchNow = findViewById(R.id.btnSearchNow)

        btnSearchNow.setOnClickListener {
            val name = editSearchProduct.text.toString().trim().lowercase()
            searchProduct(name)
        }

        findViewById<ImageButton>(R.id.btnSpeakSearch).setOnClickListener {
            startVoiceRecognition()
        }

        startVoiceRecognition()
    }

    private fun startVoiceRecognition() {
        if (isListening) return

        isListening = true

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, langCode)
        intent.putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak now")
        intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)

        try {
            startActivityForResult(intent, 1)

            handler.postDelayed({
                isListening = false
                Toast.makeText(this, "Listening timed out", Toast.LENGTH_SHORT).show()
            }, VOICE_TIMEOUT_MILLIS)

        } catch (e: Exception) {
            Toast.makeText(this, "Speech not supported", Toast.LENGTH_SHORT).show()
            isListening = false
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        isListening = false
        handler.removeCallbacksAndMessages(null)

        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 1 && resultCode == Activity.RESULT_OK && data != null) {
            val spokenText = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.get(0) ?: ""
            editSearchProduct.setText(spokenText)
            searchProduct(spokenText.trim().lowercase())
        }
    }

    private fun searchProduct(name: String) {
        if (name.isEmpty()) {
            tts.speak("Please enter or speak a product name", TextToSpeech.QUEUE_FLUSH, null, null)
            return
        }

        db.collection("stores").document(storeId)
            .collection("products")
            .orderBy("created_at", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .get()
            .addOnSuccessListener { result ->
                var found = false
                for (doc in result) {
                    val productName = doc.getString("name") ?: doc.id
                    if (productName.lowercase() == name.lowercase()) {
                        val stock = doc.getString("stock_unit") ?: "-"
                        val purchase = doc.getLong("purchase") ?: 0
                        val sell = doc.getLong("sell") ?: 0
                        val purchaseDate = doc.getString("purchase_date") ?: "-"
                        val salesDate = doc.getString("sales_date") ?: "-"

                        val resultText = """
                            Name: $productName
                            Stock: $stock
                            Purchased: $purchase
                            Sold: $sell
                            Purchase Date: $purchaseDate
                            Sales Date: $salesDate
                        """.trimIndent()

                        tvSearchProductResult.text = resultText
                        tvSearchProductResult.visibility = View.VISIBLE
                        tvSearchResultTitle.visibility = View.VISIBLE

                        tts.speak("$productName found. Stock is $stock", TextToSpeech.QUEUE_FLUSH, null, null)
                        found = true
                        break
                    }
                }

                if (!found) {
                    tvSearchProductResult.visibility = View.GONE
                    tvSearchResultTitle.visibility = View.GONE
                    tts.speak("Product $name not found", TextToSpeech.QUEUE_FLUSH, null, null)
                    Toast.makeText(this, "Product not found", Toast.LENGTH_SHORT).show()
                }
            }
            .addOnFailureListener {
                Log.e("SearchProduct", "Failed to search: ", it)
                Toast.makeText(this, "Search failed", Toast.LENGTH_SHORT).show()
            }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::tts.isInitialized) tts.shutdown()
    }
}
