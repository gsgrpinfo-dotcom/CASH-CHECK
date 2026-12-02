package com.example.export

import com.example.domain.AccountingFormatters
import com.example.model.CashBookReport
import com.example.model.CurrencyOption
import com.example.model.DateFormatOption
import com.example.model.LedgerSummary
import com.example.model.TransactionType
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class TabularExportColumn(
  val header: String,
  val widthChars: Int,
  val rightAligned: Boolean = false,
)

sealed interface TabularExportCell {
  data class Text(val text: String, val bold: Boolean = false, val colorTone: Int = 0) : TabularExportCell
  data class Money(val paise: Long, val tone: Int = 0, val bold: Boolean = false) : TabularExportCell
}

data class TabularSummaryCard(
  val label: String,
  val amountPaise: Long,
  val tone: Int = 0, // 0 = neutral, 1 = positive/green, 2 = negative/red
)

data class TabularReportSpec(
  val businessName: String,
  val reportTitle: String,
  val periodLabel: String,
  val reportDateLabel: String,
  val summaryCards: List<TabularSummaryCard>,
  val columns: List<TabularExportColumn>,
  val rows: List<List<TabularExportCell>>,
  val totalsRow: List<TabularExportCell>? = null,
)

object XlsxGenerator {

  private sealed interface CellValue {
    data class Text(val value: String, val style: Int = 0) : CellValue
    data class Number(val value: Double, val style: Int = 4) : CellValue
  }

  fun writeGenericReportXlsx(
    spec: TabularReportSpec,
    currency: CurrencyOption,
    outputStream: OutputStream,
  ) {
    val rows = mutableListOf<List<CellValue>>()
    rows += listOf(CellValue.Text("${spec.businessName} — ${spec.reportTitle}", style = 1))
    rows += listOf(CellValue.Text("Period: ${spec.periodLabel}   |   Report Date: ${spec.reportDateLabel}", style = 2))
    rows.add(emptyList())

    if (spec.summaryCards.isNotEmpty()) {
      rows += spec.summaryCards.map { CellValue.Text(it.label, style = 3) }
      rows += spec.summaryCards.map { card ->
        val st = when (card.tone) {
          1 -> 6
          2 -> 7
          else -> 5
        }
        CellValue.Number(AccountingFormatters.paiseToDouble(card.amountPaise), style = st)
      }
      rows.add(emptyList())
    }

    rows += spec.columns.map { col ->
      val label = if (col.rightAligned) "${col.header} (${currency.symbol})" else col.header
      CellValue.Text(label, style = 3)
    }

    for (r in spec.rows) {
      rows += r.map { cell ->
        when (cell) {
          is TabularExportCell.Text -> CellValue.Text(cell.text, style = if (cell.bold) 2 else 0)
          is TabularExportCell.Money -> {
            val st = when {
              cell.tone == 1 -> 6
              cell.tone == 2 -> 7
              cell.bold -> 5
              else -> 4
            }
            CellValue.Number(AccountingFormatters.paiseToDouble(cell.paise), style = st)
          }
        }
      }
    }

    spec.totalsRow?.let { totals ->
      rows += totals.map { cell ->
        when (cell) {
          is TabularExportCell.Text -> CellValue.Text(cell.text, style = 2)
          is TabularExportCell.Money -> {
            val st = when (cell.tone) {
              1 -> 6
              2 -> 7
              else -> 5
            }
            CellValue.Number(AccountingFormatters.paiseToDouble(cell.paise), style = st)
          }
        }
      }
    }

    writeWorkbook(
      sheetName = spec.reportTitle.take(30),
      rows = rows,
      colWidths = spec.columns.map { it.widthChars },
      currency = currency,
      outputStream = outputStream,
    )
  }

  fun writeCashBookXlsx(
    report: CashBookReport,
    dateFormat: DateFormatOption,
    currency: CurrencyOption,
    outputStream: OutputStream,
  ) {
    val rows = mutableListOf<List<CellValue>>()
    val biz = report.business

    rows += listOf(CellValue.Text("${biz.name} — Cash Book Statement", style = 1))
    val addressLine = listOfNotNull(
      biz.address?.takeIf { it.isNotBlank() },
      biz.mobile?.takeIf { it.isNotBlank() },
      biz.gstin?.takeIf { it.isNotBlank() }?.let { "GSTIN: $it" },
    ).joinToString(" | ")
    if (addressLine.isNotBlank()) {
      rows += listOf(CellValue.Text(addressLine, style = 2))
    }
    val genDate = AccountingFormatters.formatIsoDate(AccountingFormatters.todayIso(), dateFormat)
    rows += listOf(CellValue.Text("Period: ${report.periodLabel}   |   FY: ${biz.financialYear}   |   Report Date: $genDate", style = 2))
    rows.add(emptyList())

    rows += listOf(
      CellValue.Text("Opening Balance", style = 3),
      CellValue.Text("Total Cash In (Debit)", style = 3),
      CellValue.Text("Total Cash Out (Credit)", style = 3),
      CellValue.Text("Closing Balance", style = 3),
    )
    rows += listOf(
      CellValue.Number(AccountingFormatters.paiseToDouble(report.periodOpeningBalancePaise), style = 5),
      CellValue.Number(AccountingFormatters.paiseToDouble(report.periodCashInPaise), style = 6),
      CellValue.Number(AccountingFormatters.paiseToDouble(report.periodCashOutPaise), style = 7),
      CellValue.Number(AccountingFormatters.paiseToDouble(report.periodClosingBalancePaise), style = 5),
    )
    rows.add(emptyList())

    rows += listOf(
      CellValue.Text("Date", style = 3),
      CellValue.Text("Mode", style = 3),
      CellValue.Text("Ref No.", style = 3),
      CellValue.Text("Ledger Name", style = 3),
      CellValue.Text("Narration", style = 3),
      CellValue.Text("Cash In (${currency.symbol})", style = 3),
      CellValue.Text("Cash Out (${currency.symbol})", style = 3),
      CellValue.Text("Running Balance (${currency.symbol})", style = 3),
    )

    for (row in report.rowsChronological) {
      val txn = row.transaction
      val isCashIn =
        txn.resolvedTransferType == com.example.model.BankTransferType.BANK_TO_CASH ||
          (txn.resolvedTransferType != com.example.model.BankTransferType.CASH_TO_BANK &&
            txn.transactionType == TransactionType.CASH_IN)
      rows += listOf(
        CellValue.Text(AccountingFormatters.formatIsoDate(txn.dateIso, dateFormat), style = 0),
        CellValue.Text(txn.resolvedPaymentMode.label, style = 0),
        CellValue.Text(txn.referenceNumber.orEmpty(), style = 0),
        CellValue.Text(txn.ledgerName, style = 0),
        CellValue.Text(txn.narration.orEmpty(), style = 0),
        if (isCashIn) CellValue.Number(AccountingFormatters.paiseToDouble(txn.amountPaise), style = 6) else CellValue.Text("", style = 0),
        if (!isCashIn) CellValue.Number(AccountingFormatters.paiseToDouble(txn.amountPaise), style = 7) else CellValue.Text("", style = 0),
        CellValue.Number(AccountingFormatters.paiseToDouble(row.runningBalancePaise), style = 4),
      )
    }

    rows += listOf(
      CellValue.Text("TOTAL", style = 2),
      CellValue.Text("", style = 2),
      CellValue.Text("", style = 2),
      CellValue.Text("", style = 2),
      CellValue.Text("${report.rowsChronological.size} entries", style = 2),
      CellValue.Number(AccountingFormatters.paiseToDouble(report.periodCashInPaise), style = 6),
      CellValue.Number(AccountingFormatters.paiseToDouble(report.periodCashOutPaise), style = 7),
      CellValue.Number(AccountingFormatters.paiseToDouble(report.periodClosingBalancePaise), style = 5),
    )

    val colWidths = listOf(14, 10, 14, 24, 34, 16, 16, 20)
    writeWorkbook(
      sheetName = "Cash Book",
      rows = rows,
      colWidths = colWidths,
      currency = currency,
      outputStream = outputStream,
    )
  }

  fun writeLedgerXlsx(
    summary: LedgerSummary,
    periodLabel: String,
    dateFormat: DateFormatOption,
    currency: CurrencyOption,
    outputStream: OutputStream,
  ) {
    val rows = mutableListOf<List<CellValue>>()
    val genDate = AccountingFormatters.formatIsoDate(AccountingFormatters.todayIso(), dateFormat)
    rows += listOf(CellValue.Text("${summary.businessName} — Ledger Statement", style = 1))
    rows += listOf(CellValue.Text("Ledger: ${summary.ledger.name} (${summary.ledger.resolvedCategory.label})   |   Period: $periodLabel   |   Report Date: $genDate", style = 2))
    if (!summary.ledger.notes.isNullOrBlank()) {
      rows += listOf(CellValue.Text("Notes: ${summary.ledger.notes}", style = 2))
    }
    rows.add(emptyList())

    rows += listOf(
      CellValue.Text("Opening Balance", style = 3),
      CellValue.Text("Total Cash In (Cr)", style = 3),
      CellValue.Text("Total Cash Out (Dr)", style = 3),
      CellValue.Text("Closing Balance", style = 3),
    )
    rows += listOf(
      CellValue.Number(AccountingFormatters.paiseToDouble(summary.periodOpeningBalancePaise), style = 5),
      CellValue.Number(AccountingFormatters.paiseToDouble(summary.totalCashInPaise), style = 6),
      CellValue.Number(AccountingFormatters.paiseToDouble(summary.totalCashOutPaise), style = 7),
      CellValue.Number(AccountingFormatters.paiseToDouble(summary.closingBalancePaise), style = 5),
    )
    rows.add(emptyList())

    rows += listOf(
      CellValue.Text("Date", style = 3),
      CellValue.Text("Ref No.", style = 3),
      CellValue.Text("Narration", style = 3),
      CellValue.Text("Cash In (${currency.symbol})", style = 3),
      CellValue.Text("Cash Out (${currency.symbol})", style = 3),
      CellValue.Text("Running Balance (${currency.symbol})", style = 3),
    )

    for (row in summary.rowsChronological) {
      val txn = row.transaction
      val isCashIn = txn.transactionType == TransactionType.CASH_IN
      rows += listOf(
        CellValue.Text(AccountingFormatters.formatIsoDate(txn.dateIso, dateFormat), style = 0),
        CellValue.Text(txn.referenceNumber.orEmpty(), style = 0),
        CellValue.Text(txn.narration.orEmpty(), style = 0),
        if (isCashIn) CellValue.Number(AccountingFormatters.paiseToDouble(txn.amountPaise), style = 6) else CellValue.Text("", style = 0),
        if (!isCashIn) CellValue.Number(AccountingFormatters.paiseToDouble(txn.amountPaise), style = 7) else CellValue.Text("", style = 0),
        CellValue.Number(AccountingFormatters.paiseToDouble(row.runningBalancePaise), style = 4),
      )
    }

    rows += listOf(
      CellValue.Text("TOTAL", style = 2),
      CellValue.Text("", style = 2),
      CellValue.Text("${summary.rowsChronological.size} entries", style = 2),
      CellValue.Number(AccountingFormatters.paiseToDouble(summary.totalCashInPaise), style = 6),
      CellValue.Number(AccountingFormatters.paiseToDouble(summary.totalCashOutPaise), style = 7),
      CellValue.Number(AccountingFormatters.paiseToDouble(summary.closingBalancePaise), style = 5),
    )

    val colWidths = listOf(14, 14, 34, 16, 16, 20)
    writeWorkbook(
      sheetName = "Ledger Statement",
      rows = rows,
      colWidths = colWidths,
      currency = currency,
      outputStream = outputStream,
    )
  }

  fun toBytes(block: (OutputStream) -> Unit): ByteArray {
    val bos = ByteArrayOutputStream()
    block(bos)
    return bos.toByteArray()
  }

  private fun writeWorkbook(
    sheetName: String,
    rows: List<List<CellValue>>,
    colWidths: List<Int>,
    currency: CurrencyOption,
    outputStream: OutputStream,
  ) {
    ZipOutputStream(outputStream).use { zip ->
      addZipEntry(zip, "[Content_Types].xml", contentTypesXml())
      addZipEntry(zip, "_rels/.rels", rootRelsXml())
      addZipEntry(zip, "xl/workbook.xml", workbookXml(sheetName))
      addZipEntry(zip, "xl/_rels/workbook.xml.rels", workbookRelsXml())
      addZipEntry(zip, "xl/styles.xml", stylesXml(currency))
      addZipEntry(zip, "xl/worksheets/sheet1.xml", sheetXml(rows, colWidths))
    }
  }

  private fun addZipEntry(zip: ZipOutputStream, path: String, content: String) {
    zip.putNextEntry(ZipEntry(path))
    zip.write(content.toByteArray(Charsets.UTF_8))
    zip.closeEntry()
  }

  private fun contentTypesXml(): String =
    """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>"""

  private fun rootRelsXml(): String =
    """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

  private fun workbookXml(sheetName: String): String {
    val cleanName = sheetName.replace(Regex("[\\\\/*?:\\[\\]]"), " ").trim().ifEmpty { "Sheet1" }
    return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="${escapeXml(cleanName)}" sheetId="1" r:id="rId1"/>
  </sheets>
</workbook>"""
  }

  private fun workbookRelsXml(): String =
    """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""

  private fun stylesXml(currency: CurrencyOption): String {
    val numFmtPattern =
      if (currency == CurrencyOption.INR) {
        "&quot;₹&quot;#,##,##0.00;-&quot;₹&quot;#,##,##0.00"
      } else {
        "&quot;${escapeXml(currency.symbol)}&quot;#,##0.00;-&quot;${escapeXml(currency.symbol)}&quot;#,##0.00"
      }
    return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <numFmts count="1">
    <numFmt numFmtId="164" formatCode="$numFmtPattern"/>
  </numFmts>
  <fonts count="6">
    <font><sz val="10"/><color rgb="FF0F172A"/><name val="Calibri"/></font>
    <font><b/><sz val="14"/><color rgb="FF0F5132"/><name val="Calibri"/></font>
    <font><b/><sz val="10"/><color rgb="FF334155"/><name val="Calibri"/></font>
    <font><b/><sz val="10"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
    <font><b/><sz val="10"/><color rgb="FF15803D"/><name val="Calibri"/></font>
    <font><b/><sz val="10"/><color rgb="FFB91C1C"/><name val="Calibri"/></font>
  </fonts>
  <fills count="4">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF0F5132"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFF1F5F9"/></patternFill></fill>
  </fills>
  <borders count="2">
    <border><left/><right/><top/><bottom/><diagonal/></border>
    <border>
      <left style="thin"><color rgb="FFE2E8F0"/></left>
      <right style="thin"><color rgb="FFE2E8F0"/></right>
      <top style="thin"><color rgb="FFE2E8F0"/></top>
      <bottom style="thin"><color rgb="FFE2E8F0"/></bottom>
      <diagonal/>
    </border>
  </borders>
  <cellStyleXfs count="1">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
  </cellStyleXfs>
  <cellXfs count="8">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="1" applyBorder="1"/>
    <xf numFmtId="0" fontId="1" fillId="0" borderId="0" applyFont="1"/>
    <xf numFmtId="0" fontId="2" fillId="0" borderId="0" applyFont="1"/>
    <xf numFmtId="0" fontId="3" fillId="2" borderId="1" applyFont="1" applyFill="1" applyBorder="1"/>
    <xf numFmtId="164" fontId="0" fillId="0" borderId="1" applyNumberFormat="1" applyBorder="1"><alignment horizontal="right"/></xf>
    <xf numFmtId="164" fontId="2" fillId="3" borderId="1" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1"><alignment horizontal="right"/></xf>
    <xf numFmtId="164" fontId="4" fillId="0" borderId="1" applyNumberFormat="1" applyFont="1" applyBorder="1"><alignment horizontal="right"/></xf>
    <xf numFmtId="164" fontId="5" fillId="0" borderId="1" applyNumberFormat="1" applyFont="1" applyBorder="1"><alignment horizontal="right"/></xf>
  </cellXfs>
</styleSheet>"""
  }

  private fun sheetXml(rows: List<List<CellValue>>, colWidths: List<Int>): String {
    val sb = StringBuilder()
    sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
    sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
    sb.append("<cols>")
    colWidths.forEachIndexed { idx, width ->
      val colIdx = idx + 1
      sb.append("""<col min="$colIdx" max="$colIdx" width="$width" customWidth="1"/>""")
    }
    sb.append("</cols>")
    sb.append("<sheetData>")

    rows.forEachIndexed { rIdx, rowCells ->
      val rowNum = rIdx + 1
      sb.append("""<row r="$rowNum">""")
      rowCells.forEachIndexed { cIdx, cell ->
        val ref = "${colLetter(cIdx)}$rowNum"
        when (cell) {
          is CellValue.Text -> {
            sb.append("""<c r="$ref" s="${cell.style}" t="inlineStr"><is><t xml:space="preserve">${escapeXml(cell.value)}</t></is></c>""")
          }
          is CellValue.Number -> {
            sb.append("""<c r="$ref" s="${cell.style}" t="n"><v>${cell.value}</v></c>""")
          }
        }
      }
      sb.append("</row>")
    }

    sb.append("</sheetData></worksheet>")
    return sb.toString()
  }

  private fun colLetter(zeroBasedIndex: Int): String {
    var index = zeroBasedIndex
    val sb = StringBuilder()
    while (index >= 0) {
      sb.append(('A' + (index % 26)))
      index = (index / 26) - 1
    }
    return sb.reverse().toString()
  }

  private fun escapeXml(input: String): String =
    input
      .replace("&", "&amp;")
      .replace("<", "&lt;")
      .replace(">", "&gt;")
      .replace("\"", "&quot;")
      .replace("'", "&apos;")
}
