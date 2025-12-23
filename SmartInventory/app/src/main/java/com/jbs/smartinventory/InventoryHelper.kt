package com.jbs.smartinventory

import android.content.Context
import android.speech.tts.TextToSpeech
import android.widget.Toast
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import java.text.SimpleDateFormat
import java.util.*

object InventoryHelper {

    fun parseAndUpdate(
        context: Context,
        db: FirebaseFirestore,
        tts: TextToSpeech,
        command: String,
        storeName: String
    ) {
        val parts = command.split(" ")
        if (parts.size >= 3) {
            val action = parts[0].lowercase(Locale.getDefault())
            val quantity = parts[1].toIntOrNull()
            val itemName = parts.subList(2, parts.size).joinToString(" ").replaceFirstChar { it.uppercase() }

            if (quantity == null) {
                Toast.makeText(context, "Invalid quantity", Toast.LENGTH_SHORT).show()
                return
            }

            val docRef = db.collection("inventory_$storeName").document(itemName)
            val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())

            docRef.get().addOnSuccessListener { doc ->
                val currentStock = doc.getLong("stock") ?: 0
                val purchases = (doc.get("purchases") as? List<String>)?.toMutableList() ?: mutableListOf()
                val sales = (doc.get("sales") as? List<String>)?.toMutableList() ?: mutableListOf()

                val newStock = if (action == "add") currentStock + quantity else (currentStock - quantity).coerceAtLeast(0)

                when (action) {
                    "add" -> {
                        purchases.add(0, today)
                        if (purchases.size > 2) purchases.removeLast()
                    }
                    "sell" -> {
                        sales.add(0, today)
                        if (sales.size > 2) sales.removeLast()
                    }
                    else -> {
                        Toast.makeText(context, "Unknown action: $action", Toast.LENGTH_SHORT).show()
                        return@addOnSuccessListener
                    }
                }

                val updateMap = hashMapOf(
                    "name" to itemName,
                    "stock" to newStock,
                    "purchases" to purchases,
                    "sales" to sales
                )

                docRef.set(updateMap, SetOptions.merge()).addOnSuccessListener {
                    val confirmation = "$quantity $itemName ${if (action == "add") "added" else "sold"}"
                    Toast.makeText(context, confirmation, Toast.LENGTH_SHORT).show()
                    tts.speak(confirmation, TextToSpeech.QUEUE_FLUSH, null, null)
                }.addOnFailureListener {
                    Toast.makeText(context, "Error updating item", Toast.LENGTH_LONG).show()
                }

            }.addOnFailureListener {
                Toast.makeText(context, "Error retrieving item", Toast.LENGTH_LONG).show()
            }
        } else {
            Toast.makeText(context, "Invalid command format", Toast.LENGTH_SHORT).show()
        }
    }
}
