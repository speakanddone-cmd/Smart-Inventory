package com.jbs.smartinventory

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.util.Log
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.*

class DailyReportActivity : AppCompatActivity() {

    private lateinit var db: FirebaseFirestore
    private lateinit var layoutReportList: LinearLayout
    private lateinit var tts: TextToSpeech
    private lateinit var tvReportHeading: TextView
    private lateinit var tvReportListTitle: TextView
    private lateinit var storeId: String
    private lateinit var todayDate: String
    private lateinit var btnExport: Button

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LanguageManager.applySavedLanguage(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_daily_report)

        layoutReportList = findViewById(R.id.layoutReportList)
        tvReportHeading = findViewById(R.id.tvReportHeading)
        tvReportListTitle = findViewById(R.id.tvReportListTitle)
        btnExport = findViewById(R.id.btnExportDaily)

        tts = TextToSpeech(this) {
            if (it == TextToSpeech.SUCCESS) {
                tts.language = Locale.getDefault()
            }
        }

        db = FirebaseFirestore.getInstance()
        storeId = getSharedPreferences("AppPrefs", Context.MODE_PRIVATE)
            .getString("user_phone_number", "") ?: ""

        if (storeId.isEmpty()) {
            Toast.makeText(this, "Store ID not found. Please log in again.", Toast.LENGTH_LONG).show()
            finish()
            return
        }

        todayDate = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(Date())
        tvReportHeading.text = "📊 Report for $todayDate"

        btnExport.setOnClickListener {
            ExportHelper.exportReportToPdf(this, getTodayReportItems(), "Report_$todayDate")
        }

        loadTodayReport()
    }

    private fun loadTodayReport() {
        db.collection("stores").document(storeId)
            .collection("products")
            .orderBy("created_at", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .get()
            .addOnSuccessListener { result ->
                layoutReportList.removeAllViews()
                var summary = ""

                val todayList = result.filter { doc ->
                    val purchaseDate = doc.getString("purchase_date") ?: ""
                    val salesDate = doc.getString("sales_date") ?: ""
                    purchaseDate == todayDate || salesDate == todayDate
                }

                for (doc in todayList) {
                    val name = doc.getString("name") ?: continue
                    val stock = doc.getString("stock_unit") ?: "-"
                    val purchase = doc.getLong("purchase")?.toInt() ?: 0
                    val sellUnit = doc.getString("sell_unit") ?: "-"
                    val purchaseDate = doc.getString("purchase_date") ?: "--"
                    val salesDate = doc.getString("sales_date") ?: "--"

                    val card = TextView(this)
                    card.text = """
                    Name: $name
                    Stock: $stock
                    Purchased: $purchase
                    Sold: $sellUnit
                """.trimIndent()
                    card.setPadding(24, 16, 24, 16)
                    card.setBackgroundResource(android.R.drawable.dialog_holo_light_frame)
                    card.setTextColor(resources.getColor(android.R.color.black))
                    card.textSize = 16f
                    card.setLineSpacing(1f, 1.2f)

                    layoutReportList.addView(card)

                    // Prepare spoken summary
                    if (purchaseDate == todayDate || salesDate == todayDate) {
                        summary += "$name: $purchase added, $sellUnit sold. "
                    }
                }

                if (summary.isNotEmpty()) {
                    tts.speak("Today report. $summary", TextToSpeech.QUEUE_FLUSH, null, null)
                    tvReportListTitle.visibility = View.VISIBLE
                    tvReportListTitle.text = "Items added or sold today:"
                } else {
                    tvReportListTitle.text = "No activity for today"
                    tvReportListTitle.visibility = View.VISIBLE
                    tts.speak("No products added or sold today", TextToSpeech.QUEUE_FLUSH, null, null)
                }
            }
            .addOnFailureListener {
                Log.e("ReportLoad", "Failed to load report: ", it)
                Toast.makeText(this, "Failed to load report", Toast.LENGTH_SHORT).show()
            }
    }


    private fun getTodayReportItems(): List<ReportItem> {
        val items = mutableListOf<ReportItem>()
        for (i in 0 until layoutReportList.childCount) {
            val view = layoutReportList.getChildAt(i)
            if (view is TextView && view.text.contains("Name:")) {
                val lines = view.text.split("\n")
                val name = lines[0].removePrefix("Name: ").trim()
                val stock = lines[1].removePrefix("Stock: ").trim().toIntOrNull() ?: 0
                val purchase = lines.getOrNull(2)?.removePrefix("Purchased: ")?.trim()?.toIntOrNull() ?: 0
                val sell = lines.getOrNull(3)?.removePrefix("Sold: ")?.trim()?.toIntOrNull() ?: 0
                items.add(ReportItem(name, "Purchased", purchase, todayDate))
                items.add(ReportItem(name, "Sold", sell, todayDate))
            }
        }
        return items
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::tts.isInitialized) {
            tts.stop()
            tts.shutdown()
        }
    }
}
