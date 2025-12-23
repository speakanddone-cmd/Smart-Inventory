// ✅ Updated ExportHelper.kt with public Downloads folder and optional PDF open
package com.jbs.smartinventory

import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Environment
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.*

object ExportHelper {

    fun exportReportToPdf(context: Context, reportList: List<ReportItem>, fileName: String) {
        val pdfDocument = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4 size
        val page = pdfDocument.startPage(pageInfo)
        val canvas = page.canvas
        val paint = Paint()

        paint.textSize = 16f
        paint.isFakeBoldText = true
        canvas.drawText("📄 Inventory Report", 230f, 50f, paint)

        paint.textSize = 12f
        paint.isFakeBoldText = false
        var y = 100f

        paint.textAlign = Paint.Align.LEFT
        canvas.drawText("📌 Product", 40f, y, paint)
        canvas.drawText("📋 Action", 170f, y, paint)
        canvas.drawText("📊 Qty", 300f, y, paint)
        canvas.drawText("📅 Date", 400f, y, paint)

        y += 20
        for (item in reportList) {
            canvas.drawText(item.productName, 40f, y, paint)
            canvas.drawText(item.action, 170f, y, paint)
            canvas.drawText(item.quantity.toString(), 300f, y, paint)
            canvas.drawText(item.date, 400f, y, paint)
            y += 20f
            if (y > 800f) break // avoid overflow
        }

        pdfDocument.finishPage(page)

        try {
            val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            if (!dir.exists()) dir.mkdirs()
            val file = File(dir, "${fileName}_${getCurrentDate()}.pdf")
            val outputStream = FileOutputStream(file)
            pdfDocument.writeTo(outputStream)
            Toast.makeText(context, "PDF saved to Downloads: ${file.name}", Toast.LENGTH_SHORT).show()

            // 🔓 Optional: Open the PDF directly
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
            val intent = Intent(Intent.ACTION_VIEW)
            intent.setDataAndType(uri, "application/pdf")
            intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_GRANT_READ_URI_PERMISSION
            context.startActivity(Intent.createChooser(intent, "Open PDF"))

        } catch (e: Exception) {
            Toast.makeText(context, "Error saving PDF: ${e.message}", Toast.LENGTH_LONG).show()
        } finally {
            pdfDocument.close()
        }
    }

    private fun getCurrentDate(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        return sdf.format(Date())
    }
}
