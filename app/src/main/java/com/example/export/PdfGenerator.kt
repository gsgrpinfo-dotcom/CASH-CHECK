package com.example.export

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.domain.AccountingFormatters
import com.example.model.CashBookReport
import com.example.model.CurrencyOption
import com.example.model.DateFormatOption
import com.example.model.LedgerSummary
import com.example.model.TransactionType
import com.example.model.TransactionWithBalance
import java.io.OutputStream

object PdfGenerator {
  private const val PAGE_WIDTH = 595
  private const val PAGE_HEIGHT = 842
  private const val MARGIN = 32f
  private const val CONTENT_WIDTH = PAGE_WIDTH - MARGIN * 2

  fun writeGenericReportPdf(
    spec: TabularReportSpec,
    dateFormat: DateFormatOption,
    currency: CurrencyOption,
    outputStream: OutputStream,
  ) {
    val pdf = PdfDocument()
    try {
      val headerBgPaint = Paint().apply { color = Color.parseColor("#0F5132") }
      val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 13.5f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      }
      val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#D1FAE5")
        textSize = 9f
      }
      val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#475569")
        textSize = 8f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      }
      val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0F172A")
        textSize = 10.5f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
      }
      val tableHeaderBgPaint = Paint().apply { color = Color.parseColor("#E2E8F0") }
      val tableHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0F172A")
        textSize = 8f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      }
      val rowTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0F172A")
        textSize = 8f
      }
      val moneyNeutralPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0F172A")
        textSize = 8f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.RIGHT
      }
      val moneyPosPaint = Paint(moneyNeutralPaint).apply { color = Color.parseColor("#15803D") }
      val moneyNegPaint = Paint(moneyNeutralPaint).apply { color = Color.parseColor("#B91C1C") }
      val altRowPaint = Paint().apply { color = Color.parseColor("#F8FAFC") }
      val totalsBgPaint = Paint().apply { color = Color.parseColor("#ECFDF5") }
      val borderPaint = Paint().apply {
        color = Color.parseColor("#CBD5E1")
        strokeWidth = 0.8f
        style = Paint.Style.STROKE
      }
      val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#64748B")
        textSize = 8f
      }

      val totalWeight = spec.columns.sumOf { it.widthChars }.coerceAtLeast(1)
      val colWidths = spec.columns.map { (it.widthChars.toFloat() / totalWeight) * CONTENT_WIDTH }

      val allRows = buildList {
        addAll(spec.rows)
        spec.totalsRow?.let { add(it) }
      }

      val rowHeight = 20f
      val bottomLimit = PAGE_HEIGHT - 44f
      val hasCards = spec.summaryCards.isNotEmpty()
      val firstPageStartY = if (hasCards) 166f else 112f
      val nextPageStartY = 76f

      val pageChunks = mutableListOf<List<Int>>()
      if (allRows.isEmpty()) {
        pageChunks.add(emptyList())
      } else {
        var idx = 0
        var first = true
        while (idx < allRows.size) {
          val available = bottomLimit - (if (first) firstPageStartY else nextPageStartY)
          val count = (available / rowHeight).toInt().coerceAtLeast(1)
          val end = (idx + count).coerceAtMost(allRows.size)
          pageChunks += (idx until end).toList()
          idx = end
          first = false
        }
      }

      val totalPages = pageChunks.size

      pageChunks.forEachIndexed { pageIndex, rowIndices ->
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageIndex + 1).create()
        val page = pdf.startPage(pageInfo)
        val canvas = page.canvas

        var y = MARGIN
        val fullTitle = "${spec.businessName} — ${spec.reportTitle}"
        if (pageIndex == 0) {
          val bannerHeight = 58f
          canvas.drawRoundRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + bannerHeight, 8f, 8f, headerBgPaint)
          canvas.drawText(truncateText(fullTitle, titlePaint, CONTENT_WIDTH - 24f), MARGIN + 12f, y + 22f, titlePaint)
          canvas.drawText(
            truncateText("Period: ${spec.periodLabel}   |   Date: ${spec.reportDateLabel}", metaPaint, CONTENT_WIDTH - 24f),
            MARGIN + 12f,
            y + 41f,
            metaPaint,
          )
          y += bannerHeight + 10f

          if (hasCards) {
            val cards = spec.summaryCards.take(4)
            val gap = 8f
            val cardWidth = (CONTENT_WIDTH - gap * (cards.size - 1)) / cards.size.toFloat()
            val cardHeight = 44f
            cards.forEachIndexed { cIdx, card ->
              val left = MARGIN + cIdx * (cardWidth + gap)
              canvas.drawRoundRect(left, y, left + cardWidth, y + cardHeight, 6f, 6f, altRowPaint)
              canvas.drawRoundRect(left, y, left + cardWidth, y + cardHeight, 6f, 6f, borderPaint)
              canvas.drawText(truncateText(card.label.uppercase(), labelPaint, cardWidth - 14f), left + 7f, y + 15f, labelPaint)
              valuePaint.color =
                when (card.tone) {
                  1 -> Color.parseColor("#15803D")
                  2 -> Color.parseColor("#B91C1C")
                  else -> Color.parseColor("#0F172A")
                }
              val valStr = AccountingFormatters.formatCurrency(card.amountPaise, currency)
              canvas.drawText(truncateText(valStr, valuePaint, cardWidth - 14f), left + 7f, y + 34f, valuePaint)
            }
            y += cardHeight + 12f
          }
        } else {
          canvas.drawText(truncateText("$fullTitle (Continued)", tableHeaderPaint, CONTENT_WIDTH), MARGIN, y + 14f, tableHeaderPaint)
          y += 24f
        }

        // Table Header
        val hdrHeight = 22f
        canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + hdrHeight, tableHeaderBgPaint)
        canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + hdrHeight, borderPaint)
        var x = MARGIN
        spec.columns.forEachIndexed { cIdx, col ->
          val w = colWidths[cIdx]
          val hdrText = truncateText(col.header, tableHeaderPaint, w - 8f)
          if (col.rightAligned) {
            drawRightAligned(canvas, hdrText, x + w - 4f, y + 14.5f, tableHeaderPaint)
          } else {
            canvas.drawText(hdrText, x + 4f, y + 14.5f, tableHeaderPaint)
          }
          x += w
        }
        y += hdrHeight

        if (rowIndices.isEmpty()) {
          canvas.drawText("No records matching this report.", MARGIN + 8f, y + 18f, rowTextPaint)
        } else {
          rowIndices.forEachIndexed { localIdx, rIdx ->
            val isTotals = spec.totalsRow != null && rIdx == allRows.lastIndex
            if (isTotals) {
              canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + rowHeight, totalsBgPaint)
            } else if (localIdx % 2 == 1) {
              canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + rowHeight, altRowPaint)
            }

            val rowCells = allRows[rIdx]
            var colX = MARGIN
            val baseline = y + rowHeight - 6f
            spec.columns.forEachIndexed { cIdx, col ->
              val w = colWidths[cIdx]
              val cell = rowCells.getOrNull(cIdx)
              when (cell) {
                is TabularExportCell.Text -> {
                  val p = if (isTotals || cell.bold) tableHeaderPaint else rowTextPaint
                  val txt = truncateText(cell.text, p, w - 8f)
                  if (col.rightAligned) drawRightAligned(canvas, txt, colX + w - 4f, baseline, p)
                  else canvas.drawText(txt, colX + 4f, baseline, p)
                }
                is TabularExportCell.Money -> {
                  val p =
                    when (cell.tone) {
                      1 -> moneyPosPaint
                      2 -> moneyNegPaint
                      else -> moneyNeutralPaint
                    }
                  val str = AccountingFormatters.formatCurrency(cell.paise, currency)
                  canvas.drawText(truncateText(str, p, w - 6f), colX + w - 4f, baseline, p)
                }
                null -> Unit
              }
              colX += w
            }
            canvas.drawLine(MARGIN, y + rowHeight, PAGE_WIDTH - MARGIN, y + rowHeight, borderPaint)
            y += rowHeight
          }
        }

        val generatedDate = AccountingFormatters.formatIsoDate(AccountingFormatters.todayIso(), dateFormat)
        canvas.drawText("Generated on $generatedDate", MARGIN, PAGE_HEIGHT - 20f, footerPaint)
        val pageLabel = "Page ${pageIndex + 1} of $totalPages"
        canvas.drawText(pageLabel, PAGE_WIDTH - MARGIN - footerPaint.measureText(pageLabel), PAGE_HEIGHT - 20f, footerPaint)

        pdf.finishPage(page)
      }

      pdf.writeTo(outputStream)
    } finally {
      pdf.close()
    }
  }

  fun writeCashBookPdf(
    report: CashBookReport,
    dateFormat: DateFormatOption,
    currency: CurrencyOption,
    outputStream: OutputStream,
  ) {
    val biz = report.business
    val metaLines = buildList {
      val contact = listOfNotNull(
        biz.address?.takeIf { it.isNotBlank() },
        biz.mobile?.takeIf { it.isNotBlank() },
        biz.gstin?.takeIf { it.isNotBlank() }?.let { "GSTIN: $it" },
      ).joinToString("  •  ")
      if (contact.isNotBlank()) add(contact)
      val genDate = AccountingFormatters.formatIsoDate(AccountingFormatters.todayIso(), dateFormat)
      add("Period: ${report.periodLabel}   |   FY: ${biz.financialYear}   |   Generated: $genDate")
    }

    writePaginatedPdf(
      title = "${biz.name} — Cash Book Statement",
      metaLines = metaLines,
      openingPaise = report.periodOpeningBalancePaise,
      cashInPaise = report.periodCashInPaise,
      cashOutPaise = report.periodCashOutPaise,
      closingPaise = report.periodClosingBalancePaise,
      rows = report.rowsChronological,
      includeLedgerColumn = true,
      dateFormat = dateFormat,
      currency = currency,
      outputStream = outputStream,
    )
  }

  fun writeLedgerPdf(
    summary: LedgerSummary,
    periodLabel: String,
    dateFormat: DateFormatOption,
    currency: CurrencyOption,
    outputStream: OutputStream,
  ) {
    val genDate = AccountingFormatters.formatIsoDate(AccountingFormatters.todayIso(), dateFormat)
    val metaLines = buildList {
      add("Ledger Account: ${summary.ledger.name} (${summary.ledger.resolvedCategory.label})")
      add("Period: $periodLabel   |   Generated: $genDate")
      summary.ledger.notes?.takeIf { it.isNotBlank() }?.let { add("Notes: $it") }
    }

    writePaginatedPdf(
      title = "${summary.businessName} — Ledger Statement",
      metaLines = metaLines,
      openingPaise = summary.periodOpeningBalancePaise,
      cashInPaise = summary.totalCashInPaise,
      cashOutPaise = summary.totalCashOutPaise,
      closingPaise = summary.closingBalancePaise,
      rows = summary.rowsChronological,
      includeLedgerColumn = false,
      dateFormat = dateFormat,
      currency = currency,
      outputStream = outputStream,
    )
  }

  private fun writePaginatedPdf(
    title: String,
    metaLines: List<String>,
    openingPaise: Long,
    cashInPaise: Long,
    cashOutPaise: Long,
    closingPaise: Long,
    rows: List<TransactionWithBalance>,
    includeLedgerColumn: Boolean,
    dateFormat: DateFormatOption,
    currency: CurrencyOption,
    outputStream: OutputStream,
  ) {
    val pdf = PdfDocument()
    try {
      val headerBgPaint = Paint().apply { color = Color.parseColor("#0F5132") }
      val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 14f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      }
      val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#D1FAE5")
        textSize = 9.5f
      }
      val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#475569")
        textSize = 8.5f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      }
      val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0F172A")
        textSize = 11f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
      }
      val tableHeaderBgPaint = Paint().apply { color = Color.parseColor("#E2E8F0") }
      val tableHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0F172A")
        textSize = 8.5f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      }
      val rowTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0F172A")
        textSize = 8.5f
      }
      val cashInPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#15803D")
        textSize = 8.5f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.RIGHT
      }
      val cashOutPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#B91C1C")
        textSize = 8.5f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.RIGHT
      }
      val balancePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0F172A")
        textSize = 8.5f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.RIGHT
      }
      val altRowPaint = Paint().apply { color = Color.parseColor("#F8FAFC") }
      val borderPaint = Paint().apply {
        color = Color.parseColor("#CBD5E1")
        strokeWidth = 0.8f
        style = Paint.Style.STROKE
      }
      val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#64748B")
        textSize = 8f
      }

      val rowHeight = 20f
      val bottomLimit = PAGE_HEIGHT - 44f
      val firstPageStartY = 178f
      val nextPageStartY = 76f

      val pageChunks = mutableListOf<List<TransactionWithBalance>>()
      if (rows.isEmpty()) {
        pageChunks.add(emptyList())
      } else {
        var idx = 0
        var first = true
        while (idx < rows.size) {
          val available = bottomLimit - (if (first) firstPageStartY else nextPageStartY)
          val count = (available / rowHeight).toInt().coerceAtLeast(1)
          val end = (idx + count).coerceAtMost(rows.size)
          pageChunks += rows.subList(idx, end)
          idx = end
          first = false
        }
      }

      val totalPages = pageChunks.size

      pageChunks.forEachIndexed { pageIndex, chunk ->
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageIndex + 1).create()
        val page = pdf.startPage(pageInfo)
        val canvas = page.canvas

        var y = MARGIN
        if (pageIndex == 0) {
          val bannerHeight = 34f + (metaLines.size * 13f) + 12f
          canvas.drawRoundRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + bannerHeight, 8f, 8f, headerBgPaint)
          canvas.drawText(truncateText(title, titlePaint, CONTENT_WIDTH - 24f), MARGIN + 12f, y + 22f, titlePaint)
          var metaY = y + 39f
          for (line in metaLines) {
            canvas.drawText(truncateText(line, metaPaint, CONTENT_WIDTH - 24f), MARGIN + 12f, metaY, metaPaint)
            metaY += 13f
          }
          y += bannerHeight + 10f

          val gap = 8f
          val cardWidth = (CONTENT_WIDTH - gap * 3) / 4f
          val cardHeight = 46f
          val cards = listOf(
            Triple("OPENING BALANCE", AccountingFormatters.formatCurrency(openingPaise, currency), Color.parseColor("#0F172A")),
            Triple("TOTAL CASH IN", AccountingFormatters.formatCurrency(cashInPaise, currency), Color.parseColor("#15803D")),
            Triple("TOTAL CASH OUT", AccountingFormatters.formatCurrency(cashOutPaise, currency), Color.parseColor("#B91C1C")),
            Triple("CLOSING BALANCE", AccountingFormatters.formatCurrency(closingPaise, currency), Color.parseColor("#0F5132")),
          )
          cards.forEachIndexed { cIdx, (lbl, valStr, valColor) ->
            val left = MARGIN + cIdx * (cardWidth + gap)
            canvas.drawRoundRect(left, y, left + cardWidth, y + cardHeight, 6f, 6f, altRowPaint)
            canvas.drawRoundRect(left, y, left + cardWidth, y + cardHeight, 6f, 6f, borderPaint)
            canvas.drawText(lbl, left + 8f, y + 16f, labelPaint)
            valuePaint.color = valColor
            canvas.drawText(truncateText(valStr, valuePaint, cardWidth - 16f), left + 8f, y + 35f, valuePaint)
          }
          y += cardHeight + 12f
        } else {
          canvas.drawText(truncateText("$title (Continued)", tableHeaderPaint, CONTENT_WIDTH), MARGIN, y + 14f, tableHeaderPaint)
          y += 24f
        }

        y = drawTableHeader(canvas, y, includeLedgerColumn, tableHeaderBgPaint, tableHeaderPaint, borderPaint)

        if (chunk.isEmpty()) {
          canvas.drawText("No transactions recorded in this period.", MARGIN + 8f, y + 18f, rowTextPaint)
        } else {
          chunk.forEachIndexed { rIdx, entry ->
            if (rIdx % 2 == 1) {
              canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + rowHeight, altRowPaint)
            }
            drawTransactionRow(
              canvas = canvas,
              top = y,
              rowHeight = rowHeight,
              entry = entry,
              includeLedgerColumn = includeLedgerColumn,
              dateFormat = dateFormat,
              currency = currency,
              rowTextPaint = rowTextPaint,
              cashInPaint = cashInPaint,
              cashOutPaint = cashOutPaint,
              balancePaint = balancePaint,
            )
            canvas.drawLine(MARGIN, y + rowHeight, PAGE_WIDTH - MARGIN, y + rowHeight, borderPaint)
            y += rowHeight
          }
        }

        val generatedDate = AccountingFormatters.formatIsoDate(AccountingFormatters.todayIso(), dateFormat)
        canvas.drawText("Generated on $generatedDate", MARGIN, PAGE_HEIGHT - 20f, footerPaint)
        val pageLabel = "Page ${pageIndex + 1} of $totalPages"
        val pageLabelWidth = footerPaint.measureText(pageLabel)
        canvas.drawText(pageLabel, PAGE_WIDTH - MARGIN - pageLabelWidth, PAGE_HEIGHT - 20f, footerPaint)

        pdf.finishPage(page)
      }

      pdf.writeTo(outputStream)
    } finally {
      pdf.close()
    }
  }

  private fun drawTableHeader(
    canvas: Canvas,
    top: Float,
    includeLedgerColumn: Boolean,
    bgPaint: Paint,
    textPaint: Paint,
    borderPaint: Paint,
  ): Float {
    val height = 22f
    canvas.drawRect(MARGIN, top, PAGE_WIDTH - MARGIN, top + height, bgPaint)
    canvas.drawRect(MARGIN, top, PAGE_WIDTH - MARGIN, top + height, borderPaint)
    val baseline = top + 14.5f

    if (includeLedgerColumn) {
      canvas.drawText("Date", MARGIN + 6f, baseline, textPaint)
      canvas.drawText("Ledger", MARGIN + 68f, baseline, textPaint)
      canvas.drawText("Narration", MARGIN + 166f, baseline, textPaint)
      drawRightAligned(canvas, "Cash In", MARGIN + 365f, baseline, textPaint)
      drawRightAligned(canvas, "Cash Out", MARGIN + 440f, baseline, textPaint)
      drawRightAligned(canvas, "Balance", PAGE_WIDTH - MARGIN - 6f, baseline, textPaint)
    } else {
      canvas.drawText("Date", MARGIN + 6f, baseline, textPaint)
      canvas.drawText("Narration", MARGIN + 76f, baseline, textPaint)
      drawRightAligned(canvas, "Cash In", MARGIN + 355f, baseline, textPaint)
      drawRightAligned(canvas, "Cash Out", MARGIN + 435f, baseline, textPaint)
      drawRightAligned(canvas, "Balance", PAGE_WIDTH - MARGIN - 6f, baseline, textPaint)
    }
    return top + height
  }

  private fun drawTransactionRow(
    canvas: Canvas,
    top: Float,
    rowHeight: Float,
    entry: TransactionWithBalance,
    includeLedgerColumn: Boolean,
    dateFormat: DateFormatOption,
    currency: CurrencyOption,
    rowTextPaint: Paint,
    cashInPaint: Paint,
    cashOutPaint: Paint,
    balancePaint: Paint,
  ) {
    val baseline = top + rowHeight - 6f
    val txn = entry.transaction
    val dateStr = AccountingFormatters.formatIsoDate(txn.dateIso, dateFormat)
    val isCashIn =
      txn.resolvedTransferType == com.example.model.BankTransferType.BANK_TO_CASH ||
        (txn.resolvedTransferType != com.example.model.BankTransferType.CASH_TO_BANK &&
          txn.transactionType == TransactionType.CASH_IN)
    val amountStr = AccountingFormatters.formatCurrency(txn.amountPaise, currency)
    val balanceStr = AccountingFormatters.formatCurrency(entry.runningBalancePaise, currency)
    val narrWithRef = buildString {
      txn.referenceNumber?.takeIf { it.isNotBlank() }?.let { append("[$it] ") }
      append(txn.narration.orEmpty())
    }.ifBlank { "—" }

    canvas.drawText(dateStr, MARGIN + 6f, baseline, rowTextPaint)
    if (includeLedgerColumn) {
      canvas.drawText(truncateText(txn.ledgerName, rowTextPaint, 92f), MARGIN + 68f, baseline, rowTextPaint)
      canvas.drawText(truncateText(narrWithRef, rowTextPaint, 128f), MARGIN + 166f, baseline, rowTextPaint)
      if (isCashIn) {
        canvas.drawText(amountStr, MARGIN + 365f, baseline, cashInPaint)
      } else {
        canvas.drawText(amountStr, MARGIN + 440f, baseline, cashOutPaint)
      }
      canvas.drawText(balanceStr, PAGE_WIDTH - MARGIN - 6f, baseline, balancePaint)
    } else {
      canvas.drawText(truncateText(narrWithRef, rowTextPaint, 200f), MARGIN + 76f, baseline, rowTextPaint)
      if (isCashIn) {
        canvas.drawText(amountStr, MARGIN + 355f, baseline, cashInPaint)
      } else {
        canvas.drawText(amountStr, MARGIN + 435f, baseline, cashOutPaint)
      }
      canvas.drawText(balanceStr, PAGE_WIDTH - MARGIN - 6f, baseline, balancePaint)
    }
  }

  private fun drawRightAligned(canvas: Canvas, text: String, rightX: Float, y: Float, paint: Paint) {
    val width = paint.measureText(text)
    canvas.drawText(text, rightX - width, y, paint)
  }

  private fun truncateText(text: String, paint: Paint, maxWidth: Float): String {
    if (paint.measureText(text) <= maxWidth) return text
    var end = text.length
    while (end > 1 && paint.measureText(text.substring(0, end) + "…") > maxWidth) {
      end--
    }
    return text.substring(0, end.coerceAtLeast(0)) + "…"
  }
}
