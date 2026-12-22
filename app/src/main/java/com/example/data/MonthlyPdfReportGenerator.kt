package com.example.data

import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import java.io.ByteArrayOutputStream
import java.util.Locale

data class PdfReportInput(
    val monthTitleTr: String,
    val billingPeriodLabelTr: String,
    val generatedDateTr: String,
    val netWorthTry: Double,
    val totalAssetsTry: Double,
    val totalActiveDebtTry: Double,
    val monthIncomeTry: Double,
    val monthPlannedDebtTry: Double,
    val monthPaidTry: Double,
    val monthRemainingTry: Double,
    val healthScore: Int,
    val healthGradeTr: String,
    val dtiPercent: Int,
    val categoryRows: List<Triple<String, Double, Float>>,
    val activeDebtRows: List<Triple<String, String, Double>>,
    val upcomingRows: List<Triple<String, String, Double>>,
    val privacyMode: Boolean,
    val appName: String = "VadePlan",
)

object MonthlyPdfReportGenerator {
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 32f
    private const val CONTENT_WIDTH = PAGE_WIDTH - (MARGIN * 2f)

    private val colorPetrol = Color.parseColor("#0E6B6D")
    private val colorPetrolDark = Color.parseColor("#094B4D")
    private val colorEmerald = Color.parseColor("#158062")
    private val colorAmber = Color.parseColor("#B8700E")
    private val colorCrimson = Color.parseColor("#B42318")
    private val colorTextPrimary = Color.parseColor("#101828")
    private val colorTextMuted = Color.parseColor("#667085")
    private val colorSurface = Color.parseColor("#F5F8F8")
    private val colorBorder = Color.parseColor("#DCE4E4")
    private val colorTrack = Color.parseColor("#E4EBEB")

    private val categoryBarColors = listOf(
        Color.parseColor("#0E6B6D"),
        Color.parseColor("#158062"),
        Color.parseColor("#1E4E8C"),
        Color.parseColor("#B8700E"),
        Color.parseColor("#882244"),
        Color.parseColor("#455A64"),
    )

    fun generatePdfBytes(input: PdfReportInput): ByteArray {
        val doc = PdfDocument()
        val trLocale = Locale.forLanguageTag("tr-TR")
        val safeAppName = input.appName.trim().ifBlank { "VadePlan" }

        fun fmtMoney(amount: Double): String =
            if (input.privacyMode) "••••• ₺" else DateUtils.formatCurrency(amount)

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)

        val pageInfo1 = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
        var page = doc.startPage(pageInfo1)
        var canvas = page.canvas
        var pageNumber = 1

        fun drawFooter() {
            strokePaint.color = colorBorder
            canvas.drawLine(MARGIN, PAGE_HEIGHT - 44f, PAGE_WIDTH - MARGIN, PAGE_HEIGHT - 44f, strokePaint)

            textPaint.apply {
                color = colorTextMuted
                textSize = 8.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                textAlign = Paint.Align.LEFT
            }
            val privacyNote = if (input.privacyMode) {
                "Gizlilik modu aktif: tutarlar maskelenmiştir."
            } else {
                "$safeAppName • Yerel & Gizli Finans Raporu"
            }
            canvas.drawText(privacyNote, MARGIN, PAGE_HEIGHT - 27f, textPaint)

            textPaint.textAlign = Paint.Align.RIGHT
            canvas.drawText("Sayfa $pageNumber • ${input.generatedDateTr}", PAGE_WIDTH - MARGIN, PAGE_HEIGHT - 27f, textPaint)
            textPaint.textAlign = Paint.Align.LEFT
        }

        fun ensureSpace(neededHeight: Float, currentY: Float): Float {
            if (currentY + neededHeight <= PAGE_HEIGHT - 58f) return currentY
            drawFooter()
            doc.finishPage(page)
            pageNumber++
            val nextInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            page = doc.startPage(nextInfo)
            canvas = page.canvas

            // Mini continuation header
            fillPaint.color = colorPetrol
            canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 40f, fillPaint)
            textPaint.apply {
                color = Color.WHITE
                textSize = 11f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.LEFT
            }
            canvas.drawText("$safeAppName — ${input.monthTitleTr}", MARGIN, 25f, textPaint)
            textPaint.apply {
                textSize = 8.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                textAlign = Paint.Align.RIGHT
            }
            canvas.drawText(input.billingPeriodLabelTr, PAGE_WIDTH - MARGIN, 25f, textPaint)
            textPaint.textAlign = Paint.Align.LEFT
            return 58f
        }

        // ---- Header Band ----
        fillPaint.color = colorPetrol
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 112f, fillPaint)

        // Subtle accent corner strip
        fillPaint.color = colorPetrolDark
        canvas.drawRect(0f, 104f, PAGE_WIDTH.toFloat(), 112f, fillPaint)

        textPaint.apply {
            color = Color.argb(215, 255, 255, 255)
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.LEFT
        }
        canvas.drawText("${safeAppName.uppercase(trLocale)} • AYLIK FİNANS RAPORU", MARGIN, 32f, textPaint)

        textPaint.apply {
            color = Color.WHITE
            textSize = 23f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(input.monthTitleTr, MARGIN, 62f, textPaint)

        textPaint.apply {
            color = Color.argb(225, 255, 255, 255)
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        canvas.drawText("Dönem: ${input.billingPeriodLabelTr}   •   Oluşturma: ${input.generatedDateTr}", MARGIN, 84f, textPaint)

        // Health badge on header right
        val scoreClamped = input.healthScore.coerceIn(0, 100)
        val badgeRect = RectF(PAGE_WIDTH - MARGIN - 118f, 26f, PAGE_WIDTH - MARGIN, 88f)
        fillPaint.color = Color.argb(42, 255, 255, 255)
        canvas.drawRoundRect(badgeRect, 10f, 10f, fillPaint)
        textPaint.apply {
            color = Color.argb(210, 255, 255, 255)
            textSize = 8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("SAĞLIK SKORU", badgeRect.centerX(), badgeRect.top + 16f, textPaint)
        textPaint.apply {
            color = Color.WHITE
            textSize = 21f
        }
        canvas.drawText("$scoreClamped/100", badgeRect.centerX(), badgeRect.top + 41f, textPaint)
        textPaint.apply {
            color = Color.argb(235, 255, 255, 255)
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        canvas.drawText(input.healthGradeTr, badgeRect.centerX(), badgeRect.top + 54f, textPaint)
        textPaint.textAlign = Paint.Align.LEFT

        var y = 132f

        // ---- KPI Summary Grid (3 columns x 2 rows) ----
        val gap = 10f
        val cardW = (CONTENT_WIDTH - gap * 2f) / 3f
        val cardH = 54f
        val kpis = listOf(
            Triple("Net Değer", fmtMoney(input.netWorthTry), if (input.netWorthTry >= 0) colorEmerald else colorCrimson),
            Triple("Toplam Varlık", fmtMoney(input.totalAssetsTry), colorPetrol),
            Triple("Toplam Aktif Borç", fmtMoney(input.totalActiveDebtTry), colorTextPrimary),
            Triple("Aylık Gelir", fmtMoney(input.monthIncomeTry), colorEmerald),
            Triple("Planlanan Ödeme", fmtMoney(input.monthPlannedDebtTry), colorAmber),
            Triple("Kalan / Ödenen", "${fmtMoney(input.monthRemainingTry)} / ${fmtMoney(input.monthPaidTry)}", colorPetrol),
        )
        kpis.forEachIndexed { idx, (label, value, accent) ->
            val col = idx % 3
            val row = idx / 3
            val left = MARGIN + col * (cardW + gap)
            val top = y + row * (cardH + 8f)
            val rect = RectF(left, top, left + cardW, top + cardH)
            fillPaint.color = colorSurface
            canvas.drawRoundRect(rect, 8f, 8f, fillPaint)
            strokePaint.color = colorBorder
            canvas.drawRoundRect(rect, 8f, 8f, strokePaint)

            // Left accent bar
            fillPaint.color = accent
            canvas.drawRoundRect(RectF(left, top + 10f, left + 3f, top + cardH - 10f), 2f, 2f, fillPaint)

            textPaint.apply {
                color = colorTextMuted
                textSize = 8.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            }
            canvas.drawText(label, left + 10f, top + 19f, textPaint)

            textPaint.apply {
                color = colorTextPrimary
                textSize = if (idx == 5) 9.8f else 13f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val clipped = clipText(value, cardW - 18f, textPaint)
            canvas.drawText(clipped, left + 10f, top + 39f, textPaint)
        }
        y += (cardH * 2f) + 8f + 16f

        // ---- DTI Bar Strip ----
        val dtiColor = when {
            input.dtiPercent <= 35 -> colorEmerald
            input.dtiPercent <= 55 -> colorAmber
            else -> colorCrimson
        }
        val dtiRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 36f)
        fillPaint.color = colorSurface
        canvas.drawRoundRect(dtiRect, 8f, 8f, fillPaint)
        strokePaint.color = colorBorder
        canvas.drawRoundRect(dtiRect, 8f, 8f, strokePaint)

        textPaint.apply {
            color = colorTextPrimary
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("Borç / Gelir Oranı (DTI): %${input.dtiPercent}", MARGIN + 12f, y + 16f, textPaint)

        val dtiBarRect = RectF(MARGIN + 12f, y + 23f, PAGE_WIDTH - MARGIN - 12f, y + 29f)
        fillPaint.color = colorTrack
        canvas.drawRoundRect(dtiBarRect, 3f, 3f, fillPaint)
        val dtiFillFraction = (input.dtiPercent.coerceIn(0, 100) / 100f)
        if (dtiFillFraction > 0f) {
            fillPaint.color = dtiColor
            canvas.drawRoundRect(
                RectF(dtiBarRect.left, dtiBarRect.top, dtiBarRect.left + dtiBarRect.width() * dtiFillFraction, dtiBarRect.bottom),
                3f,
                3f,
                fillPaint,
            )
        }
        y += 52f

        // ---- Category Breakdown ----
        if (input.categoryRows.isNotEmpty()) {
            y = ensureSpace(36f + input.categoryRows.size * 22f, y)
            y = drawSectionHeading(canvas, "Kategori Dağılımı", y, textPaint, fillPaint)
            input.categoryRows.take(6).forEachIndexed { idx, (label, amount, share) ->
                val barColor = categoryBarColors[idx % categoryBarColors.size]
                val safeShare = share.coerceIn(0f, 1f)
                val pctText = String.format(trLocale, "%%%.0f", safeShare * 100f)

                textPaint.apply {
                    color = colorTextPrimary
                    textSize = 9.5f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                    textAlign = Paint.Align.LEFT
                }
                canvas.drawText(clipText(label, 140f, textPaint), MARGIN, y + 11f, textPaint)

                val trackLeft = MARGIN + 150f
                val trackRight = PAGE_WIDTH - MARGIN - 128f
                val trackRect = RectF(trackLeft, y + 4f, trackRight, y + 11f)
                fillPaint.color = colorTrack
                canvas.drawRoundRect(trackRect, 3.5f, 3.5f, fillPaint)
                if (safeShare > 0f) {
                    fillPaint.color = barColor
                    canvas.drawRoundRect(
                        RectF(trackRect.left, trackRect.top, trackRect.left + trackRect.width() * safeShare, trackRect.bottom),
                        3.5f,
                        3.5f,
                        fillPaint,
                    )
                }

                textPaint.apply {
                    color = colorTextMuted
                    textSize = 8.5f
                    textAlign = Paint.Align.RIGHT
                }
                canvas.drawText(pctText, PAGE_WIDTH - MARGIN - 88f, y + 11f, textPaint)

                textPaint.apply {
                    color = colorTextPrimary
                    textSize = 9.5f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    textAlign = Paint.Align.RIGHT
                }
                canvas.drawText(fmtMoney(amount), PAGE_WIDTH - MARGIN, y + 11f, textPaint)
                textPaint.textAlign = Paint.Align.LEFT
                y += 20f
            }
            y += 12f
        }

        // ---- Active Debts Table ----
        y = ensureSpace(56f, y)
        y = drawSectionHeading(canvas, "Aktif Borçlar", y, textPaint, fillPaint)
        y = drawTableHeader(canvas, "Borç / Kurum", "Kategori / Plan", "Kalan Tutar", y, fillPaint, textPaint)
        if (input.activeDebtRows.isEmpty()) {
            textPaint.apply {
                color = colorTextMuted
                textSize = 9.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
            }
            canvas.drawText("Aktif borç kaydı bulunmuyor.", MARGIN + 6f, y + 15f, textPaint)
            y += 26f
        } else {
            input.activeDebtRows.forEachIndexed { idx, (name, meta, amount) ->
                y = ensureSpace(22f, y)
                if (idx % 2 == 1) {
                    fillPaint.color = colorSurface
                    canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 20f, fillPaint)
                }
                textPaint.apply {
                    color = colorTextPrimary
                    textSize = 9.2f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    textAlign = Paint.Align.LEFT
                }
                canvas.drawText(clipText(name, 225f, textPaint), MARGIN + 6f, y + 13.5f, textPaint)

                textPaint.apply {
                    color = colorTextMuted
                    textSize = 8.8f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                }
                canvas.drawText(clipText(meta, 155f, textPaint), MARGIN + 240f, y + 13.5f, textPaint)

                textPaint.apply {
                    color = colorTextPrimary
                    textSize = 9.2f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    textAlign = Paint.Align.RIGHT
                }
                canvas.drawText(fmtMoney(amount), PAGE_WIDTH - MARGIN - 6f, y + 13.5f, textPaint)
                textPaint.textAlign = Paint.Align.LEFT
                y += 20f
            }
            y += 14f
        }

        // ---- Upcoming Payments Table ----
        y = ensureSpace(56f, y)
        y = drawSectionHeading(canvas, "Yaklaşan Ödemeler", y, textPaint, fillPaint)
        y = drawTableHeader(canvas, "Ödeme Kalemi", "Vade Tarihi", "Tutar", y, fillPaint, textPaint)
        if (input.upcomingRows.isEmpty()) {
            textPaint.apply {
                color = colorTextMuted
                textSize = 9.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
            }
            canvas.drawText("Bu dönem için bekleyen yaklaşan ödeme yok.", MARGIN + 6f, y + 15f, textPaint)
        } else {
            input.upcomingRows.forEachIndexed { idx, (name, dueLabel, amount) ->
                y = ensureSpace(22f, y)
                if (idx % 2 == 1) {
                    fillPaint.color = colorSurface
                    canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 20f, fillPaint)
                }
                textPaint.apply {
                    color = colorTextPrimary
                    textSize = 9.2f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    textAlign = Paint.Align.LEFT
                }
                canvas.drawText(clipText(name, 225f, textPaint), MARGIN + 6f, y + 13.5f, textPaint)

                textPaint.apply {
                    color = colorTextMuted
                    textSize = 8.8f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                }
                canvas.drawText(clipText(dueLabel, 155f, textPaint), MARGIN + 240f, y + 13.5f, textPaint)

                textPaint.apply {
                    color = colorPetrol
                    textSize = 9.2f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    textAlign = Paint.Align.RIGHT
                }
                canvas.drawText(fmtMoney(amount), PAGE_WIDTH - MARGIN - 6f, y + 13.5f, textPaint)
                textPaint.textAlign = Paint.Align.LEFT
                y += 20f
            }
        }

        drawFooter()
        doc.finishPage(page)

        val out = ByteArrayOutputStream()
        return try {
            doc.writeTo(out)
            out.toByteArray()
        } finally {
            doc.close()
        }
    }

    private fun drawSectionHeading(
        canvas: android.graphics.Canvas,
        title: String,
        startY: Float,
        textPaint: Paint,
        fillPaint: Paint,
    ): Float {
        fillPaint.color = colorPetrol
        canvas.drawRoundRect(RectF(MARGIN, startY + 2f, MARGIN + 4f, startY + 15f), 2f, 2f, fillPaint)
        textPaint.apply {
            color = colorTextPrimary
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.LEFT
        }
        canvas.drawText(title, MARGIN + 10f, startY + 13f, textPaint)
        return startY + 22f
    }

    private fun drawTableHeader(
        canvas: android.graphics.Canvas,
        col1: String,
        col2: String,
        col3: String,
        startY: Float,
        fillPaint: Paint,
        textPaint: Paint,
    ): Float {
        fillPaint.color = colorPetrol
        canvas.drawRoundRect(RectF(MARGIN, startY, PAGE_WIDTH - MARGIN, startY + 19f), 4f, 4f, fillPaint)
        textPaint.apply {
            color = Color.WHITE
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.LEFT
        }
        canvas.drawText(col1, MARGIN + 6f, startY + 12.5f, textPaint)
        canvas.drawText(col2, MARGIN + 240f, startY + 12.5f, textPaint)
        textPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText(col3, PAGE_WIDTH - MARGIN - 6f, startY + 12.5f, textPaint)
        textPaint.textAlign = Paint.Align.LEFT
        return startY + 21f
    }

    private fun clipText(text: String, maxWidth: Float, paint: Paint): String {
        if (paint.measureText(text) <= maxWidth) return text
        val ellipsis = "…"
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + ellipsis) > maxWidth) {
            end--
        }
        return text.substring(0, end) + ellipsis
    }
}
