// ✅ Final Updated AddProductActivity with silent fix, retry logic, UI cleanup, and unit parsing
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
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.*

class AddProductActivity : AppCompatActivity() {

    private val VOICE_TIMEOUT_MILLIS: Long = 10000
    private var isListening = false
    private val handler = android.os.Handler()
    private var retryCount = 0

    private lateinit var tts: TextToSpeech
    private var langCode: String = "en-US"

    private lateinit var productName: EditText
    private lateinit var quantity: EditText
    private lateinit var productListLayout: LinearLayout
    private lateinit var tvProductListTitle: TextView
    private lateinit var storeId: String
    private lateinit var db: FirebaseFirestore

    private val numberWords = mapOf(
        "zero" to 0, "one" to 1, "two" to 2, "three" to 3, "four" to 4,
        "five" to 5, "six" to 6, "seven" to 7, "eight" to 8, "nine" to 9,
        "ten" to 10, "eleven" to 11, "twelve" to 12, "thirteen" to 13,
        "fourteen" to 14, "fifteen" to 15, "sixteen" to 16, "seventeen" to 17,
        "eighteen" to 18, "nineteen" to 19, "twenty" to 20
    )

    private val knownUnits = listOf("kg", "kilogram", "g", "gram", "litre", "ml", "dozen", "pack", "piece", "pcs", "box")

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LanguageManager.applySavedLanguage(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_product)

        langCode = intent.getStringExtra("speech_lang_code") ?: "en-US"

        tts = TextToSpeech(this) {
            if (it == TextToSpeech.SUCCESS) {
                tts.language = Locale.forLanguageTag(langCode)
                retryCount = 0
                handler.postDelayed({ startVoiceRecognition() }, 500)
            }
        }

        db = FirebaseFirestore.getInstance()
        val prefs = getSharedPreferences("AppPrefs", Context.MODE_PRIVATE)
        storeId = prefs.getString("user_phone_number", null) ?: ""

        productName = findViewById(R.id.editProductNameAdd)
        quantity = findViewById(R.id.editQuantityAdd)
        productListLayout = findViewById(R.id.layoutProductListAdd)
        tvProductListTitle = findViewById(R.id.tvProductListTitleAdd)

        loadProductsFromFirebase()

        findViewById<Button>(R.id.btnAddProduct).setOnClickListener {
            val name = productName.text.toString().trim()
            val qtyText = quantity.text.toString().trim()
            if (name.isEmpty() || qtyText.isEmpty()) {
                Toast.makeText(this, "Enter product and quantity", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val qty = qtyText.toIntOrNull()
            if (qty == null) {
                Toast.makeText(this, "Invalid quantity", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            saveProductToFirebase(name, qty, "")
            productName.text.clear()
            quantity.text.clear()
            tts.speak("$qty $name added", TextToSpeech.QUEUE_FLUSH, null, null)
            retryCount = 0
            handler.postDelayed({ startVoiceRecognition() }, 1000)
        }

        findViewById<ImageButton>(R.id.btnSpeakAdd).setOnClickListener {
            retryCount = 0
            startVoiceRecognition()
        }
    }

    private fun startVoiceRecognition() {
        if (isListening) return

        isListening = true
        handler.removeCallbacksAndMessages(null) // ✅ CANCEL ALL OLD TIMEOUTS

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, langCode)
        intent.putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak product and quantity")
        intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        intent.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, VOICE_TIMEOUT_MILLIS)
        intent.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, VOICE_TIMEOUT_MILLIS)
        intent.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, VOICE_TIMEOUT_MILLIS)

        try {
            startActivityForResult(intent, 1)

            // ✅ Reset mic timeout every time mic opens
            handler.postDelayed({
                isListening = false
                retryIfNeeded(reason = "timeout")
            }, VOICE_TIMEOUT_MILLIS + 2000)

        } catch (e: Exception) {
            Toast.makeText(this, "Speech not supported", Toast.LENGTH_SHORT).show()
            isListening = false
        }
    }



    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        handler.removeCallbacksAndMessages(null)
        isListening = false
        super.onActivityResult(requestCode, resultCode, data)


        if (requestCode == 1 && resultCode == Activity.RESULT_OK && data != null) {
            val spoken = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.get(0)?.trim() ?: ""

            if (spoken.isEmpty()) {
                tts.speak("I didn't hear anything. Please speak again", TextToSpeech.QUEUE_FLUSH, null, null)
                retryIfNeeded("silent")
                return
            }

            val words = spoken.lowercase(Locale.getDefault()).split(" ")
            var qty: Int? = null
            var unit = ""
            var name = ""

            for (i in words.indices) {
                val word = words[i]
                val number = word.toIntOrNull() ?: numberWords[word]
                if (number != null) {
                    qty = number
                    if (i + 1 < words.size && knownUnits.contains(words[i + 1])) {
                        unit = words[i + 1]
                        name = (words.take(i) + words.drop(i + 2)).joinToString(" ")
                    } else {
                        name = (words.take(i) + words.drop(i + 1)).joinToString(" ")
                    }
                    break
                }
            }

            name = name.trim()
            val combinedQty = if (unit.isNotEmpty()) "$qty $unit" else "$qty"
            val invalidNames = listOf("doesn't", "only", "and", "with", "add", "to", "some", "a", "the", "of")
            val nameWords = name.split(" ")

            if (qty != null && name.isNotEmpty() && nameWords.any { it !in invalidNames }) {
                saveProductToFirebase(name, qty, combinedQty)
                productName.text.clear()
                quantity.text.clear()
                tts.speak("$combinedQty $name added", TextToSpeech.QUEUE_FLUSH, null, null)
                retryCount = 0
                handler.postDelayed({ startVoiceRecognition() }, 1500)
            } else {
                tts.speak("Please say valid product name and quantity again", TextToSpeech.QUEUE_FLUSH, null, null)
                retryIfNeeded("invalid")
            }

        } else {
            tts.speak("I didn’t get that. Please try again.", TextToSpeech.QUEUE_FLUSH, null, null)
            retryIfNeeded("silent")
        }
    }


    private fun retryIfNeeded(reason: String) {
        if (retryCount < 2) {
            retryCount++
            handler.postDelayed({ startVoiceRecognition() }, 1000)
        } else {
            tts.speak("Returning to main screen", TextToSpeech.QUEUE_FLUSH, null, null)
            handler.postDelayed({
                val intent = Intent(this, MainActivity::class.java)
                intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                startActivity(intent)
                finish()
            }, 2000)
        }
    }


    private fun saveProductToFirebase(name: String, qty: Int, stockUnit: String) {
        val docRef = db.collection("stores").document(storeId)
            .collection("products").document(name.lowercase())

        val today = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(Date())

        docRef.get().addOnSuccessListener { doc ->
            val qtyLong = qty.toLong()
            if (doc.exists()) {
                val currentStock = doc.getLong("stock") ?: 0L
                val newStock = currentStock + qtyLong
                val newUnit = "$newStock ${stockUnit.split(" ").getOrNull(1) ?: ""}".trim()
                docRef.update(
                    "stock", newStock,
                    "stock_unit", newUnit,
                    "purchase", FieldValue.increment(qtyLong),
                    "purchase_date", today,
                    "created_at", Date()
                ).addOnSuccessListener { loadProductsFromFirebase() }
            } else {
                val product = hashMapOf(
                    "name" to name,
                    "stock" to qty,
                    "stock_unit" to stockUnit,
                    "purchase" to qty,
                    "sell" to 0,
                    "purchase_date" to today,
                    "sales_date" to today,
                    "created_at" to Date()
                )
                docRef.set(product).addOnSuccessListener { loadProductsFromFirebase() }
            }
        }
    }

    private fun loadProductsFromFirebase() {
        db.collection("stores").document(storeId)
            .collection("products")
            .orderBy("created_at", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .get()
            .addOnSuccessListener { result ->
                productListLayout.removeAllViews()
                for (doc in result) {
                    val name = doc.getString("name") ?: ""
                    val stockUnit = doc.getString("stock_unit") ?: "-"
                    val purchaseDate = doc.getString("purchase_date") ?: "-"
                    val salesDate = doc.getString("sales_date") ?: "-"

                    val card = TextView(this)
                    card.text = "Name: $name\nStock: $stockUnit\nPurchase Date: $purchaseDate\nSales Date: $salesDate"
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


    override fun onDestroy() {
        super.onDestroy()
        if (::tts.isInitialized) {
            tts.stop()
            tts.shutdown()
        }
    }
}