package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.data.MonthlySummary
import java.io.File
import java.io.FileOutputStream

object ReportExporter {

    fun buildTextSummary(messName: String, summary: MonthlySummary): String {
        val sb = StringBuilder()
        sb.appendLine("*$messName — Monthly Meal & Expense Report*")
        sb.appendLine("Month: ${Formatters.formatMonthLabel(summary.monthKey)}")
        sb.appendLine("Manager: ${summary.managerName}")
        sb.appendLine("================================")
        sb.appendLine("Total Deposits : ${Formatters.formatCurrency(summary.totalDeposits)}")
        sb.appendLine("Total Shopping : ${Formatters.formatCurrency(summary.totalShoppingCost)}")
        sb.appendLine("Mess Balance   : ${Formatters.formatCurrency(summary.remainingMessBalance)}")
        sb.appendLine("Total Meals    : ${Formatters.formatMealCount(summary.totalMeals)}")
        sb.appendLine("Meal Rate      : ${Formatters.formatRate(summary.mealRate)} / meal")
        sb.appendLine()

        // Table 1: Meal Count Hisab
        sb.appendLine("*1. MEAL COUNT TABLE*")
        sb.appendLine("Member | Regular | Guest | Half | Total")
        summary.memberLedgers.forEach { ledger ->
            sb.appendLine(
                "• ${ledger.member.name}: Reg ${Formatters.formatMealCount(ledger.regularMeals)} " +
                    "| Guest ${Formatters.formatMealCount(ledger.guestMeals)} " +
                    "| Half ${Formatters.formatMealCount(ledger.halfMeals)} " +
                    "| Total ${Formatters.formatMealCount(ledger.totalMeals)}"
            )
        }
        val sumReg = summary.memberLedgers.sumOf { it.regularMeals }
        val sumGuest = summary.memberLedgers.sumOf { it.guestMeals }
        val sumHalf = summary.memberLedgers.sumOf { it.halfMeals }
        sb.appendLine(
            "Total: Reg ${Formatters.formatMealCount(sumReg)} | Guest ${Formatters.formatMealCount(sumGuest)} | Half ${Formatters.formatMealCount(sumHalf)} | All ${Formatters.formatMealCount(summary.totalMeals)}"
        )
        sb.appendLine()

        // Table 2: Deposit Hisab
        sb.appendLine("*2. DEPOSIT TABLE*")
        sb.appendLine("Member | Entries & Dates | Total Deposit")
        summary.memberLedgers.forEach { ledger ->
            val datesSummary = if (ledger.deposits.isEmpty()) {
                if (ledger.totalPaid > 0.0) "Archived summary" else "No entries"
            } else {
                ledger.deposits.joinToString(", ") {
                    "${Formatters.formatShortDay(it.dateStr)} (${Formatters.formatCurrency(it.amount)})"
                }
            }
            sb.appendLine(
                "• ${ledger.member.name}: $datesSummary => ${Formatters.formatCurrency(ledger.totalPaid)}"
            )
        }
        sb.appendLine("Total Deposits: ${Formatters.formatCurrency(summary.totalDeposits)}")
        sb.appendLine()

        // Table 3: Settlement Hisab (Given, Khoroch & Pabe/Dibe)
        sb.appendLine("*3. SETTLEMENT TABLE (PABE / DIBE)*")
        sb.appendLine("Member | Total Given | Total Khoroch | Pabe / Dibe")
        summary.memberLedgers.forEach { ledger ->
            val status = if (ledger.netBalance >= 0) {
                "+${Formatters.formatCurrency(ledger.netBalance)}"
            } else {
                "-${Formatters.formatCurrency(-ledger.netBalance)}"
            }
            sb.appendLine(
                "• ${ledger.member.name}: Given ${Formatters.formatCurrency(ledger.totalPaid)} " +
                    "| Khoroch ${Formatters.formatCurrency(ledger.mealCost)} " +
                    "| $status"
            )
        }
        val totalCost = summary.memberLedgers.sumOf { it.mealCost }
        sb.appendLine(
            "Totals: Given ${Formatters.formatCurrency(summary.totalDeposits)} | Khoroch ${Formatters.formatCurrency(totalCost)} | Balance ${Formatters.formatCurrency(summary.remainingMessBalance)}"
        )
        return sb.toString().trim()
    }

    fun shareTextSummary(context: Context, messName: String, summary: MonthlySummary) {
        val text = buildTextSummary(messName, summary)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "$messName Monthly Report (${summary.monthKey})")
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, "Share Monthly Report"))
    }

    private val SAFE_MONTH_KEY_REGEX = Regex("^[0-9]{4}-[0-9]{2}$")

    private fun cleanPdfText(value: String): String =
        value.replace(Regex("[\\p{Cntrl}\\r\\n\\t]+"), " ").trim()

    fun exportAndSharePdf(context: Context, messName: String, summary: MonthlySummary): Result<Unit> {
        val safeMessName = cleanPdfText(messName).ifBlank { "MessMate" }
        val safeManagerName = cleanPdfText(summary.managerName).ifBlank { "Manager" }
        val safeMonthKey = if (SAFE_MONTH_KEY_REGEX.matches(summary.monthKey)) summary.monthKey else "report"
        var document: PdfDocument? = null
        return try {
            document = PdfDocument()
            val pdfDoc = document
            val pageWidth = 595
            val pageHeight = 842
            val leftMargin = 34f
            val rightMargin = 561f

            val headerBgPaint = Paint().apply {
                color = Color.parseColor("#3E4E5B")
                style = Paint.Style.FILL
            }
            val coralPaint = Paint().apply {
                color = Color.parseColor("#F06A6A")
                style = Paint.Style.FILL
            }
            val tableHeaderBgPaint = Paint().apply {
                color = Color.parseColor("#F1F5F9")
                style = Paint.Style.FILL
            }
            val totalRowBgPaint = Paint().apply {
                color = Color.parseColor("#F8FAFC")
                style = Paint.Style.FILL
            }
            val titlePaint = Paint().apply {
                color = Color.WHITE
                textSize = 19f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val subTitlePaint = Paint().apply {
                color = Color.parseColor("#E2E8F0")
                textSize = 11.5f
                isAntiAlias = true
            }
            val sectionPaint = Paint().apply {
                color = Color.parseColor("#3E4E5B")
                textSize = 12f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val thPaint = Paint().apply {
                color = Color.parseColor("#475569")
                textSize = 10f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val bodyPaint = Paint().apply {
                color = Color.parseColor("#1E293B")
                textSize = 10.5f
                isAntiAlias = true
            }
            val boldBodyPaint = Paint().apply {
                color = Color.parseColor("#1E293B")
                textSize = 10.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val greenPaint = Paint(boldBodyPaint).apply { color = Color.parseColor("#16A34A") }
            val redPaint = Paint(boldBodyPaint).apply { color = Color.parseColor("#DC2626") }
            val linePaint = Paint().apply {
                color = Color.parseColor("#CBD5E1")
                strokeWidth = 0.8f
            }

            var pageNumber = 1
            var currentPage = pdfDoc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
            var canvas: Canvas = currentPage.canvas
            var y = 0f

            fun drawTopBanner(isContinuation: Boolean) {
                if (!isContinuation) {
                    canvas.drawRect(0f, 0f, pageWidth.toFloat(), 98f, headerBgPaint)
                    canvas.drawRect(0f, 94f, pageWidth.toFloat(), 100f, coralPaint)
                    canvas.drawText(safeMessName.take(40), leftMargin, 40f, titlePaint)
                    canvas.drawText(
                        "Monthly Meal & Expense Report • ${Formatters.formatMonthLabel(summary.monthKey)}",
                        leftMargin,
                        61f,
                        subTitlePaint
                    )
                    canvas.drawText("Mess Manager: ${safeManagerName.take(40)}", leftMargin, 80f, subTitlePaint)
                    y = 124f
                } else {
                    canvas.drawRect(0f, 0f, pageWidth.toFloat(), 48f, headerBgPaint)
                    canvas.drawRect(0f, 45f, pageWidth.toFloat(), 48f, coralPaint)
                    canvas.drawText(
                        "${safeMessName.take(36)} • ${Formatters.formatMonthLabel(summary.monthKey)} (Page $pageNumber)",
                        leftMargin,
                        30f,
                        subTitlePaint
                    )
                    y = 72f
                }
            }

            fun ensureSpace(neededHeight: Float) {
                if (y + neededHeight > 795f) {
                    pdfDoc.finishPage(currentPage)
                    pageNumber += 1
                    currentPage = pdfDoc.startPage(
                        PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
                    )
                    canvas = currentPage.canvas
                    drawTopBanner(isContinuation = true)
                }
            }

            drawTopBanner(isContinuation = false)

            // Overview Block
            canvas.drawText("MONTH SUMMARY OVERVIEW", leftMargin, y, sectionPaint)
            y += 16f
            val metrics = listOf(
                "Total Deposits: ${Formatters.formatCurrency(summary.totalDeposits)}" to
                    "Total Shopping: ${Formatters.formatCurrency(summary.totalShoppingCost)}",
                "Remaining Balance: ${Formatters.formatCurrency(summary.remainingMessBalance)}" to
                    "Total Meals: ${Formatters.formatMealCount(summary.totalMeals)}",
                "Meal Rate: ${Formatters.formatRate(summary.mealRate)} / meal" to
                    "Members: ${summary.memberLedgers.size}"
            )
            metrics.forEach { (left, right) ->
                canvas.drawText(left, leftMargin, y, bodyPaint)
                canvas.drawText(right, 310f, y, bodyPaint)
                y += 16f
            }
            y += 8f
            canvas.drawLine(leftMargin, y, rightMargin, y, linePaint)
            y += 20f

            // ================= TABLE 1: MEAL COUNT HISAB =================
            ensureSpace(70f)
            canvas.drawText("1. MEAL COUNT TABLE (MEAL HISAB)", leftMargin, y, sectionPaint)
            y += 10f
            canvas.drawRect(leftMargin, y, rightMargin, y + 22f, tableHeaderBgPaint)
            canvas.drawText("Member", leftMargin + 6f, y + 15f, thPaint)
            canvas.drawText("Regular", 230f, y + 15f, thPaint)
            canvas.drawText("Guest", 315f, y + 15f, thPaint)
            canvas.drawText("Half (0.5)", 390f, y + 15f, thPaint)
            canvas.drawText("Total Meals", 475f, y + 15f, thPaint)
            y += 22f
            canvas.drawLine(leftMargin, y, rightMargin, y, linePaint)

            summary.memberLedgers.forEach { ledger ->
                ensureSpace(24f)
                y += 16f
                canvas.drawText(cleanPdfText(ledger.member.name).take(22), leftMargin + 6f, y, boldBodyPaint)
                canvas.drawText(Formatters.formatMealCount(ledger.regularMeals), 230f, y, bodyPaint)
                canvas.drawText(Formatters.formatMealCount(ledger.guestMeals), 315f, y, bodyPaint)
                canvas.drawText(Formatters.formatMealCount(ledger.halfMeals), 390f, y, bodyPaint)
                canvas.drawText(Formatters.formatMealCount(ledger.totalMeals), 475f, y, boldBodyPaint)
                y += 7f
                canvas.drawLine(leftMargin, y, rightMargin, y, linePaint)
            }
            ensureSpace(26f)
            val totalReg = summary.memberLedgers.sumOf { it.regularMeals }
            val totalGuest = summary.memberLedgers.sumOf { it.guestMeals }
            val totalHalf = summary.memberLedgers.sumOf { it.halfMeals }
            canvas.drawRect(leftMargin, y, rightMargin, y + 22f, totalRowBgPaint)
            canvas.drawText("TOTAL", leftMargin + 6f, y + 15f, boldBodyPaint)
            canvas.drawText(Formatters.formatMealCount(totalReg), 230f, y + 15f, boldBodyPaint)
            canvas.drawText(Formatters.formatMealCount(totalGuest), 315f, y + 15f, boldBodyPaint)
            canvas.drawText(Formatters.formatMealCount(totalHalf), 390f, y + 15f, boldBodyPaint)
            canvas.drawText(Formatters.formatMealCount(summary.totalMeals), 475f, y + 15f, boldBodyPaint)
            y += 38f

            // ================= TABLE 2: DEPOSIT HISAB =================
            ensureSpace(70f)
            canvas.drawText("2. DEPOSIT TABLE (JOMA HISAB)", leftMargin, y, sectionPaint)
            y += 10f
            canvas.drawRect(leftMargin, y, rightMargin, y + 22f, tableHeaderBgPaint)
            canvas.drawText("Member", leftMargin + 6f, y + 15f, thPaint)
            canvas.drawText("Entries / Dates", 200f, y + 15f, thPaint)
            canvas.drawText("Total Deposit", 460f, y + 15f, thPaint)
            y += 22f
            canvas.drawLine(leftMargin, y, rightMargin, y, linePaint)

            summary.memberLedgers.forEach { ledger ->
                ensureSpace(24f)
                val entryDesc = when {
                    ledger.deposits.isNotEmpty() -> {
                        val dates = ledger.deposits.take(3).joinToString(", ") { Formatters.formatShortDay(it.dateStr) }
                        val extra = if (ledger.deposits.size > 3) " +${ledger.deposits.size - 3}" else ""
                        "${ledger.deposits.size}x ($dates$extra)"
                    }
                    ledger.totalPaid > 0.0 -> "Published summary"
                    else -> "No deposits"
                }
                y += 16f
                canvas.drawText(cleanPdfText(ledger.member.name).take(20), leftMargin + 6f, y, boldBodyPaint)
                canvas.drawText(cleanPdfText(entryDesc).take(34), 200f, y, bodyPaint)
                canvas.drawText(Formatters.formatCurrency(ledger.totalPaid), 460f, y, boldBodyPaint)
                y += 7f
                canvas.drawLine(leftMargin, y, rightMargin, y, linePaint)
            }
            ensureSpace(26f)
            canvas.drawRect(leftMargin, y, rightMargin, y + 22f, totalRowBgPaint)
            canvas.drawText("TOTAL DEPOSITS", leftMargin + 6f, y + 15f, boldBodyPaint)
            canvas.drawText(Formatters.formatCurrency(summary.totalDeposits), 460f, y + 15f, boldBodyPaint)
            y += 38f

            // ================= TABLE 3: SETTLEMENT (GIVEN, KHOROCH, PABE/DIBE) =================
            ensureSpace(70f)
            canvas.drawText("3. SETTLEMENT TABLE (GIVEN, KHOROCH & PABE / DIBE)", leftMargin, y, sectionPaint)
            y += 10f
            canvas.drawRect(leftMargin, y, rightMargin, y + 22f, tableHeaderBgPaint)
            canvas.drawText("Member", leftMargin + 6f, y + 15f, thPaint)
            canvas.drawText("Total Given", 210f, y + 15f, thPaint)
            canvas.drawText("Total Khoroch", 325f, y + 15f, thPaint)
            canvas.drawText("Pabe / Dibe", 445f, y + 15f, thPaint)
            y += 22f
            canvas.drawLine(leftMargin, y, rightMargin, y, linePaint)

            summary.memberLedgers.forEach { ledger ->
                ensureSpace(24f)
                val netStr = if (ledger.netBalance >= 0) {
                    "+${Formatters.formatCurrency(ledger.netBalance)}"
                } else {
                    "-${Formatters.formatCurrency(-ledger.netBalance)}"
                }
                val netPaint = if (ledger.netBalance >= 0) greenPaint else redPaint
                y += 16f
                canvas.drawText(cleanPdfText(ledger.member.name).take(22), leftMargin + 6f, y, boldBodyPaint)
                canvas.drawText(Formatters.formatCurrency(ledger.totalPaid), 210f, y, bodyPaint)
                canvas.drawText(Formatters.formatCurrency(ledger.mealCost), 325f, y, bodyPaint)
                canvas.drawText(netStr, 445f, y, netPaint)
                y += 7f
                canvas.drawLine(leftMargin, y, rightMargin, y, linePaint)
            }
            ensureSpace(26f)
            val totalCost = summary.memberLedgers.sumOf { it.mealCost }
            canvas.drawRect(leftMargin, y, rightMargin, y + 22f, totalRowBgPaint)
            canvas.drawText("TOTALS", leftMargin + 6f, y + 15f, boldBodyPaint)
            canvas.drawText(Formatters.formatCurrency(summary.totalDeposits), 210f, y + 15f, boldBodyPaint)
            canvas.drawText(Formatters.formatCurrency(totalCost), 325f, y + 15f, boldBodyPaint)
            canvas.drawText("Bal: ${Formatters.formatCurrency(summary.remainingMessBalance)}", 445f, y + 15f, boldBodyPaint)

            pdfDoc.finishPage(currentPage)

            val dir = File(context.cacheDir, "reports").apply { mkdirs() }
            dir.listFiles()?.forEach { existing ->
                if (existing.isFile && existing.name.endsWith(".pdf")) {
                    existing.delete()
                }
            }
            val pdfFile = File(dir, "MessMate_$safeMonthKey.pdf")
            FileOutputStream(pdfFile).use { out ->
                pdfDoc.writeTo(out)
            }
            pdfDoc.close()
            document = null

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                pdfFile
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "$safeMessName Report $safeMonthKey")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Share PDF Report"))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            runCatching { document?.close() }
        }
    }
}
