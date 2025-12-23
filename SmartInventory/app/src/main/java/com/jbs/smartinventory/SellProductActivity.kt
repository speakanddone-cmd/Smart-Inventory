package com.jbs.smartinventory

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.*

class SellProductActivity : AppCompatActivity() {

    private lateinit var tts: TextToSpeech
    private lateinit var editProductName: EditText
    private lateinit var editQuantity: EditText
    private lateinit var productListLayout: LinearLayout
    private lateinit var tvProductListTitle: TextView
    private lateinit var db: FirebaseFirestore
    private lateinit var storeId: String
    private var langCode: String = "en-US"

    private var isListening = false
    private val handler = Handler()
    private var micRetries = 0
    private val MIC_TIMEOUT_MS = 20000L
    private val MAX_MIC_ATTEMPTS = 2

    private val numberWords = mapOf(
        "zero" to 0, "one" to 1, "two" to 2, "three" to 3, "four" to 4,
        "five" to 5, "six" to 6, "seven" to 7, "eight" to 8, "nine" to 9,
        "ten" to 10, "eleven" to 11, "twelve" to 12, "thirteen" to 13,
        "fourteen" to 14, "fifteen" to 15, "sixteen" to 16, "seventeen" to 17,
        "eighteen" to 18, "nineteen" to 19, "twenty" to 20
    )

    private val units = listOf("kg", "kilogram", "liter", "litre", "gram", "g", "ml", "milliliter", "dozen", "pieces", "pc")

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LanguageManager.applySavedLanguage(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_sell_product)

        langCode = intent.getStringExtra("speech_lang_code") ?: "en-US"

        db = FirebaseFirestore.getInstance()
        storeId = getSharedPreferences("AppPrefs", Context.MODE_PRIVATE)
            .getString("user_phone_number", "") ?: ""

        editProductName = findViewById(R.id.editProductNameSell)
        editQuantity = findViewById(R.id.editQuantitySell)
        productListLayout = findViewById(R.id.layoutProductListSell)
        tvProductListTitle = findViewById(R.id.tvProductListTitleSell)

        loadProductsFromFirebase()

        findViewById<Button>(R.id.btnSellProduct).setOnClickListener {
            val name = editProductName.text.toString().trim().lowercase()
            val qty = editQuantity.text.toString().trim()
            if (name.isEmpty() || qty.isEmpty()) {
                speak("Enter valid product and quantity")
                return@setOnClickListener
            }
            sellProduct(name, qty)
            editProductName.text.clear()
            editQuantity.text.clear()
            retryMicWithDelay()
        }

        findViewById<ImageButton>(R.id.btnSpeakSell).setOnClickListener {
            micRetries = 0
            retryMicWithDelay()
        }

        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts.language = Locale.forLanguageTag(langCode)
                micRetries = 0
                handler.postDelayed({ retryMicWithDelay() }, 500)
            }
        }
    }

    private fun startVoiceRecognition() {
        if (isListening) return
        isListening = true
        handler.removeCallbacksAndMessages(null)
        speak("Please say the product and quantity")

        handler.postDelayed({
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, langCode)
            intent.putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to sell")
            intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            intent.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, MIC_TIMEOUT_MS)
            intent.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, MIC_TIMEOUT_MS)
            intent.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, MIC_TIMEOUT_MS)

            try {
                startActivityForResult(intent, 1)
                handler.postDelayed({
                    if (isListening) {
                        isListening = false
                        micRetries++
                        if (micRetries < MAX_MIC_ATTEMPTS) {
                            speak("Didn't hear anything. Please try again.")
                            retryMicWithDelay()
                        } else {
                            speak("Returning to main screen")
                            handler.postDelayed({
                                startActivity(Intent(this, MainActivity::class.java))
                                finish()
                            }, 2000)
                        }
                    }
                }, MIC_TIMEOUT_MS + 1500)
            } catch (e: Exception) {
                speak("Speech not supported")
                isListening = false
            }
        }, 1500)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        isListening = false
        handler.removeCallbacksAndMessages(null)
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode == 1 && resultCode == Activity.RESULT_OK && data != null) {
            val spoken = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.get(0)?.trim() ?: ""
            if (spoken.isNotEmpty()) {
                micRetries = 0
                val words = spoken.lowercase(Locale.getDefault()).split(" ")
                val parsed = parseProductQtyUnit(words)

                if (parsed != null) {
                    val (name, qtyWithUnit) = parsed
                    sellProduct(name, qtyWithUnit)
                    speak("$qtyWithUnit $name sold")
                    editProductName.text.clear()
                    editQuantity.text.clear()
                    retryMicWithDelay()
                } else {
                    speak("Command invalid. Please try again.")
                    retryMicWithDelay()
                }
            } else {
                micRetries++
                if (micRetries < MAX_MIC_ATTEMPTS) {
                    retryMicWithDelay()
                } else {
                    speak("Returning to main screen")
                    handler.postDelayed({
                        startActivity(Intent(this, MainActivity::class.java))
                        finish()
                    }, 2000)
                }
            }
        }
    }

    private fun parseProductQtyUnit(words: List<String>): Pair<String, String>? {
        val cleaned = words.filter { it != "sell" }
        var quantity: String? = null
        var unit: String? = null
        var productName = ""

        for (i in cleaned.indices) {
            val word = cleaned[i]
            val digit = word.toIntOrNull()?.toString() ?: numberWords[word]?.toString()
            if (digit != null) {
                quantity = digit
                val next = cleaned.getOrNull(i + 1)
                if (next != null && units.contains(next)) {
                    unit = next
                    productName = (cleaned - listOf(word, next)).joinToString(" ")
                } else {
                    productName = (cleaned - listOf(word)).joinToString(" ")
                }
                break
            }
        }

        val finalQty = if (quantity != null) quantity + if (unit != null) " $unit" else "" else null
        return if (finalQty != null && productName.isNotEmpty()) Pair(productName, finalQty) else null
    }

    private fun sellProduct(name: String, qtyWithUnit: String) {
        val docRef = db.collection("stores").document(storeId).collection("products").document(name.lowercase())
        val today = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(Date())

        docRef.get().addOnSuccessListener { doc ->
            val newSellQty = extractNumber(qtyWithUnit)
            val unit = extractUnit(qtyWithUnit)

            if (doc.exists()) {
                val prevStockUnit = doc.getString("stock_unit") ?: "0"
                val prevStockQty = extractNumber(prevStockUnit)
                val prevUnit = extractUnit(prevStockUnit).ifEmpty { unit }

                val newTotal = prevStockQty + newSellQty
                val finalStock = "$newTotal $prevUnit"

                docRef.update(
                    "stock_unit", finalStock,
                    "sell_unit", qtyWithUnit,
                    "sales_date", today
                ).addOnSuccessListener {
                    loadProductsFromFirebase()
                }
            } else {
                val product = mapOf(
                    "name" to name,
                    "stock_unit" to "$newSellQty $unit",
                    "purchase" to 0,
                    "sell_unit" to "$newSellQty $unit",
                    "sales_date" to today,
                    "purchase_date" to "--",
                    "created_at" to FieldValue.serverTimestamp()
                )

                docRef.set(product).addOnSuccessListener {
                    loadProductsFromFirebase()
                }
            }
        }.addOnFailureListener {
            speak("Error accessing product")
        }
    }


    // Utility to extract numeric part from "20 kg"
    private fun extractNumber(text: String): Int {
        return text.split(" ").firstOrNull()?.toIntOrNull() ?: 0
    }

    private fun extractUnit(text: String): String {
        val parts = text.split(" ")
        return if (parts.size > 1) parts.subList(1, parts.size).joinToString(" ") else ""
    }



    private fun loadProductsFromFirebase() {
        db.collection("stores").document(storeId).collection("products")
            .orderBy("created_at", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .get()
            .addOnSuccessListener { result ->
                productListLayout.removeAllViews()
                for (doc in result) {
                    val name = doc.getString("name") ?: doc.id
                    val stock = doc.getString("stock_unit") ?: "-"
                    val salesDate = doc.getString("sales_date") ?: "--"

                    val card = TextView(this)
                    card.text = "Name: $name\nStock: $stock\nSales Date: $salesDate"
                    card.setPadding(24, 16, 24, 16)
                    card.setBackgroundResource(android.R.drawable.dialog_holo_light_frame)
                    card.setTextColor(resources.getColor(android.R.color.black))
                    card.textSize = 16f
                    card.setLineSpacing(1f, 1.2f)
                    productListLayout.addView(card)
                }
                tvProductListTitle.visibility = if (result.isEmpty) View.GONE else View.VISIBLE
            }
    }


    private fun speak(text: String) {
        if (::tts.isInitialized) {
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, null)
        }
    }

    private fun retryMicWithDelay() {
        handler.postDelayed({
            startVoiceRecognition()
        }, 1000)
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::tts.isInitialized) tts.shutdown()
        handler.removeCallbacksAndMessages(null)
    }
}
