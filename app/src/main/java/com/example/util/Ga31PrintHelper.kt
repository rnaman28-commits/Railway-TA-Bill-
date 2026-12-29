package com.example.util

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.print.PrintAttributes
import android.print.PrintManager
import android.util.Base64
import android.util.Log
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.content.FileProvider
import com.example.model.BreakdownEntry
import com.example.model.ConvEntry
import com.example.model.TaEntry
import com.example.model.UserProfileDoc
import com.example.model.sortedChronologically
import com.example.util.RailwayFormatters.escHtml
import com.example.util.RailwayFormatters.formatDocxDate
import com.example.util.RailwayFormatters.formatHindiMonth
import com.example.util.RailwayFormatters.formatMonthName
import com.example.util.RailwayFormatters.formatShortDate
import com.example.util.RailwayFormatters.numberToIndianWords
import com.example.util.RailwayFormatters.numberToUpperWordsNoRupees
import java.io.File
import kotlin.math.roundToInt

object Ga31PrintHelper {

    private sealed interface RowItem {
        data class Ta(val entry: TaEntry) : RowItem
        data class Bd(val entry: BreakdownEntry) : RowItem
    }

    fun buildGa31TaHtml(
        profile: UserProfileDoc,
        month: String,
        taList: List<TaEntry>,
        bdList: List<BreakdownEntry>
    ): String {
        val rate = profile.rate.coerceAtLeast(1)
        val parts = month.split("-")
        val yearOnly = parts.getOrElse(0) { "2026" }
        val monthEng = formatMonthName(month).substringBefore(" ").uppercase()
        val monthHin = formatHindiMonth(month)

        val c70 = taList.count { it.percent == 70 }
        val c30 = taList.count { it.percent == 30 }
        val c100 = taList.count { it.percent == 100 } + bdList.size
        val cNil = taList.count { it.percent == 0 }

        val r70 = rate * 0.7
        val r30 = rate * 0.3
        val r100 = rate.toDouble()

        val sum70 = (r70 * c70).roundToInt()
        val sum30 = (r30 * c30).roundToInt()
        val sum100 = (r100 * c100).roundToInt()
        val grandTotal = sum70 + sum30 + sum100

        val sortedTa = taList.sortedChronologically()
        val sortedBd = bdList.sortedChronologically()
        val allDates = (sortedTa.map { it.date } + sortedBd.map { it.date }).distinct().sorted()
        val entries = buildList {
            allDates.forEach { dt ->
                sortedTa.filter { it.date == dt }.forEach { add(RowItem.Ta(it)) }
                sortedBd.filter { it.date == dt }.forEach { add(RowItem.Bd(it)) }
            }
        }

        val nilSummaryHtml = if (cNil > 0) {
            """<div>${cNil.toString().padStart(2, '0')} DAYS NIL (0%) &nbsp; Journey Only = <b>NIL</b></div>"""
        } else ""

        val summaryHtml = """
            <div style="text-align:left;font-size:10px;line-height:1.35;padding:3px 4px;">
              <div style="text-align:center;font-weight:bold;text-decoration:underline;margin-bottom:2px;">SUMMARY</div>
              <div style="font-size:9px;margin-bottom:2px;">Round off (Rate ₹$rate)</div>
              <div>${c70.toString().padStart(2, '0')} DAYS 70% &nbsp; ${"%.2f".format(r70)}*$c70 = <b>$sum70/-</b></div>
              <div>${c30.toString().padStart(2, '0')} DAYS 30% &nbsp; ${"%.2f".format(r30)}*$c30 = <b>$sum30/-</b></div>
              <div>${c100.toString().padStart(2, '0')} DAYS 100% ${r100.toInt()}*$c100 = <b>$sum100/-</b></div>
              $nilSummaryHtml
            </div>
        """.trimIndent()

        val empNameUpper = escHtml(profile.name.ifBlank { "____________________" }.uppercase())
        val empNameHin = escHtml(profile.nameHindi.ifBlank { profile.name }.ifBlank { "____________________" })
        val desigUpper = escHtml(profile.desig.ifBlank { "____________________" }.uppercase())
        val branchUpper = escHtml(profile.branch.ifBlank { "TRD" }.uppercase())
        val divUpper = escHtml(profile.division.ifBlank { "________" }.uppercase())
        val hqUpper = escHtml(profile.hq.ifBlank { "________" }.uppercase())
        val billUnitUpper = escHtml(profile.billUnit.ifBlank { "—" }.uppercase())
        val pfUpper = escHtml(profile.empid.ifBlank { "—" }.uppercase())

        val tableHeadHtml = """
            <thead>
              <tr>
                <th rowspan="2" style="width:64px;">माह और तारीख<br>Month &amp; Date</th>
                <th rowspan="2" style="width:80px;">गाड़ी का क्रमांक<br>Train No.</th>
                <th rowspan="2" style="width:45px;">प्रस्थान समय<br>Time Left</th>
                <th rowspan="2" style="width:45px;">आगमन समय<br>Time Arrived</th>
                <th colspan="2">स्टेशन / Station</th>
                <th rowspan="2" style="width:28px;">कि.मी.<br>Kms.</th>
                <th rowspan="2" style="width:42px;">दिन/रात<br>Day/Night</th>
                <th rowspan="2">यात्रा का उद्देश्य<br>Object of Journey</th>
                <th rowspan="2" style="width:54px;">दर<br>Rate</th>
                <th rowspan="2" style="width:112px;font-size:8.5px;">दूरी जिसके लिये प्राइवेट / सार्वजनिक सवारी का उपयोग किया गया<br>Distance for which Private/Public conveyance is used</th>
                <th rowspan="2" style="width:94px;font-size:8.5px;">दूरी-अनुसूची के मद 20 का संदर्भ<br>Reference to Item 20 in Schedule of Distance</th>
              </tr>
              <tr>
                <th style="width:52px;">से<br>From</th>
                <th style="width:52px;">तक<br>To</th>
              </tr>
              <tr style="font-size:9.5px;background:#f8fafc;">
                <th>1</th><th>2</th><th>3</th><th>4</th><th>5</th><th>6</th><th>7</th><th>8</th><th>9</th><th>10</th><th>11</th><th>12</th>
              </tr>
            </thead>
        """.trimIndent()

        val frontHeaderHtml = """
            <div style="font-size:9.5px;display:flex;justify-content:space-between;align-items:flex-start;margin-bottom:2px;">
              <div style="font-weight:bold;">
                जी.ए.31 एस आर सी / जी 1677 / जी 69 एफ / जी 69 एफ / ए<br>
                GA 31 SRC / G 1677 / G 69 F / G 69 F/A
              </div>
              <div style="text-align:center;flex:1;">
                <div style="font-size:15px;font-weight:bold;letter-spacing:0.4px;">यात्रा भत्ता जर्नल &nbsp; TRAVELLING ALLOWANCE JOURNAL</div>
                <div style="font-size:12px;font-weight:bold;margin-top:1px;">पश्चिम मध्य रेलवे / West Central Railway</div>
              </div>
              <div style="text-align:right;font-size:10px;">
                नियम जिससे शासित है / Rule by which governed<br>
                <span class="dotted-fill" style="min-width:110px;">RAILWAY ACT</span>
              </div>
            </div>

            <div style="font-size:11px;margin:4px 0 3px;display:flex;justify-content:space-between;flex-wrap:wrap;gap:6px;">
              <div>शाखा / Branch <span class="dotted-fill" style="min-width:75px;">$branchUpper</span></div>
              <div>मंडल/जिला / Division/District <span class="dotted-fill" style="min-width:95px;">$divUpper</span></div>
              <div>बिल यूनिट / Bill Unit <span class="dotted-fill" style="min-width:80px;">$billUnitUpper</span></div>
              <div>मुख्यालय / Headquarters <span class="dotted-fill" style="min-width:120px;">$hqUpper</span></div>
            </div>

            <div style="font-size:11px;line-height:1.45;margin-bottom:3px;">
              <div>
                <span class="dotted-fill" style="min-width:210px;">$empNameHin</span>
                द्वारा किये गये कार्यों का जर्नल, जिनके बारे में
                <span class="dotted-fill" style="min-width:95px;">${escHtml(monthHin)}</span>
                <span class="dotted-fill" style="min-width:55px;">${escHtml(yearOnly)}</span>
                के लिये भत्ता मांगा गया है ।
              </div>
              <div>
                Journal of duties performed by
                <span class="dotted-fill" style="min-width:225px;">$empNameUpper</span>
                for which allowance for
                <span class="dotted-fill" style="min-width:110px;">${escHtml(monthEng)}</span>
                <span class="dotted-fill" style="min-width:55px;">${escHtml(yearOnly)}</span>
                is claimed.
              </div>
            </div>

            <div style="font-size:11px;margin-bottom:5px;display:flex;justify-content:space-between;flex-wrap:wrap;gap:8px;">
              <div>पदनाम / Designation <span class="dotted-fill" style="min-width:150px;">$desigUpper</span></div>
              <div>वेतन / Pay <span class="dotted-fill" style="min-width:95px;">${escHtml(profile.basic.ifBlank { "—" })}/-</span></div>
              <div>PF NO. <span class="dotted-fill" style="min-width:130px;">$pfUpper</span></div>
            </div>
        """.trimIndent()

        val signBlockHtml = """
            <div class="sign-block" style="margin-top:8px;font-size:9.8px;line-height:1.35;">
              <p style="margin:0 0 3px;text-align:justify;">
                मैं प्रमाणित करता हूं कि उपर्युक्त <span class="dotted-fill" style="min-width:155px;">$empNameHin</span> उस अवधि के दौरान, जिसके लिये इस बिल में भत्ता मांगा गया है रेलवे के कार्य से ड्यूटी पर मुख्यालय स्टेशन से बाहर गया था । इस अधिकारी ने रेलमार्ग/समुद्रमार्ग/सड़क-वाहन/वायुमार्ग से यात्रा की और इसे मुफ्त पास या सरकारी स्थानीय निधि या भारत सरकार के खर्च पर यात्रा करने की सुविधा दी गयी/नही दी गयी थी । मैं प्रमाणित करता हूं कि ड्यूटी पास पर की गयी यात्रा तथा विराम के बारे में जिसके लिये इस बिल में यात्रा भत्ता / दैनिक भत्ता मांगा गया हैं, किसी भी स्त्रोत से कोई यात्रा भत्ता / दैनिक भत्ता या अन्य पारिश्रमिक नहीं लिया गया है ।
              </p>
              <p style="margin:0 0 22px;text-align:justify;">
                I hereby certify that above mentioned <span class="dotted-fill" style="min-width:165px;">$empNameUpper</span> was absent on duty from his headquarter’s station during the period charged for in this bill on railway business and that the officer performed the journey by Rail/Sea/Road/Air and was allowed/not allowed Free Pass or Locomotion at the Expenses of Government Local Fund or Govt. of India. I certify that no TA/DA or any other remuneration has been drawn from any other source in respect of the journeys performed on Duty Pass and also for the halts for which TA/DA has been claimed in this bill.
              </p>
              <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:12px;text-align:center;font-size:10px;margin-bottom:6px;">
                <div style="flex:1;">......................................................<br><b>प्रति हस्ताक्षरित / Countersigned</b></div>
                <div style="flex:1;">......................................................<br><b>नियंत्रक अधिकारी / Controlling Officer</b></div>
                <div style="flex:1;">......................................................<br><b>कार्यालय-प्रमुख / Head of Office</b></div>
                <div style="flex:1;">......................................................<br><b>भत्ता मांगने वाले अधिकारी का हस्ताक्षर</b><br><b>Signature of Officer Claiming T.A.</b></div>
              </div>
              <div style="font-size:9px;line-height:1.3;border-top:1px dashed #666;padding-top:3px;">
                <b>टिप्पणी :-</b> किसी एक रेलवे से दूसरी रेलवे पर स्थानान्तरण होने पर यात्रा भत्ता बिल पर यह प्रमाणित किया जाना चाहिये कि मुफ्त पास या सरकारी खर्च पर यात्रा करने की सुविधा दी गयी थी या नहीं ।<br>
                <b>Note :-</b> On transfer from one Railway to another, certificate whether or not a Free Pass or Locomotion at Government Expenses was allowed or not should be recorded on T.A. Bills.
              </div>
            </div>
        """.trimIndent()

        val pages = paginateGa31Entries(entries)
        var runningRawSum = 0.0
        var prevCarryForward = 0

        val pagesHtml = if (entries.isEmpty()) {
            """
            <div class="ga31-page">
              $frontHeaderHtml
              <table class="rail-table">
                $tableHeadHtml
                <tbody>
                  <tr>
                    <td colspan="10" style="padding:26px;color:#555;font-size:12px;">No TA journey entries added for ${escHtml(monthEng)} ${escHtml(yearOnly)}.</td>
                    <td colspan="2" style="vertical-align:top;">$summaryHtml</td>
                  </tr>
                  <tr>
                    <td colspan="9" style="text-align:left;padding:5px 8px;font-weight:bold;font-size:10.5px;">
                      IN WORDS: ${escHtml(numberToUpperWordsNoRupees(0.0))}
                    </td>
                    <td style="white-space:nowrap;text-align:center;padding:5px 4px;font-weight:bold;font-size:11px;">
                      total=0
                    </td>
                    <td colspan="2"></td>
                  </tr>
                </tbody>
              </table>
              $signBlockHtml
            </div>
            """.trimIndent()
        } else {
            pages.mapIndexed { pageIdx, pageRows ->
                val isFirstPage = pageIdx == 0
                val isLastPage = pageIdx == pages.lastIndex
                val pageWeight = pageRows.sumOf { rowLineWeight(it) }
                val pageRawSum = pageRows.sumOf { rowRawAmount(it, rate) }
                runningRawSum += pageRawSum
                val carryForwardAmt = if (isLastPage) grandTotal else runningRawSum.roundToInt()

                val summaryStartIdx = if (isLastPage) {
                    if (pageRows.size > 5) (pageRows.size - 5).coerceAtLeast(0) else 0
                } else Int.MAX_VALUE
                val mergeSummaryInCols1112 = isLastPage && pageRows.drop(summaryStartIdx).none { row ->
                    row is RowItem.Ta && (row.entry.col11.isNotBlank() || row.entry.col12.isNotBlank())
                }
                val summarySpan = (pageRows.size - summaryStartIdx).coerceAtLeast(1)

                val bfTopRowHtml = if (!isFirstPage) {
                    val sideLabel = if (pageIdx == 1) "BACK SIDE / PAGE 2" else "PAGE ${pageIdx + 1}"
                    """
                    <tr class="bf-top-row">
                      <td colspan="6" style="text-align:left;padding:2px 4px 4px 0;white-space:nowrap;">GA 31 SRC ($sideLabel OF ${pages.size})</td>
                      <td colspan="3" style="text-align:right;padding:2px 6px 4px 4px;white-space:nowrap;">BROUGHT FORWARD (B/F) TOTAL:</td>
                      <td style="text-align:center;padding:2px 4px 4px;white-space:nowrap;">$prevCarryForward/-</td>
                      <td colspan="2" style="text-align:right;padding:2px 0 4px 4px;white-space:nowrap;">PF: $pfUpper</td>
                    </tr>
                    """.trimIndent()
                } else ""

                val rowsHtml = pageRows.mapIndexed { idx, row ->
                    val kmCol = if (idx == 0) buildMoreThan8KmCell(pageRows.size, pageWeight) else ""
                    val rightCols = when {
                        mergeSummaryInCols1112 && idx == summaryStartIdx ->
                            """<td colspan="2" rowspan="$summarySpan" style="vertical-align:middle;background:#fff;">$summaryHtml</td>"""
                        mergeSummaryInCols1112 && idx > summaryStartIdx -> ""
                        else -> when (row) {
                            is RowItem.Ta ->
                                """<td style="font-size:9px;word-break:break-word;">${escHtml(row.entry.col11)}</td><td style="font-size:9px;word-break:break-word;">${escHtml(row.entry.col12)}</td>"""
                            is RowItem.Bd -> "<td></td><td></td>"
                        }
                    }

                    when (row) {
                        is RowItem.Bd -> {
                            val b = row.entry
                            val amtVal = if (b.amount > 0) b.amount else rate.toDouble()
                            val amtStr = if (amtVal % 1.0 == 0.0) amtVal.toInt().toString() else "%.2f".format(amtVal)
                            """
                            <tr>
                              <td style="white-space:nowrap;"><b>${escHtml(formatDocxDate(b.date))}</b></td>
                              <td style="line-height:1.25;"><b>${escHtml(b.vehicle.ifBlank { "B/D" })}</b></td>
                              <td>${escHtml(b.time.ifBlank { "—" })}</td>
                              <td>—</td>
                              <td><b>${escHtml(b.place)}</b></td>
                              <td>—</td>
                              $kmCol
                              <td><b>100%</b></td>
                              <td style="text-align:left;padding:3px 5px;font-size:10px;"><b>${escHtml(b.purpose)}</b></td>
                              <td style="white-space:nowrap;"><b>$amtStr/-</b></td>
                              $rightCols
                            </tr>
                            """.trimIndent()
                        }
                        is RowItem.Ta -> {
                            val x = row.entry
                            val rowAmt = rate * x.slab
                            val amtStr = if (rowAmt % 1.0 == 0.0) rowAmt.toInt().toString() else "%.2f".format(rowAmt)
                            val slabCell = if (x.percent == 0) "NIL (0%)" else "${x.percent}%"
                            val rateCell = if (x.percent == 0) "NIL" else "$amtStr/-"
                            val legs = x.resolvedLegs()
                            val trainCell = legs.joinToString("<br>") { escHtml(it.train.ifBlank { "—" }) }
                            val depCell = legs.joinToString("<br>") { escHtml(it.dep.ifBlank { "—" }) }
                            val arrCell = legs.joinToString("<br>") { escHtml(it.arr.ifBlank { "—" }) }
                            val fromCell = legs.joinToString("<br>") { "<b>${escHtml(it.from.ifBlank { "—" })}</b>" }
                            val toCell = legs.joinToString("<br>") { "<b>${escHtml(it.to.ifBlank { "—" })}</b>" }
                            """
                            <tr>
                              <td style="white-space:nowrap;"><b>${escHtml(formatDocxDate(x.date))}</b></td>
                              <td style="line-height:1.25;">$trainCell</td>
                              <td style="line-height:1.25;">$depCell</td>
                              <td style="line-height:1.25;">$arrCell</td>
                              <td style="line-height:1.25;">$fromCell</td>
                              <td style="line-height:1.25;">$toCell</td>
                              $kmCol
                              <td><b>$slabCell</b></td>
                              <td style="text-align:left;padding:3px 5px;font-size:10px;">${escHtml(x.purpose.ifBlank { "OHE MAINTENANCE WORK" })}</td>
                              <td style="white-space:nowrap;"><b>$rateCell</b></td>
                              $rightCols
                            </tr>
                            """.trimIndent()
                        }
                    }
                }.joinToString("\n")

                val footerRowHtml = if (isLastPage) {
                    """
                    <tr>
                      <td colspan="9" style="text-align:left;padding:5px 8px;font-weight:bold;font-size:10.5px;">
                        IN WORDS: ${escHtml(numberToUpperWordsNoRupees(grandTotal.toDouble()))}
                      </td>
                      <td style="white-space:nowrap;text-align:center;padding:5px 4px;font-weight:bold;font-size:11px;">
                        total=$grandTotal
                      </td>
                      <td colspan="2"></td>
                    </tr>
                    """.trimIndent()
                } else {
                    val pageOnlyAmt = pageRawSum.roundToInt()
                    val label = if (isFirstPage) {
                        "PAGE 1 TOTAL (C/F TO BACK / PAGE 2)"
                    } else {
                        "RUNNING TOTAL (THIS PAGE: $pageOnlyAmt/- • C/F TO PAGE ${pageIdx + 2})"
                    }
                    """
                    <tr style="background:#f8fafc;">
                      <td colspan="9" style="text-align:right;padding:5px 8px;font-weight:bold;font-size:10.5px;">
                        $label
                      </td>
                      <td style="white-space:nowrap;text-align:center;padding:5px 4px;font-weight:bold;font-size:11px;">
                        $carryForwardAmt/-
                      </td>
                      <td colspan="2"></td>
                    </tr>
                    """.trimIndent()
                }

                val detachedSummaryHtml = if (isLastPage && !mergeSummaryInCols1112) {
                    """
                    <div style="display:flex;justify-content:flex-end;margin-top:6px;">
                      <div style="border:1px solid #000;min-width:225px;background:#fff;">$summaryHtml</div>
                    </div>
                    """.trimIndent()
                } else ""

                val pageTopHeader = if (isFirstPage) frontHeaderHtml else ""
                val pageTableHeadHtml = if (isFirstPage) {
                    tableHeadHtml
                } else {
                    tableHeadHtml.replaceFirst("<thead>", "<thead>\n              $bfTopRowHtml")
                }

                val pageBreakDiv = if (isFirstPage) "" else """<div class="page-break"></div>"""
                prevCarryForward = carryForwardAmt

                """
                $pageBreakDiv
                <div class="ga31-page">
                  $pageTopHeader
                  <table class="rail-table">
                    $pageTableHeadHtml
                    <tbody>
                      $rowsHtml
                      $footerRowHtml
                    </tbody>
                  </table>
                  $detachedSummaryHtml
                  ${if (isLastPage) signBlockHtml else ""}
                </div>
                """.trimIndent()
            }.joinToString("\n")
        }

        return wrapPrintableHtml(
            title = "GA 31 Travelling Allowance Journal - $month",
            body = pagesHtml
        )
    }

    private fun rowLineWeight(row: RowItem): Int = when (row) {
        is RowItem.Ta -> row.entry.resolvedLegs().size.coerceAtLeast(2)
        is RowItem.Bd -> 1
    }

    private fun rowRawAmount(row: RowItem, rate: Int): Double = when (row) {
        is RowItem.Ta -> rate * row.entry.slab
        is RowItem.Bd -> if (row.entry.amount > 0) row.entry.amount else rate.toDouble()
    }

    private fun paginateGa31Entries(entries: List<RowItem>): List<List<RowItem>> {
        if (entries.isEmpty()) return emptyList()
        val totalWeight = entries.sumOf { rowLineWeight(it) }
        if (totalWeight <= 28) return listOf(entries)

        val pages = mutableListOf<List<RowItem>>()
        var cursor = 0
        var pageIndex = 0
        while (cursor < entries.size) {
            val remainingWeight = entries.subList(cursor, entries.size).sumOf { rowLineWeight(it) }
            val limit = if (pageIndex == 0) 30 else 36
            if (pageIndex > 0 && remainingWeight <= 28) {
                pages.add(entries.subList(cursor, entries.size))
                break
            }
            // Leave room on a final page if remaining fits slightly over the last-page cap
            val adjustedLimit = if (pageIndex > 0 && remainingWeight in 29..36) 26 else limit
            val current = mutableListOf<RowItem>()
            var weight = 0
            while (cursor < entries.size) {
                val w = rowLineWeight(entries[cursor])
                if (current.isNotEmpty() && weight + w > adjustedLimit) break
                current.add(entries[cursor])
                weight += w
                cursor++
            }
            pages.add(current)
            pageIndex++
        }
        return pages
    }

    private fun buildMoreThan8KmCell(rowSpan: Int, lineWeightSum: Int): String {
        val minHeightPx = (lineWeightSum * 12).coerceIn(115, 480)
        return """<td rowspan="$rowSpan" style="padding:4px 2px;vertical-align:middle;width:28px;"><div style="display:flex;flex-direction:column;align-items:center;justify-content:space-between;min-height:${minHeightPx}px;gap:4px;"><div style="font-size:15px;font-weight:bold;line-height:1;">&#8593;</div><div style="writing-mode:vertical-rl;transform:rotate(180deg);display:inline-block;font-weight:bold;letter-spacing:1.1px;font-size:9px;white-space:nowrap;">MORE THAN 8 KM</div><div style="font-size:15px;font-weight:bold;line-height:1;">&#8595;</div></div></td>"""
    }

    fun buildConveyanceHtml(
        profile: UserProfileDoc,
        month: String,
        convList: List<ConvEntry>
    ): String {
        val total = convList.sumOf { it.amount * if (it.includeReturn) 2 else 1 }
        val modeLabel = convList.firstOrNull()?.mode ?: "Bus / Road"
        val yearOnly = month.split("-").getOrElse(0) { "2026" }
        val monthNameOnly = formatMonthName(month).substringBefore(" ")
        val empDisplay = escHtml(profile.nameHindi.ifBlank { profile.name }.ifBlank { "—" })

        val sortedConv = convList.sortedChronologically()
        val indexedConv = sortedConv.mapIndexed { idx, entry -> (idx + 1) to entry }
        val pages = paginateConveyanceEntries(indexedConv)

        val convOverrideCss = """
            .conv-page { margin-bottom: 18px; }
            .conv-page h2 { font-size: 17px; margin: 0 0 4px; }
            .conv-page table.emp-meta td { font-size: 12.5px; padding: 3px 5px; }
            .conv-page table.rail-table { font-size: 11px; line-height: 1.3; }
            .conv-page table.rail-table th, .conv-page table.rail-table td { padding: 4px 5px; }
            .conv-page table.rail-table tr.bf-top-row td { border: 0; border-bottom: 1.5px solid #000; background: #fff; font-size: 11px; font-weight: bold; }
            .conv-page .sign-block { font-size: 11.5px; margin-top: 12px; }
            @media print {
              .conv-page { margin-bottom: 0; }
            }
        """.trimIndent()

        val frontHeaderHtml = """
            <div style="text-align:center;margin-bottom:6px;">
              <h2>अनुषंगिक बिल (CONVEYANCE BILL)</h2>
            </div>
            <table class="emp-meta" style="width:100%;margin-bottom:8px;">
              <tr>
                <td style="width:55%;"><b>कर्मचारी का नाम :</b> $empDisplay</td>
                <td style="width:45%;"><b>पदनाम :</b> ${escHtml(profile.desig.ifBlank { "—" })}</td>
              </tr>
              <tr>
                <td><b>कार्यालय :</b> ${escHtml(profile.hq.ifBlank { "SSE/TRD/NSZ" })}</td>
                <td><b>वेतनमान रु. :</b> ${escHtml(profile.payScale.ifBlank { "Level-4 / 2400/-" })}</td>
              </tr>
              <tr>
                <td><b>वेतन :</b> ₹${escHtml(profile.basic.ifBlank { "—" })}</td>
                <td><b>अनुषंगिक बिल माह :</b> ${escHtml(monthNameOnly)} ${escHtml(yearOnly)}</td>
              </tr>
              <tr>
                <td><b>मोड ऑफ कन्वेयंस :</b> ${escHtml(modeLabel)}</td>
                <td><b>बिल यूनिट नं. :</b> ${escHtml(profile.billUnit.ifBlank { "—" })}</td>
              </tr>
            </table>
        """.trimIndent()

        val tableHeadHtml = """
            <thead>
              <tr>
                <th style="width:40px;">क्र.</th>
                <th style="width:82px;">दिनांक</th>
                <th style="width:88px;">कहाँ से</th>
                <th style="width:88px;">कहाँ तक</th>
                <th>यात्रा का उद्देश्य</th>
                <th style="width:68px;">दूरी कि.मी.</th>
                <th style="width:80px;">राशि रु.पै.</th>
              </tr>
            </thead>
        """.trimIndent()

        val signBlockHtml = """
            <div class="sign-block">
              <p style="margin:0 0 3px;">प्रमाणित किया जाता है कि मैंने उपर्युक्त व्यय का प्रत्यक्ष भुगतान रेल सेवा के लिए किया है।</p>
              <p style="margin:0 0 26px;">मांगी गयी रकम प्रत्यक्ष खर्च है और यह व्यय आवश्यक तथा अनिवार्य है।</p>
              <div style="display:flex;justify-content:space-between;align-items:flex-end;">
                <div style="font-weight:bold;">प्रति हस्ताक्षरित</div>
                <div style="min-width:210px;text-align:left;line-height:1.45;">
                  <b>हस्ताक्षर :</b> _____________________<br>
                  <b>नाम :</b> $empDisplay<br>
                  <b>पदनाम :</b> ${escHtml(profile.desig.ifBlank { "—" })}<br>
                  <b>विभाग :</b> ${escHtml(profile.hq.ifBlank { "TRD/NSZ" })}
                </div>
              </div>
            </div>
        """.trimIndent()

        val pagesHtml = if (indexedConv.isEmpty()) {
            """
            <div class="conv-page conv-single-page">
              $frontHeaderHtml
              <table class="rail-table">
                $tableHeadHtml
                <tbody>
                  <tr><td colspan="7" style="padding:20px;color:#666;">No conveyance entries for ${escHtml(month)}.</td></tr>
                  <tr>
                    <td colspan="4" rowspan="2" style="text-align:left;vertical-align:top;padding:8px;">
                      <div style="border:1px solid #333;padding:6px 10px;display:inline-block;font-size:11px;">
                        <b>Movement Verified</b><br>By .........................
                      </div>
                    </td>
                    <td colspan="2" style="text-align:left;padding:6px;"><b>कुल शब्दों में :</b> ${escHtml(numberToIndianWords(0.0))}</td>
                    <td><b>0/-</b></td>
                  </tr>
                  <tr>
                    <td colspan="2" style="text-align:right;font-weight:bold;padding:6px;">योग ₹</td>
                    <td style="font-weight:bold;font-size:13px;">0/-</td>
                  </tr>
                </tbody>
              </table>
              $signBlockHtml
            </div>
            """.trimIndent()
        } else {
            var runningRawSum = 0.0
            var prevCarryForward = 0
            pages.mapIndexed { pageIdx, pageRows ->
                val isFirstPage = pageIdx == 0
                val isLastPage = pageIdx == pages.lastIndex
                val pageRawSum = pageRows.sumOf { (_, entry) -> entry.amount * if (entry.includeReturn) 2 else 1 }
                runningRawSum += pageRawSum
                val carryForwardAmt = if (isLastPage) total.roundToInt() else runningRawSum.roundToInt()

                val rowsHtml = pageRows.joinToString("\n") { (serialNo, x) ->
                    val outRow = """
                        <tr>
                          <td ${if (x.includeReturn) """rowspan="2"""" else ""}><b>$serialNo</b></td>
                          <td>${escHtml(formatShortDate(x.date))}</td>
                          <td>${escHtml(x.fromStn)}</td>
                          <td>${escHtml(x.toStn)}</td>
                          <td>${escHtml(x.purpose)}</td>
                          <td>${escHtml(x.km)}</td>
                          <td>${x.amount.roundToInt()}/-</td>
                        </tr>
                    """.trimIndent()
                    val retRow = if (x.includeReturn) {
                        """
                        <tr>
                          <td>— || —</td>
                          <td>${escHtml(x.toStn)}</td>
                          <td>${escHtml(x.fromStn)}</td>
                          <td>— वापसी —</td>
                          <td>${escHtml(x.km)}</td>
                          <td>${x.amount.roundToInt()}/-</td>
                        </tr>
                        """.trimIndent()
                    } else ""
                    outRow + retRow
                }

                val bfTopRowHtml = if (!isFirstPage) {
                    """
                    <tr class="bf-top-row">
                      <td colspan="4" style="text-align:left;padding:2px 4px 5px 0;white-space:nowrap;">अनुषंगिक बिल (CONVEYANCE BILL) — PAGE ${pageIdx + 1} OF ${pages.size}</td>
                      <td colspan="2" style="text-align:right;padding:2px 6px 5px 4px;white-space:nowrap;">B/F TOTAL :</td>
                      <td style="text-align:center;padding:2px 4px 5px;white-space:nowrap;">$prevCarryForward/-</td>
                    </tr>
                    """.trimIndent()
                } else ""

                val pageTableHeadHtml = if (isFirstPage) {
                    tableHeadHtml
                } else {
                    tableHeadHtml.replaceFirst("<thead>", "<thead>\n              $bfTopRowHtml")
                }

                val footerRowHtml = if (isLastPage) {
                    """
                    <tr>
                      <td colspan="4" rowspan="2" style="text-align:left;vertical-align:top;padding:8px;">
                        <div style="border:1px solid #333;padding:6px 10px;display:inline-block;font-size:11px;">
                          <b>Movement Verified</b><br>By .........................
                        </div>
                      </td>
                      <td colspan="2" style="text-align:left;padding:6px;"><b>कुल शब्दों में :</b> ${escHtml(numberToIndianWords(total))}</td>
                      <td><b>${total.roundToInt()}/-</b></td>
                    </tr>
                    <tr>
                      <td colspan="2" style="text-align:right;font-weight:bold;padding:6px;">योग ₹</td>
                      <td style="font-weight:bold;font-size:13px;">${total.roundToInt()}/-</td>
                    </tr>
                    """.trimIndent()
                } else {
                    val label = if (isFirstPage) {
                        "PAGE 1 TOTAL (C/F TO PAGE 2)"
                    } else {
                        "RUNNING TOTAL (C/F TO PAGE ${pageIdx + 2})"
                    }
                    """
                    <tr style="background:#f8fafc;">
                      <td colspan="6" style="text-align:right;font-weight:bold;padding:6px;">$label</td>
                      <td style="font-weight:bold;font-size:12px;">$carryForwardAmt/-</td>
                    </tr>
                    """.trimIndent()
                }

                val pageBreakDiv = if (isFirstPage) "" else """<div class="page-break"></div>"""
                prevCarryForward = carryForwardAmt

                """
                $pageBreakDiv
                <div class="conv-page${if (pages.size == 1) " conv-single-page" else ""}">
                  ${if (isFirstPage) frontHeaderHtml else ""}
                  <table class="rail-table">
                    $pageTableHeadHtml
                    <tbody>
                      $rowsHtml
                      $footerRowHtml
                    </tbody>
                  </table>
                  ${if (isLastPage) signBlockHtml else ""}
                </div>
                """.trimIndent()
            }.joinToString("\n")
        }

        return wrapPrintableHtml(
            title = "अनुषंगिक बिल (Conveyance Bill) - $month",
            portrait = true,
            extraStyle = convOverrideCss,
            body = pagesHtml
        )
    }

    private fun paginateConveyanceEntries(
        entries: List<Pair<Int, ConvEntry>>
    ): List<List<Pair<Int, ConvEntry>>> {
        if (entries.isEmpty()) return emptyList()
        fun weight(pair: Pair<Int, ConvEntry>): Int = if (pair.second.includeReturn) 2 else 1

        val totalWeight = entries.sumOf(::weight)
        if (totalWeight <= 22) return listOf(entries)

        val pages = mutableListOf<List<Pair<Int, ConvEntry>>>()
        var cursor = 0
        var pageIndex = 0
        while (cursor < entries.size) {
            val remainingWeight = entries.subList(cursor, entries.size).sumOf(::weight)
            if (pageIndex > 0 && remainingWeight <= 22) {
                pages.add(entries.subList(cursor, entries.size))
                break
            }
            val limit = if (pageIndex == 0) 26 else 32
            // Avoid leaving total & signatures stranded without rows or overflowing the final page
            val adjustedLimit = if (pageIndex > 0 && remainingWeight in 23..32) 22 else limit
            val current = mutableListOf<Pair<Int, ConvEntry>>()
            var currentWeight = 0
            while (cursor < entries.size) {
                val w = weight(entries[cursor])
                if (current.isNotEmpty() && currentWeight + w > adjustedLimit) break
                current.add(entries[cursor])
                currentWeight += w
                cursor++
            }
            pages.add(current)
            pageIndex++
        }
        return pages
    }

    fun buildScannedPhotoHtml(profile: UserProfileDoc, month: String, photoPath: String): String {
        val monthEng = formatMonthName(month).uppercase()
        val empNameUpper = escHtml(profile.name.ifBlank { "EMPLOYEE" }.uppercase())
        val imgSrc = if (photoPath.isNotBlank() && File(photoPath).exists()) {
            val bytes = File(photoPath).readBytes()
            "data:image/jpeg;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
        } else ""

        val content = if (imgSrc.isBlank()) {
            """<div style="padding:32px;text-align:center;color:#555;font-size:14px;">No scanned bill photo loaded yet. Capture or pick a bill photo in Photo Scan to preview and print here.</div>"""
        } else {
            """
            <div style="text-align:center;padding:8px;">
              <div style="font-size:12px;font-weight:bold;margin-bottom:8px;">SCANNED RAILWAY BILL SHEET — $empNameUpper (${escHtml(monthEng)})</div>
              <img src="$imgSrc" style="max-width:100%;max-height:185mm;border:1px solid #000;" />
            </div>
            """.trimIndent()
        }
        return wrapPrintableHtml("Scanned Railway Bill - $month", content)
    }

    private fun wrapPrintableHtml(
        title: String,
        body: String,
        portrait: Boolean = false,
        extraStyle: String = ""
    ): String {
        val pageRule = if (portrait) "A4 portrait" else "A4 landscape"
        val screenMinWidth = if (portrait) "680px" else "880px"
        return """
        <!DOCTYPE html>
        <html lang="en">
        <head>
          <meta charset="UTF-8" />
          <meta name="viewport" content="width=device-width, initial-scale=1.0" />
          <title>${escHtml(title)}</title>
          <style>
            * { box-sizing: border-box; }
            body { font-family: 'Times New Roman', serif; color: #000; background: #fff; padding: 10px; margin: 0; }
            .sheet-wrap { min-width: $screenMinWidth; }
            table.rail-table { border-collapse: collapse; width: 100%; font-size: 10.5px; line-height: 1.25; }
            table.rail-table th, table.rail-table td { border: 1px solid #000; padding: 3px 4px; text-align: center; vertical-align: middle; }
            table.rail-table th { background-color: #ffffff; color: #000; font-weight: bold; }
            table.rail-table tr.bf-top-row td { border: 0; border-bottom: 1.5px solid #000; background: #fff; font-size: 10.5px; font-weight: bold; }
            table.emp-meta td { border: 0; text-align: left; padding: 4px 6px; font-size: 13px; }
            .dotted-fill { display: inline-block; border-bottom: 1px dotted #000; padding: 0 10px; font-weight: bold; text-align: center; }
            .sign-block { break-inside: avoid; }
            .ga31-page { margin-bottom: 18px; }
            .page-break { border-top: 2px dashed #94a3b8; margin: 18px 0; }
            $extraStyle
            @media print {
              body { padding: 0; }
              .sheet-wrap { min-width: 0; width: 100%; }
              .ga31-page { margin-bottom: 0; }
              .page-break { border: 0; margin: 0; page-break-before: always; break-before: page; }
              @page { size: $pageRule; margin: 6mm 7mm; }
            }
          </style>
        </head>
        <body><div class="sheet-wrap">$body</div></body>
        </html>
        """.trimIndent()
    }

    fun printHtmlWithWebView(
        context: Context,
        jobName: String,
        htmlContent: String,
        portrait: Boolean = false
    ) {
        val activity = context as? Activity
        if (activity != null && (activity.isFinishing || activity.isDestroyed)) {
            return
        }
        val webView = WebView(context)
        var hasPrinted = false
        var rendererGone = false
        webView.settings.javaScriptEnabled = false
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = true

            override fun onPageFinished(view: WebView?, url: String?) {
                if (hasPrinted || rendererGone) return
                val hostActivity = context as? Activity
                if (hostActivity != null && (hostActivity.isFinishing || hostActivity.isDestroyed)) {
                    view?.stopLoading()
                    view?.webViewClient = WebViewClient()
                    view?.destroy()
                    return
                }
                val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
                hasPrinted = true
                runCatching {
                    val adapter = webView.createPrintDocumentAdapter(jobName)
                    val mediaSize = if (portrait) {
                        PrintAttributes.MediaSize.ISO_A4.asPortrait()
                    } else {
                        PrintAttributes.MediaSize.ISO_A4.asLandscape()
                    }
                    val attributes = PrintAttributes.Builder()
                        .setMediaSize(mediaSize)
                        .build()
                    printManager.print(jobName, adapter, attributes)
                }.onFailure { err ->
                    Log.w("Ga31PrintHelper", "Failed to start print job '$jobName'", err)
                }
            }

            override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
                rendererGone = true
                val crashed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    detail?.didCrash() ?: false
                } else {
                    false
                }
                Log.w("Ga31PrintHelper", "Print WebView renderer gone (crashed=$crashed) for '$jobName'")
                runCatching {
                    view?.stopLoading()
                    view?.webViewClient = WebViewClient()
                    view?.destroy()
                }
                return true
            }
        }
        webView.loadDataWithBaseURL(null, htmlContent, "text/html", "UTF-8", null)
    }

    fun shareFileContent(
        context: Context,
        fileName: String,
        content: String,
        mimeType: String,
        chooserTitle: String
    ) {
        val shareDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(shareDir, fileName)
        file.writeText(content, Charsets.UTF_8)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, fileName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }

    fun copyUriToInternalFile(context: Context, sourceUri: Uri, prefix: String): String? {
        return runCatching {
            val dir = File(context.filesDir, "photos").apply { mkdirs() }
            val dest = File(dir, "${prefix}_${System.currentTimeMillis()}.jpg")
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                dest.outputStream().use { output -> input.copyTo(output) }
            }
            dest.absolutePath
        }.getOrNull()
    }

    fun createCameraImageUri(context: Context): Pair<Uri, String> {
        val dir = File(context.filesDir, "photos").apply { mkdirs() }
        val file = File(dir, "scan_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return uri to file.absolutePath
    }
}
