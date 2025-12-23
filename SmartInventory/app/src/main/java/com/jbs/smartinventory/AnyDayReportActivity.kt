package com.jbs.smartinventory

import android.Manifest
import android.app.DatePickerDialog
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.util.Log
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.*

class AnyDayReportActivity : AppCompatActivity() {

    private lateinit var reportContainer: LinearLayout
    private lateinit var btnPickDate: Button
    private lateinit var btnExportPdf: Button
    private lateinit var txtSelectedDate: TextView
    private lateinit var tts: TextToSpeech
    private lateinit var db: FirebaseFirestore
    private lateinit var storeId: String
    private var selectedDate: String = ""
    private val reportList: MutableList<ReportItem> = mutableListOf()

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LanguageManager.applySavedLanguage(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_any_day_report)

        reportContainer = findViewById(R.id.recyclerViewAnyReportContainer)
        btnPickDate = findViewById(R.id.btnPickDate)
        btnExportPdf = findViewById(R.id.btnExportPdf)
        txtSelectedDate = findViewById(R.id.txtSelectedDate)

        db = FirebaseFirestore.getInstance()
        storeId = getSharedPreferences("AppPrefs", Context.MODE_PRIVATE)
            .getString("user_phone_number", "") ?: ""

        if (storeId.isEmpty()) {
            Toast.makeText(this, "Store ID not found. Please log in again.", Toast.LENGTH_LONG).show()
            finish()
            return
        }

        tts = TextToSpeech(this) {
            if (it == TextToSpeech.SUCCESS) {
                tts.language = Locale.getDefault()
            }
        }

        btnPickDate.setOnClickListener { showDatePicker() }

        btnExportPdf.setOnClickListener {
            if (reportList.isNotEmpty()) {
                handleExportPermission()
            } else {
                Toast.makeText(this, "No data to export", Toast.LENGTH_SHORT).show()
                speak("Please pick a date first")
            }
        }
    }

    private fun showDatePicker() {
        val calendar = Calendar.getInstance()
        val datePicker = DatePickerDialog(
            this,
            { _, year, month, dayOfMonth ->
                val pickedDate = Calendar.getInstance()
                pickedDate.set(year, month, dayOfMonth)
                val sdf = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault())
                selectedDate = sdf.format(pickedDate.time)
                txtSelectedDate.text = "Selected: $selectedDate"
                speak("Showing report for $selectedDate")
                loadDataForDate(selectedDate)
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH)
        )
        datePicker.show()
    }

    private fun loadDataForDate(date: String) {
        val collection = db.collection("stores").document(storeId).collection("products")

        collection.get().addOnSuccessListener { snapshot ->
            val tempList = mutableListOf<ReportItem>()
            reportContainer.removeAllViews()

            for (doc in snapshot) {
                val name = doc.getString("name") ?: ""
                val purchaseDate = doc.getString("purchase_date") ?: ""
                val salesDate = doc.getString("sales_date") ?: ""
                val purchaseQty = (doc.getLong("purchase") ?: 0L).toInt()
                val sellQty = (doc.getLong("sell") ?: 0L).toInt()

                if (purchaseDate == date && purchaseQty > 0) {
                    tempList.add(ReportItem(name, "Purchased", purchaseQty, purchaseDate))
                }
                if (salesDate == date && sellQty > 0) {
                    tempList.add(ReportItem(name, "Sold", sellQty, salesDate))
                }
            }

            // Sort by time (most recent first)
            reportList.clear()
            reportList.addAll(tempList.sortedByDescending {
                SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).parse(it.date)?.time ?: 0L
            })

            if (reportList.isEmpty()) {
                Toast.makeText(this, "No records for $date", Toast.LENGTH_SHORT).show()
                speak("No items found for $date")
                return@addOnSuccessListener
            }

            for (item in reportList) {
                val card = TextView(this)
                card.text = "Name: ${item.productName}\nAction: ${item.action}\nQty: ${item.quantity}\nDate: ${item.date}"
                card.setPadding(24, 16, 24, 16)
                card.setBackgroundResource(android.R.drawable.dialog_holo_light_frame)
                card.setTextColor(resources.getColor(android.R.color.black))
                card.textSize = 16f
                card.setLineSpacing(1f, 1.2f)
                reportContainer.addView(card)
            }
        }.addOnFailureListener {
            Toast.makeText(this, "Failed to load report", Toast.LENGTH_SHORT).show()
            Log.e("AnyDayReport", "Failed to load: ", it)
        }
    }

    private fun handleExportPermission() {
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.Q) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE)
                != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE),
                    100
                )
            } else {
                ExportHelper.exportReportToPdf(this, reportList, "Report_$selectedDate")
            }
        } else {
            ExportHelper.exportReportToPdf(this, reportList, "Report_$selectedDate")
        }
    }

    private fun speak(text: String) {
        if (::tts.isInitialized) {
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, null)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::tts.isInitialized) tts.shutdown()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 100 && grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            ExportHelper.exportReportToPdf(this, reportList, "Report_$selectedDate")
        } else {
            Toast.makeText(this, "Storage permission denied", Toast.LENGTH_SHORT).show()
        }
    }
}
