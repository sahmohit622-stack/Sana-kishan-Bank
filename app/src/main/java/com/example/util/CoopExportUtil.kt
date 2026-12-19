package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.*
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.DayBookEntity
import com.example.data.LoanEntity
import com.example.data.MemberEntity
import java.io.File
import java.io.FileOutputStream

data class ReceiptPrintModel(
  val receiptNo: String,
  val date: String,
  val type: String,
  val memberName: String,
  val membershipNo: String,
  val mobile: String,
  val address: String,
  val amount: Double,
  val particulars: String,
  val presidentName: String,
  val treasurerName: String,
  val receivedBy: String = treasurerName,
  val coopName: String = "Sana Kishan Krishi Sahakari Sanstha Ltd",
  val coopAddress: String = "Pheta-01, Triveni, Bara",
  val contactInfo: String = "9845311121 / 9804200591",
  val regNo: String = "142/065/066"
)

object CoopExportUtil {

  fun formatNepaliCurrency(amt: Double): String {
    return "रू %,.0f".format(amt)
  }

  fun numberToWords(amount: Double): String {
    val amt = amount.toLong()
    if (amt == 0L) return "शून्य रुपैयाँ मात्र"
    return "NPR %,.0f Rupees Only".format(amount)
  }

  private fun getLogoBitmap(context: Context, targetSize: Int): Bitmap? {
    return try {
      val raw = BitmapFactory.decodeResource(context.resources, R.drawable.sana_kishan_official_1791108395819)
      if (raw != null) {
        Bitmap.createScaledBitmap(raw, targetSize, targetSize, true)
      } else null
    } catch (e: Exception) {
      null
    }
  }

  // -------------------------------------------------------------
  // GENERATE RECEIPT PDF (with official logo)
  // -------------------------------------------------------------
  fun generateReceiptPdf(context: Context, receipt: ReceiptPrintModel): File? {
    try {
      val document = PdfDocument()
      val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4
      val page = document.startPage(pageInfo)
      val canvas = page.canvas
      val paint = Paint()

      // Header Background
      paint.color = Color.rgb(22, 60, 22)
      canvas.drawRect(0f, 0f, 595f, 100f, paint)

      // Official Emblem Logo
      val logo = getLogoBitmap(context, 74)
      if (logo != null) {
        canvas.drawBitmap(logo, 20f, 13f, null)
      }

      // Header Title & Contact
      paint.color = Color.WHITE
      paint.textSize = 17f
      paint.isFakeBoldText = true
      canvas.drawText(receipt.coopName, 105f, 38f, paint)

      paint.textSize = 11f
      paint.isFakeBoldText = false
      canvas.drawText("साना किसान कृषि सहकारी • ${receipt.coopAddress}", 105f, 58f, paint)
      canvas.drawText("Contact: ${receipt.contactInfo} | Regd. No: ${receipt.regNo}", 105f, 76f, paint)

      // Receipt Type Badge
      paint.color = Color.rgb(238, 248, 238)
      canvas.drawRect(30f, 115f, 565f, 155f, paint)

      paint.color = Color.rgb(20, 80, 20)
      paint.textSize = 14f
      paint.isFakeBoldText = true
      canvas.drawText(receipt.type, 45f, 140f, paint)

      // Receipt Metadata
      paint.color = Color.BLACK
      paint.textSize = 11f
      paint.isFakeBoldText = false
      canvas.drawText("Receipt / Voucher No: ${receipt.receiptNo}", 45f, 180f, paint)
      canvas.drawText("Date & Time: ${receipt.date}", 360f, 180f, paint)

      // Member Details Box
      paint.color = Color.rgb(248, 248, 248)
      canvas.drawRect(30f, 200f, 565f, 320f, paint)

      paint.color = Color.BLACK
      paint.textSize = 12f
      paint.isFakeBoldText = true
      canvas.drawText("Member Information (सदस्य विवरण):", 45f, 225f, paint)

      paint.textSize = 11f
      paint.isFakeBoldText = false
      canvas.drawText("Full Name: ${receipt.memberName}", 45f, 250f, paint)
      canvas.drawText("Membership No: ${receipt.membershipNo}", 360f, 250f, paint)
      canvas.drawText("Address: ${receipt.address}", 45f, 275f, paint)
      canvas.drawText("Mobile: ${receipt.mobile}", 360f, 275f, paint)
      canvas.drawText("Particulars: ${receipt.particulars}", 45f, 300f, paint)

      // Amount Box
      paint.color = Color.rgb(235, 245, 235)
      canvas.drawRect(30f, 340f, 565f, 410f, paint)

      paint.color = Color.rgb(10, 100, 10)
      paint.textSize = 16f
      paint.isFakeBoldText = true
      canvas.drawText("Total Amount: रू %,.2f".format(receipt.amount), 45f, 375f, paint)

      paint.color = Color.DKGRAY
      paint.textSize = 11f
      paint.isFakeBoldText = false
      canvas.drawText("In Words: ${numberToWords(receipt.amount)}", 45f, 395f, paint)

      // Signatures
      paint.color = Color.BLACK
      paint.textSize = 11f
      paint.isFakeBoldText = true

      // Left: Chairperson / अध्यक्ष
      canvas.drawLine(45f, 520f, 200f, 520f, paint)
      canvas.drawText("अध्यक्ष (President)", 45f, 540f, paint)
      paint.isFakeBoldText = false
      canvas.drawText(receipt.presidentName, 45f, 558f, paint)

      // Right: Treasurer / कोषाध्यक्ष
      paint.isFakeBoldText = true
      canvas.drawLine(380f, 520f, 535f, 520f, paint)
      canvas.drawText("कोषाध्यक्ष (Treasurer)", 380f, 540f, paint)
      paint.isFakeBoldText = false
      canvas.drawText(if (receipt.treasurerName.isNotBlank()) receipt.treasurerName else "—", 380f, 558f, paint)

      // Issued / Certified By
      paint.color = Color.DKGRAY
      paint.textSize = 10f
      val certText = if (receipt.treasurerName.isNotBlank()) "प्रमाणित: ${receipt.presidentName} (अध्यक्ष) • ${receipt.treasurerName} (कोषाध्यक्ष)" else "प्रमाणित: ${receipt.presidentName} (अध्यक्ष)"
      canvas.drawText(certText, 45f, 585f, paint)

      // Footer
      paint.color = Color.GRAY
      paint.textSize = 10f
      canvas.drawText("${receipt.coopName}, ${receipt.coopAddress} • Created by NepaSoft Tech", 80f, 620f, paint)

      document.finishPage(page)

      val cacheDir = File(context.cacheDir, "receipts")
      if (!cacheDir.exists()) cacheDir.mkdirs()
      val file = File(cacheDir, "${receipt.receiptNo}.pdf")
      val outputStream = FileOutputStream(file)
      document.writeTo(outputStream)
      document.close()
      outputStream.close()
      return file
    } catch (e: Exception) {
      e.printStackTrace()
      return null
    }
  }

  // -------------------------------------------------------------
  // GENERATE SHAREABLE RECEIPT IMAGE (PNG)
  // -------------------------------------------------------------
  fun generateReceiptImage(context: Context, receipt: ReceiptPrintModel): File? {
    try {
      val width = 900
      val height = 1100
      val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
      val canvas = Canvas(bitmap)
      val paint = Paint(Paint.ANTI_ALIAS_FLAG)

      // Background
      canvas.drawColor(Color.WHITE)

      // Header Banner
      paint.color = Color.rgb(22, 60, 22)
      canvas.drawRect(0f, 0f, width.toFloat(), 150f, paint)

      // Logo
      val logo = getLogoBitmap(context, 110)
      if (logo != null) {
        canvas.drawBitmap(logo, 30f, 20f, null)
      }

      // Title & Address
      paint.color = Color.WHITE
      paint.textSize = 26f
      paint.isFakeBoldText = true
      canvas.drawText(receipt.coopName, 160f, 58f, paint)

      paint.textSize = 16f
      paint.isFakeBoldText = false
      canvas.drawText("साना किसान कृषि सहकारी संस्था • ${receipt.coopAddress}", 160f, 90f, paint)
      canvas.drawText("Contact: ${receipt.contactInfo}", 160f, 120f, paint)

      // Receipt Type Banner
      paint.color = Color.rgb(238, 248, 238)
      canvas.drawRect(40f, 175f, width - 40f, 235f, paint)

      paint.color = Color.rgb(20, 90, 20)
      paint.textSize = 22f
      paint.isFakeBoldText = true
      canvas.drawText(receipt.type, 60f, 215f, paint)

      // Receipt Meta
      paint.color = Color.BLACK
      paint.textSize = 17f
      paint.isFakeBoldText = false
      canvas.drawText("Receipt / Voucher No: ${receipt.receiptNo}", 60f, 275f, paint)
      canvas.drawText("Date: ${receipt.date}", width - 360f, 275f, paint)

      // Member Card
      paint.color = Color.rgb(246, 248, 246)
      canvas.drawRoundRect(40f, 305f, width - 40f, 490f, 16f, 16f, paint)

      paint.color = Color.BLACK
      paint.textSize = 18f
      paint.isFakeBoldText = true
      canvas.drawText("सदस्य विवरण (Member Information):", 60f, 345f, paint)

      paint.textSize = 16f
      paint.isFakeBoldText = false
      canvas.drawText("नाम: ${receipt.memberName}", 60f, 385f, paint)
      canvas.drawText("सदस्यता नं: ${receipt.membershipNo}", width - 360f, 385f, paint)
      canvas.drawText("ठेगाना: ${receipt.address}", 60f, 425f, paint)
      canvas.drawText("मोबाइल: ${receipt.mobile}", width - 360f, 425f, paint)
      canvas.drawText("विवरण: ${receipt.particulars}", 60f, 465f, paint)

      // Amount Box
      paint.color = Color.rgb(230, 245, 230)
      canvas.drawRoundRect(40f, 520f, width - 40f, 630f, 16f, 16f, paint)

      paint.color = Color.rgb(10, 110, 10)
      paint.textSize = 26f
      paint.isFakeBoldText = true
      canvas.drawText("जम्मा रकम: रू %,.2f".format(receipt.amount), 60f, 570f, paint)

      paint.color = Color.DKGRAY
      paint.textSize = 16f
      paint.isFakeBoldText = false
      canvas.drawText("अक्षरेपी: ${numberToWords(receipt.amount)}", 60f, 605f, paint)

      // Signatures
      paint.color = Color.BLACK
      paint.textSize = 17f
      paint.isFakeBoldText = true

      // Left: अध्यक्ष
      canvas.drawLine(60f, 800f, 320f, 800f, paint)
      canvas.drawText("अध्यक्ष (President)", 60f, 835f, paint)
      paint.isFakeBoldText = false
      canvas.drawText(receipt.presidentName, 60f, 865f, paint)

      // Right: कोषाध्यक्ष
      paint.isFakeBoldText = true
      canvas.drawLine(width - 340f, 800f, width - 60f, 800f, paint)
      canvas.drawText("कोषाध्यक्ष (Treasurer)", width - 340f, 835f, paint)
      paint.isFakeBoldText = false
      canvas.drawText(if (receipt.treasurerName.isNotBlank()) receipt.treasurerName else "—", width - 340f, 865f, paint)

      // Footer
      paint.color = Color.GRAY
      paint.textSize = 15f
      canvas.drawText("${receipt.coopName}, ${receipt.coopAddress} • Created by NepaSoft Tech", 120f, 990f, paint)

      val cacheDir = File(context.cacheDir, "receipt_images")
      if (!cacheDir.exists()) cacheDir.mkdirs()
      val file = File(cacheDir, "${receipt.receiptNo}.png")
      val outputStream = FileOutputStream(file)
      bitmap.compress(Bitmap.CompressFormat.PNG, 100, outputStream)
      outputStream.flush()
      outputStream.close()
      return file
    } catch (e: Exception) {
      e.printStackTrace()
      return null
    }
  }

  // -------------------------------------------------------------
  // SHARE VIA WHATSAPP (Formatted text + attached PDF/Image)
  // -------------------------------------------------------------
  fun shareReceiptToWhatsApp(context: Context, receipt: ReceiptPrintModel) {
    val treasurerLine = if (receipt.treasurerName.isNotBlank()) "\n      *कोषाध्यक्ष (Treasurer):* ${receipt.treasurerName}" else ""
    val shareText = """
      *📜 ${receipt.coopName}*
      *Location: ${receipt.coopAddress}*
      *Contact: ${receipt.contactInfo}*
      -------------------------------------
      *${receipt.type}*
      *Receipt No:* ${receipt.receiptNo}
      *Date:* ${receipt.date}
      *Member:* ${receipt.memberName} (${receipt.membershipNo})
      *Mobile:* ${receipt.mobile}
      *Particulars:* ${receipt.particulars}
      *Amount:* रू %,.2f
      -------------------------------------
      *अध्यक्ष (President):* ${receipt.presidentName}$treasurerLine
      -------------------------------------
      _Created by NepaSoft Tech_
    """.trimIndent()

    val file = generateReceiptImage(context, receipt) ?: generateReceiptPdf(context, receipt)
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
      type = if (file?.name?.endsWith(".png") == true) "image/png" else "application/pdf"
      putExtra(Intent.EXTRA_TEXT, shareText)
      if (file != null) {
        val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
      setPackage("com.whatsapp")
    }

    try {
      context.startActivity(sendIntent)
    } catch (e: Exception) {
      val chooser = Intent.createChooser(sendIntent.apply { setPackage(null) }, "Share Receipt to WhatsApp / Apps")
      context.startActivity(chooser)
    }
  }

  fun shareReceiptAsImage(context: Context, receipt: ReceiptPrintModel) {
    val file = generateReceiptImage(context, receipt)
    if (file != null) {
      val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
      val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_TEXT, "Sana Kishan Krishi Sahakari Sanstha Ltd, Pheta-01, Triveni - ${receipt.type} (${receipt.receiptNo})")
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
      context.startActivity(Intent.createChooser(sendIntent, "Share Receipt Image"))
    }
  }

  fun downloadPdfFile(context: Context, receipt: ReceiptPrintModel) {
    val file = generateReceiptPdf(context, receipt)
    if (file != null) {
      com.example.ui.components.AppNotificationHub.showNotification(
        com.example.ui.components.NotificationMessages.RECEIPT,
        com.example.ui.components.GlobalNotificationType.SUCCESS
      )
      val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
      val viewIntent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "application/pdf")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
      try {
        context.startActivity(viewIntent)
      } catch (e: Exception) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
          type = "application/pdf"
          putExtra(Intent.EXTRA_STREAM, uri)
          addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(sendIntent, "Open or Save PDF"))
      }
    }
  }

  // -------------------------------------------------------------
  // EXPORT ALL MEMBERS DIRECTORY PDF (with official logo)
  // -------------------------------------------------------------
  fun exportMemberDirectoryPdf(context: Context, members: List<MemberEntity>): File? {
    try {
      val document = PdfDocument()
      val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
      val page = document.startPage(pageInfo)
      val canvas = page.canvas
      val paint = Paint()

      paint.color = Color.rgb(22, 60, 22)
      canvas.drawRect(0f, 0f, 595f, 90f, paint)

      val logo = getLogoBitmap(context, 70)
      if (logo != null) {
        canvas.drawBitmap(logo, 20f, 10f, null)
      }

      paint.color = Color.WHITE
      paint.textSize = 16f
      paint.isFakeBoldText = true
      canvas.drawText("Sana Kishan Krishi Sahakari Sanstha Ltd", 100f, 35f, paint)
      paint.textSize = 11f
      paint.isFakeBoldText = false
      canvas.drawText("Pheta-01, Triveni, Bara | Contact: 9845311121 / 9804200591", 100f, 55f, paint)
      canvas.drawText("All Members Directory (${members.size} Members)", 100f, 72f, paint)

      var y = 120f
      paint.color = Color.BLACK
      paint.textSize = 10f

      members.take(25).forEachIndexed { i, m ->
        paint.color = if (i % 2 == 0) Color.rgb(245, 245, 245) else Color.WHITE
        canvas.drawRect(30f, y - 14f, 565f, y + 14f, paint)

        paint.color = Color.BLACK
        paint.isFakeBoldText = true
        canvas.drawText("${i + 1}. ${m.fullName}", 35f, y, paint)
        paint.isFakeBoldText = false
        canvas.drawText(m.membershipNumber, 200f, y, paint)
        canvas.drawText("Mobile: ${m.mobile}", 310f, y, paint)
        canvas.drawText("Cit: ${m.citizenshipNo}", 440f, y, paint)

        y += 26f
      }

      paint.color = Color.GRAY
      paint.textSize = 9f
      canvas.drawText("Sana Kishan Krishi Sahakari Sanstha Ltd, Pheta-01, Triveni • Created by NepaSoft Tech", 120f, 820f, paint)

      document.finishPage(page)
      val cacheDir = File(context.cacheDir, "reports")
      if (!cacheDir.exists()) cacheDir.mkdirs()
      val file = File(cacheDir, "Members_Directory_Report.pdf")
      val outputStream = FileOutputStream(file)
      document.writeTo(outputStream)
      document.close()
      outputStream.close()
      return file
    } catch (e: Exception) {
      e.printStackTrace()
      return null
    }
  }

  // -------------------------------------------------------------
  // EXPORT AUDIT REPORT PDF (with official logo)
  // -------------------------------------------------------------
  fun exportAuditReportPdf(context: Context, daybook: List<DayBookEntity>, loans: List<LoanEntity>): File? {
    try {
      val document = PdfDocument()
      val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
      val page = document.startPage(pageInfo)
      val canvas = page.canvas
      val paint = Paint()

      paint.color = Color.rgb(22, 60, 22)
      canvas.drawRect(0f, 0f, 595f, 90f, paint)

      val logo = getLogoBitmap(context, 70)
      if (logo != null) {
        canvas.drawBitmap(logo, 20f, 10f, null)
      }

      paint.color = Color.WHITE
      paint.textSize = 16f
      paint.isFakeBoldText = true
      canvas.drawText("Sana Kishan Krishi Sahakari Sanstha Ltd", 100f, 35f, paint)
      paint.textSize = 11f
      paint.isFakeBoldText = false
      canvas.drawText("12-Months Financial Statement & Audit Report • Pheta-01, Triveni, Bara", 100f, 55f, paint)
      canvas.drawText("Contact: 9845311121 / 9804200591", 100f, 72f, paint)

      val totalIn = daybook.filter { it.entryType == "CASH_IN" }.sumOf { it.amount }
      val totalOut = daybook.filter { it.entryType == "CASH_OUT" }.sumOf { it.amount }
      val netBalance = totalIn - totalOut

      paint.color = Color.rgb(240, 245, 240)
      canvas.drawRect(30f, 105f, 565f, 180f, paint)

      paint.color = Color.BLACK
      paint.textSize = 11f
      paint.isFakeBoldText = true
      canvas.drawText("Financial Position Summary:", 45f, 125f, paint)
      paint.isFakeBoldText = false
      canvas.drawText("Total Cash Inflow (बचत तथा किस्ता): रू %,.2f".format(totalIn), 45f, 145f, paint)
      canvas.drawText("Total Cash Outflow (ऋण तथा खर्च): रू %,.2f".format(totalOut), 45f, 165f, paint)
      paint.isFakeBoldText = true
      canvas.drawText("Net Cash Reserve (मौज्दात): रू %,.2f".format(netBalance), 320f, 145f, paint)
      canvas.drawText("Active Loan Portfolio: रू %,.2f".format(loans.sumOf { it.approvedAmount }), 320f, 165f, paint)

      var y = 215f
      paint.color = Color.BLACK
      paint.textSize = 10f
      paint.isFakeBoldText = true
      canvas.drawText("Recent Day Book Physical Cash Register Audit Trail:", 30f, 200f, paint)

      daybook.take(18).forEachIndexed { i, entry ->
        val isCashIn = entry.entryType == "CASH_IN"
        paint.color = if (i % 2 == 0) Color.rgb(248, 248, 248) else Color.WHITE
        canvas.drawRect(30f, y - 12f, 565f, y + 12f, paint)

        paint.color = Color.BLACK
        paint.isFakeBoldText = false
        canvas.drawText("${entry.date} | ${entry.voucherNo}", 35f, y, paint)
        canvas.drawText(entry.category, 160f, y, paint)
        canvas.drawText(entry.memberName, 300f, y, paint)

        paint.color = if (isCashIn) Color.rgb(0, 120, 0) else Color.rgb(180, 0, 0)
        paint.isFakeBoldText = true
        canvas.drawText("${if (isCashIn) "+" else "-"}रू %,.0f".format(entry.amount), 470f, y, paint)

        y += 24f
      }

      paint.color = Color.GRAY
      paint.textSize = 9f
      canvas.drawText("Sana Kishan Krishi Sahakari Sanstha Ltd, Pheta-01, Triveni • Created by NepaSoft Tech", 110f, 820f, paint)

      document.finishPage(page)
      val cacheDir = File(context.cacheDir, "reports")
      if (!cacheDir.exists()) cacheDir.mkdirs()
      val file = File(cacheDir, "Annual_Audit_Report.pdf")
      val outputStream = FileOutputStream(file)
      document.writeTo(outputStream)
      document.close()
      outputStream.close()
      return file
    } catch (e: Exception) {
      e.printStackTrace()
      return null
    }
  }
}
