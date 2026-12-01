package com.example.data.backup

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.data.local.DebtDirection
import com.example.data.local.FinanceEntryEntity
import com.example.data.local.FinanceEntryType
import com.example.data.local.PaymentEntity
import com.example.data.local.StationSettings
import com.example.data.local.SubscriberEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class MonthlyFinancePdfPayload(
    val stationName: String,
    val currencyLabel: String,
    val month: Int,
    val year: Int,
    val revenues: List<FinanceEntryEntity>,
    val legacyPayments: List<PaymentEntity>,
    val expenses: List<FinanceEntryEntity>,
    val debts: List<FinanceEntryEntity>,
    val subscribers: List<SubscriberEntity>
)

object FinancePdfGenerator {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_H = 34f
    private const val MARGIN_TOP = 36f
    private const val MARGIN_BOTTOM = 42f
    private val CONTENT_WIDTH = (PAGE_WIDTH - MARGIN_H * 2).toInt()

    private fun formatNum(value: Double, currency: String): String {
        val nf = NumberFormat.getNumberInstance(Locale.US).apply {
            maximumFractionDigits = if (value % 1.0 == 0.0) 0 else 2
        }
        return "${nf.format(value)} $currency"
    }

    private fun formatDate(millis: Long): String {
        return SimpleDateFormat("yyyy/MM/dd", Locale.US).format(Date(millis))
    }

    private fun buildStaticLayout(text: String, paint: TextPaint, width: Int): StaticLayout {
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(10))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(2f, 1.05f)
            .setIncludePad(false)
            .build()
    }

    private fun createPdfBytes(payload: MonthlyFinancePdfPayload): ByteArray {
        val pdf = PdfDocument()
        var pageNumber = 1
        var pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
        var page = pdf.startPage(pageInfo)
        var canvas = page.canvas
        var y = MARGIN_TOP

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0A4A6B")
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#425466")
            textSize = 11f
        }
        val sectionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0A4A6B")
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1B2533")
            textSize = 10.5f
        }
        val mutedPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#5A6877")
            textSize = 9.5f
        }
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#7A8694")
            textSize = 9f
        }
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D6E0EB")
            strokeWidth = 1f
        }
        val cardFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F3F7FB")
            style = Paint.Style.FILL
        }
        val cardStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#C7D7E6")
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }

        fun drawFooter(c: Canvas, num: Int) {
            c.drawLine(MARGIN_H, PAGE_HEIGHT - 28f, PAGE_WIDTH - MARGIN_H, PAGE_HEIGHT - 28f, linePaint)
            val footerLayout = buildStaticLayout(
                "سوبرا (${payload.stationName}) — التقرير المالي لشهر ${payload.month}/${payload.year} — صفحة $num",
                footerPaint,
                CONTENT_WIDTH
            )
            c.save()
            c.translate(MARGIN_H, PAGE_HEIGHT - 22f)
            footerLayout.draw(c)
            c.restore()
        }

        fun ensureSpace(neededHeight: Float) {
            if (y + neededHeight > PAGE_HEIGHT - MARGIN_BOTTOM) {
                drawFooter(canvas, pageNumber)
                pdf.finishPage(page)
                pageNumber++
                pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                page = pdf.startPage(pageInfo)
                canvas = page.canvas
                y = MARGIN_TOP
            }
        }

        fun drawParagraph(text: String, paint: TextPaint, extraBottom: Float = 6f) {
            val layout = buildStaticLayout(text, paint, CONTENT_WIDTH)
            ensureSpace(layout.height + extraBottom)
            canvas.save()
            canvas.translate(MARGIN_H, y)
            layout.draw(canvas)
            canvas.restore()
            y += layout.height + extraBottom
        }

        // Header
        val generatedAt = SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.US).format(Date())
        drawParagraph("سوبرا — ${payload.stationName}", titlePaint, 4f)
        drawParagraph(
            "التقرير المالي الشهري: شهر ${payload.month} لسنة ${payload.year} • حتى اليوم ($generatedAt)",
            subtitlePaint,
            10f
        )
        canvas.drawLine(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y, linePaint)
        y += 12f

        // Compute totals
        val totalRevenueEntries = payload.revenues.sumOf { it.amount }
        val totalLegacyPayments = payload.legacyPayments.sumOf { it.amount }
        val totalRevenues = totalRevenueEntries + totalLegacyPayments
        val totalExpenses = payload.expenses.sumOf { it.amount }
        val netBalance = totalRevenues - totalExpenses

        val receivableDebts = payload.debts.filter { DebtDirection.fromRaw(it.debtDirection) == DebtDirection.RECEIVABLE }
        val payableDebts = payload.debts.filter { DebtDirection.fromRaw(it.debtDirection) == DebtDirection.PAYABLE }
        val totalDebtsAll = payload.debts.sumOf { it.amount }
        val unsettledReceivable = receivableDebts.filter { !it.isSettled }.sumOf { it.amount }
        val unsettledPayable = payableDebts.filter { !it.isSettled }.sumOf { it.amount }
        val activeSubscribersExpected = payload.subscribers.filter { it.active }.sumOf { it.monthlyFee }

        // Summary box
        val summaryLines = buildString {
            appendLine("ملخص شهر ${payload.month} (${payload.year}) — العملة: ${payload.currencyLabel}")
            appendLine("• إجمالي الإيرادات المسجلة: ${formatNum(totalRevenues, payload.currencyLabel)}")
            if (activeSubscribersExpected > 0.0) {
                appendLine("• قيمة اشتراكات المشتركين النشطين (${payload.subscribers.count { it.active }} مشترك): ${formatNum(activeSubscribersExpected, payload.currencyLabel)}")
            }
            appendLine("• إجمالي التكاليف والمصاريف: ${formatNum(totalExpenses, payload.currencyLabel)}")
            appendLine("• صافي الشهر (الإيرادات - التكاليف): ${formatNum(netBalance, payload.currencyLabel)}")
            appendLine("• إجمالي ديون الشهر: ${formatNum(totalDebtsAll, payload.currencyLabel)} (لك غير مسدد: ${formatNum(unsettledReceivable, payload.currencyLabel)} | عليك غير مسدد: ${formatNum(unsettledPayable, payload.currencyLabel)})")
        }.trim()
        val summaryLayout = buildStaticLayout(summaryLines, bodyPaint, CONTENT_WIDTH - 20)
        val boxHeight = summaryLayout.height + 20f
        ensureSpace(boxHeight + 12f)
        val rect = RectF(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y + boxHeight)
        canvas.drawRoundRect(rect, 10f, 10f, cardFillPaint)
        canvas.drawRoundRect(rect, 10f, 10f, cardStrokePaint)
        canvas.save()
        canvas.translate(MARGIN_H + 10f, y + 10f)
        summaryLayout.draw(canvas)
        canvas.restore()
        y += boxHeight + 14f

        // Section 1: Revenues
        drawParagraph("1. الإيرادات (${payload.revenues.size + payload.legacyPayments.size} سجل)", sectionPaint, 6f)
        if (payload.revenues.isEmpty() && payload.legacyPayments.isEmpty()) {
            drawParagraph("لا توجد إيرادات مسجلة في هذا الشهر.", mutedPaint, 8f)
        } else {
            payload.revenues.forEachIndexed { idx, item ->
                val subTag = item.subscriberNameSnapshot.takeIf { it.isNotBlank() }?.let { " • المشترك: $it" } ?: ""
                val noteTag = item.notes.takeIf { it.isNotBlank() }?.let { " — $it" } ?: ""
                drawParagraph(
                    "${idx + 1}) ${item.title} | ${formatNum(item.amount, payload.currencyLabel)} | ${formatDate(item.entryDateMillis)}$subTag$noteTag",
                    bodyPaint,
                    4f
                )
            }
            payload.legacyPayments.forEachIndexed { idx, p ->
                drawParagraph(
                    "${payload.revenues.size + idx + 1}) دفعة مشترك #${p.tankNumberSnapshot} (${p.subscriberNameSnapshot}) | ${formatNum(p.amount, payload.currencyLabel)} | ${formatDate(p.paymentDateEpochMillis)}",
                    bodyPaint,
                    4f
                )
            }
        }
        if (payload.subscribers.isNotEmpty()) {
            val activeSubs = payload.subscribers.filter { it.active }
            drawParagraph(
                "مصادر المشتركين النشطين (${activeSubs.size} مشترك): مجموع الاشتراكات ${formatNum(activeSubscribersExpected, payload.currencyLabel)}",
                mutedPaint,
                10f
            )
        } else {
            y += 6f
        }

        // Section 2: Expenses
        drawParagraph("2. التكاليف والمصاريف (${payload.expenses.size} سجل)", sectionPaint, 6f)
        if (payload.expenses.isEmpty()) {
            drawParagraph("لا توجد تكاليف مسجلة في هذا الشهر.", mutedPaint, 8f)
        } else {
            payload.expenses.forEachIndexed { idx, item ->
                val cat = item.category.ifBlank { "تكلفة" }
                val noteTag = item.notes.takeIf { it.isNotBlank() }?.let { " — $it" } ?: ""
                drawParagraph(
                    "${idx + 1}) [$cat] ${item.title} | ${formatNum(item.amount, payload.currencyLabel)} | ${formatDate(item.entryDateMillis)}$noteTag",
                    bodyPaint,
                    4f
                )
            }
        }
        y += 8f

        // Section 3: Debts
        drawParagraph("3. الديون (${payload.debts.size} سجل)", sectionPaint, 6f)
        if (payload.debts.isEmpty()) {
            drawParagraph("لا توجد ديون مسجلة في هذا الشهر.", mutedPaint, 8f)
        } else {
            payload.debts.forEachIndexed { idx, item ->
                val dirLabel = DebtDirection.fromRaw(item.debtDirection).arabicLabel
                val statusLabel = if (item.isSettled) "مسدّد" else "غير مسدّد"
                val noteTag = item.notes.takeIf { it.isNotBlank() }?.let { " — $it" } ?: ""
                drawParagraph(
                    "${idx + 1}) $dirLabel — ${item.title} | ${formatNum(item.amount, payload.currencyLabel)} | $statusLabel | ${formatDate(item.entryDateMillis)}$noteTag",
                    bodyPaint,
                    4f
                )
            }
        }

        drawFooter(canvas, pageNumber)
        pdf.finishPage(page)

        val baos = ByteArrayOutputStream()
        pdf.writeTo(baos)
        pdf.close()
        return baos.toByteArray()
    }

    suspend fun writeMonthlyPdfToUri(
        context: Context,
        uri: Uri,
        payload: MonthlyFinancePdfPayload
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val bytes = createPdfBytes(payload)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(bytes)
                out.flush()
            } ?: return@withContext Result.failure(IllegalStateException("تعذر فتح مسار حفظ PDF"))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun shareMonthlyPdf(
        context: Context,
        payload: MonthlyFinancePdfPayload
    ): Result<Unit> {
        return try {
            val filename = "supra_finance_${payload.year}_${payload.month.toString().padStart(2, '0')}.pdf"
            val file = withContext(Dispatchers.IO) {
                val bytes = createPdfBytes(payload)
                val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
                val target = File(exportDir, filename)
                target.writeBytes(bytes)
                target
            }
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "التقرير المالي لشهر ${payload.month} - ${payload.stationName}")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(sendIntent, "مشاركة التقرير المالي (PDF)").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
