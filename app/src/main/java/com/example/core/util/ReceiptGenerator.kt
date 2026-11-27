package com.example.core.util

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import com.example.core.config.BusinessConfig
import com.example.core.config.BusinessType
import com.example.data.datastore.AppSettings
import com.example.data.local.entity.PaymentEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

object ReceiptGenerator {

    suspend fun createReceiptPdf(
        context: Context,
        payment: PaymentEntity,
        settings: AppSettings,
        businessType: BusinessType? = BusinessType.fromKeyOrNull(settings.businessType)
    ): File = withContext(Dispatchers.IO) {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas: Canvas = page.canvas

        val bgPaint = Paint().apply { color = Color.WHITE }
        canvas.drawRect(0f, 0f, 595f, 842f, bgPaint)

        val navyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0B2A5B")
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val primaryPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E63D6")
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1F2937")
            textSize = 14f
        }
        val boldBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1F2937")
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6B7280")
            textSize = 12f
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E3E8F0")
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
        }

        // Card container
        canvas.drawRoundRect(RectF(36f, 36f, 559f, 760f), 16f, 16f, borderPaint)

        var y = 80f
        // Gym Logo if present
        settings.profile.logoPath?.let { path ->
            runCatching {
                val bmp = BitmapFactory.decodeFile(path)
                if (bmp != null) {
                    canvas.drawBitmap(bmp, null, RectF(60f, 56f, 112f, 108f), null)
                    bmp.recycle()
                }
            }
        }

        val titleX = if (settings.profile.logoPath != null) 126f else 60f
        canvas.drawText(settings.profile.name.ifBlank { "VyaparBook" }, titleX, y, navyPaint)
        y += 20f
        if (settings.profile.address.isNotBlank()) {
            canvas.drawText(settings.profile.address, titleX, y, mutedPaint)
            y += 16f
        }
        if (settings.profile.phone.isNotBlank()) {
            canvas.drawText("Ph: ${settings.profile.phone}", titleX, y, mutedPaint)
            y += 16f
        }
        if (settings.profile.gstNumber.isNotBlank()) {
            canvas.drawText("GSTIN: ${settings.profile.gstNumber}", titleX, y, mutedPaint)
            y += 16f
        }

        y = maxOf(y + 18f, 136f)
        canvas.drawLine(60f, y, 535f, y, borderPaint)
        y += 30f

        val isHi = settings.language == AppLanguage.HINDI
        canvas.drawText(if (isHi) "फीस रसीद / FEE RECEIPT" else "FEE RECEIPT", 60f, y, primaryPaint)
        canvas.drawText("#${payment.receiptNo}", 420f, y, boldBodyPaint)
        y += 28f

        fun drawRow(label: String, value: String) {
            canvas.drawText(label, 60f, y, mutedPaint)
            canvas.drawText(value, 240f, y, boldBodyPaint)
            y += 26f
        }

        val sym = settings.payment.currencySymbol
        val vocab = BusinessConfig.vocabulary(businessType ?: BusinessType.GYM)
        val personLabel = if (isHi) "${vocab.personSingularHi} (${vocab.personSingularEn})" else vocab.personSingularEn
        drawRow(if (isHi) "तारीख (Date)" else "Date", DateUtils.formatDateTime(payment.date))
        drawRow(personLabel, "${payment.memberNameSnapshot} (${payment.memberCodeSnapshot})")
        drawRow(if (isHi) "प्लान (Plan)" else "Plan", payment.planNameSnapshot.ifBlank { "-" })
        drawRow(if (isHi) "पेमेंट तरीका (Mode)" else "Payment Mode", payment.mode)
        drawRow(if (isHi) "प्राप्त राशि (Amount)" else "Amount Paid", CurrencyUtils.formatInr(payment.amount, sym))
        if (payment.discount > 0) {
            drawRow(if (isHi) "छूट (Discount)" else "Discount", CurrencyUtils.formatInr(payment.discount, sym))
        }
        if (payment.admissionFee > 0) {
            drawRow(if (isHi) "एडमिशन फीस" else "Admission Fee", CurrencyUtils.formatInr(payment.admissionFee, sym))
        }
        if (payment.gstAmount > 0) {
            drawRow("GST (${settings.payment.gstPercent.toInt()}% incl.)", CurrencyUtils.formatInr(payment.gstAmount, sym))
        }
        drawRow(
            if (isHi) "बाकी बकाया (Balance Due)" else "Balance Due",
            CurrencyUtils.formatInr(payment.balanceAfterPayment, sym)
        )
        if (payment.nextDueDateAfterPayment > 0L) {
            drawRow(
                if (isHi) "अगली ड्यू तारीख" else "Next Due Date",
                DateUtils.formatDate(payment.nextDueDateAfterPayment)
            )
        }
        if (payment.note.isNotBlank()) {
            drawRow(if (isHi) "नोट (Note)" else "Note", payment.note)
        }

        y += 20f
        canvas.drawLine(60f, y, 535f, y, borderPaint)
        y += 30f
        canvas.drawText(settings.payment.receiptFooter, 60f, y, bodyPaint)
        y += 24f
        canvas.drawText("Generated by ${settings.profile.name.ifBlank { "VyaparBook" }}", 60f, y, mutedPaint)

        doc.finishPage(page)

        val dir = File(context.cacheDir, "receipts").apply { mkdirs() }
        val file = File(dir, "Receipt_${payment.receiptNo}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        file
    }

    suspend fun createMemberStatementPdf(
        context: Context,
        memberName: String,
        memberCode: String,
        phone: String,
        planName: String,
        joinDate: Long,
        nextDueDate: Long,
        balanceDue: Double,
        payments: List<PaymentEntity>,
        settings: AppSettings,
        businessType: BusinessType? = BusinessType.fromKeyOrNull(settings.businessType)
    ): File = withContext(Dispatchers.IO) {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas: Canvas = page.canvas

        val bgPaint = Paint().apply { color = Color.WHITE }
        canvas.drawRect(0f, 0f, 595f, 842f, bgPaint)

        val navyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0B2A5B")
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val primaryPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E63D6")
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1F2937")
            textSize = 12f
        }
        val boldBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1F2937")
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6B7280")
            textSize = 11f
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E3E8F0")
            style = Paint.Style.STROKE
            strokeWidth = 1.2f
        }

        val isHi = settings.language == AppLanguage.HINDI
        val sym = settings.payment.currencySymbol
        var y = 60f

        val vocab = BusinessConfig.vocabulary(businessType ?: BusinessType.GYM)
        val headerEn = "${vocab.personSingularEn.uppercase()} FEE STATEMENT"
        val headerHi = "${vocab.personSingularHi} फीस स्टेटमेंट / $headerEn"
        canvas.drawText(settings.profile.name.ifBlank { "VyaparBook" }, 44f, y, navyPaint)
        y += 20f
        canvas.drawText(if (isHi) headerHi else headerEn, 44f, y, primaryPaint)
        y += 18f
        canvas.drawLine(44f, y, 551f, y, borderPaint)
        y += 22f

        canvas.drawText("$memberName ($memberCode)", 44f, y, boldBodyPaint)
        canvas.drawText("Ph: ${phone.ifBlank { "-" }}", 360f, y, bodyPaint)
        y += 18f
        canvas.drawText("Plan: $planName", 44f, y, bodyPaint)
        canvas.drawText("Joined: ${DateUtils.formatDate(joinDate)}", 360f, y, bodyPaint)
        y += 18f
        canvas.drawText("Next Due: ${DateUtils.formatDate(nextDueDate)}", 44f, y, bodyPaint)
        canvas.drawText("Balance Due: ${CurrencyUtils.formatInr(balanceDue, sym)}", 360f, y, boldBodyPaint)
        y += 18f
        canvas.drawLine(44f, y, 551f, y, borderPaint)
        y += 22f

        canvas.drawText("Date", 44f, y, mutedPaint)
        canvas.drawText("Receipt", 145f, y, mutedPaint)
        canvas.drawText("Mode", 250f, y, mutedPaint)
        canvas.drawText("Amount", 340f, y, mutedPaint)
        canvas.drawText("Note", 435f, y, mutedPaint)
        y += 12f
        canvas.drawLine(44f, y, 551f, y, borderPaint)
        y += 18f

        payments.take(24).forEach { p ->
            canvas.drawText(DateUtils.formatDate(p.date), 44f, y, bodyPaint)
            canvas.drawText(p.receiptNo, 145f, y, bodyPaint)
            canvas.drawText(p.mode, 250f, y, bodyPaint)
            canvas.drawText(CurrencyUtils.formatInr(p.amount, sym), 340f, y, boldBodyPaint)
            canvas.drawText(p.note.take(18), 435f, y, mutedPaint)
            y += 20f
        }

        if (payments.isEmpty()) {
            canvas.drawText("No payments recorded.", 44f, y, mutedPaint)
        }

        doc.finishPage(page)
        val dir = File(context.cacheDir, "statements").apply { mkdirs() }
        val file = File(dir, "Statement_${memberCode}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        file
    }

    suspend fun createCollectionReportPdf(
        context: Context,
        periodTitle: String,
        summaryLines: List<Pair<String, String>>,
        payments: List<PaymentEntity>,
        settings: AppSettings
    ): File = withContext(Dispatchers.IO) {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas: Canvas = page.canvas

        canvas.drawRect(0f, 0f, 595f, 842f, Paint().apply { color = Color.WHITE })

        val navyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0B2A5B")
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val primaryPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E63D6")
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1F2937")
            textSize = 12f
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1F2937")
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6B7280")
            textSize = 11f
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E3E8F0")
            style = Paint.Style.STROKE
            strokeWidth = 1.2f
        }

        val sym = settings.payment.currencySymbol
        var y = 58f
        canvas.drawText(settings.profile.name.ifBlank { "VyaparBook" }, 44f, y, navyPaint)
        y += 20f
        canvas.drawText("COLLECTION & SUMMARY REPORT • $periodTitle", 44f, y, primaryPaint)
        y += 14f
        canvas.drawText("Generated: ${DateUtils.formatDateTime(System.currentTimeMillis())}", 44f, y, mutedPaint)
        y += 14f
        canvas.drawLine(44f, y, 551f, y, borderPaint)
        y += 22f

        summaryLines.forEach { (k, v) ->
            canvas.drawText(k, 44f, y, mutedPaint)
            canvas.drawText(v, 310f, y, boldPaint)
            y += 20f
        }

        y += 8f
        canvas.drawLine(44f, y, 551f, y, borderPaint)
        y += 22f
        canvas.drawText("Transactions (${payments.size})", 44f, y, primaryPaint)
        y += 18f

        payments.take(22).forEach { p ->
            canvas.drawText(DateUtils.formatDate(p.date), 44f, y, bodyPaint)
            canvas.drawText(p.memberNameSnapshot.take(20), 135f, y, bodyPaint)
            canvas.drawText(p.mode, 320f, y, mutedPaint)
            canvas.drawText(CurrencyUtils.formatInr(p.amount, sym), 410f, y, boldPaint)
            y += 19f
        }

        doc.finishPage(page)
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val file = File(dir, "VyaparBook_Report_${System.currentTimeMillis()}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        file
    }

    fun getUriForFile(context: Context, file: File): Uri {
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun shareFile(context: Context, file: File, mimeType: String, title: String, targetPackage: String? = null) {
        val uri = getUriForFile(context, file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (targetPackage != null) setPackage(targetPackage)
        }
        context.startActivity(Intent.createChooser(intent, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun printPdfFile(context: Context, pdfFile: File, jobName: String) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback?,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(pdfFile.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .build()
                callback?.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor?,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback?
            ) {
                runCatching {
                    FileInputStream(pdfFile).use { input ->
                        FileOutputStream(destination?.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                }.onFailure {
                    callback?.onWriteFailed(it.message)
                }
            }
        }
        printManager.print(jobName, adapter, null)
    }
}
