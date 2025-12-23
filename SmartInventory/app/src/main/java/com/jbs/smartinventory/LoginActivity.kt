package com.jbs.smartinventory

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.firestore.FirebaseFirestore

class LoginActivity : AppCompatActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LanguageManager.applySavedLanguage(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("AppPrefs", Context.MODE_PRIVATE)
        val storedPhone = prefs.getString("user_phone_number", null)

        // ✅ Skip login if already stored
        if (!storedPhone.isNullOrEmpty()) {
            StoreManager.selectedStore = storedPhone
            startActivity(Intent(this, MainActivity::class.java))
            finish()
            return
        }

        setContentView(R.layout.activity_login)

        val phoneInput = findViewById<EditText>(R.id.editPhoneNumber)
        val continueBtn = findViewById<Button>(R.id.btnContinueLogin)

        continueBtn.setOnClickListener {
            val phone = phoneInput.text.toString().trim()

            if (phone.length != 10) {
                Toast.makeText(this, "Enter valid 10-digit phone number", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            // ✅ Save once
            prefs.edit().putString("user_phone_number", phone).apply()
            StoreManager.selectedStore = phone

            // ✅ Optionally store in Firestore
            val db = FirebaseFirestore.getInstance()
            val user = hashMapOf("phone" to phone, "login_time" to System.currentTimeMillis())
            db.collection("users").document(phone).set(user)

            // ✅ Go to main screen
            startActivity(Intent(this, MainActivity::class.java))
            finish()
        }
    }
}
