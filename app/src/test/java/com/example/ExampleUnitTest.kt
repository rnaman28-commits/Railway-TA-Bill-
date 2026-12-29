package com.example

import com.example.model.BreakdownEntry
import com.example.model.ConvEntry
import com.example.model.TaEntry
import com.example.model.TaJourneyLeg
import com.example.model.UserProfileDoc
import com.example.model.sortedChronologically
import com.example.util.BillPhotoAiScanner
import com.example.util.Ga31PrintHelper
import com.example.util.RailwayFormatters
import com.example.util.ScannedBillHeader
import com.example.util.ScannedBillResult
import com.example.util.ScannedBillType
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun `autoCalcTaSlab calculates 30 70 and 100 percent slabs including overnight`() {
        assertEquals(0.3, RailwayFormatters.autoCalcTaSlab("08:00", "12:30") ?: 0.0, 0.001)
        assertEquals(0.7, RailwayFormatters.autoCalcTaSlab("08:00", "14:00") ?: 0.0, 0.001)
        assertEquals(0.7, RailwayFormatters.autoCalcTaSlab("08:00", "20:00") ?: 0.0, 0.001)
        assertEquals(1.0, RailwayFormatters.autoCalcTaSlab("08:00", "21:30") ?: 0.0, 0.001)
        assertEquals(1.0, RailwayFormatters.autoCalcTaSlab("20:00", "09:30") ?: 0.0, 0.001)
    }

    @Test
    fun `iso date utc millis round trips without day shift`() {
        val sample = "2026-12-13"
        val millis = RailwayFormatters.isoToUtcMillis(sample)!!
        assertEquals(sample, RailwayFormatters.utcMillisToIso(millis))
    }

    @Test
    fun `indian number words format cleanly`() {
        assertEquals("Rupees Two Thousand Four Hundred Fifty Only", RailwayFormatters.numberToIndianWords(2450.0))
        assertEquals("SIX HUNDRED TWENTY FIVE", RailwayFormatters.numberToUpperWordsNoRupees(625.0))
    }

    @Test
    fun `ga31 html merges same-date breakdown and summarizes totals`() {
        val profile = UserProfileDoc(
            name = "Rajesh Kumar",
            nameHindi = "राजेश कुमार",
            desig = "Tech-II",
            empid = "PF12345",
            rate = 625,
            basic = "29200",
            branch = "TRD",
            hq = "NSZ",
            division = "BHOPAL"
        )
        val ta = listOf(
            TaEntry(
                id = "1",
                month = "2026-12",
                date = "2026-12-05",
                slab = 0.7,
                percent = 70,
                purpose = "OHE WORK",
                amount = 437.5,
                outTrain = "12155",
                outDep = "08:00",
                outArr = "16:30",
                outFrom = "NSZ",
                outTo = "BPL",
                retFrom = "BPL",
                retTo = "NSZ"
            )
        )
        val bd = listOf(
            BreakdownEntry(
                id = "b1",
                month = "2026-12",
                date = "2026-12-05",
                time = "22:15",
                vehicle = "TW-04",
                place = "NSZ-BPL",
                purpose = "BREAKDOWN ATTENDED",
                amount = 625.0
            )
        )

        val html = Ga31PrintHelper.buildGa31TaHtml(profile, "2026-12", ta, bd)
        assertTrue(html.contains("total=1063"))
        assertTrue(html.contains("BREAKDOWN ATTENDED"))
        assertTrue(html.contains("01 DAYS 70%"))
        assertTrue(html.contains("01 DAYS 100%"))
    }

    @Test
    fun `conveyance html doubles return row and computes total`() {
        val profile = UserProfileDoc(name = "Anil Verma", desig = "Tech-I", hq = "NSZ")
        val conv = listOf(
            ConvEntry(
                id = "c1",
                month = "2026-12",
                date = "2026-12-04",
                fromStn = "NSZ",
                toStn = "CHOPRA",
                mode = "Bus",
                km = "6",
                amount = 40.0,
                purpose = "OHE कार्य हेतु",
                includeReturn = true
            )
        )
        val html = Ga31PrintHelper.buildConveyanceHtml(profile, "2026-12", conv)
        assertTrue(html.contains("80/-"))
        assertTrue(html.contains("— वापसी —"))
        assertTrue(html.contains("Rupees Eighty Only"))
        assertTrue(html.contains("size: A4 portrait;"))
        assertTrue(html.contains("conv-single-page"))

        val taHtml = Ga31PrintHelper.buildGa31TaHtml(profile, "2026-12", emptyList(), emptyList())
        assertTrue(taHtml.contains("size: A4 landscape;"))
    }

    @Test
    fun `conveyance html paginates cleanly in portrait with readable font when many trips exist`() {
        val profile = UserProfileDoc(name = "Anil Verma", desig = "Tech-I", hq = "NSZ")
        val convList = (1..20).map { day ->
            val dd = day.toString().padStart(2, '0')
            ConvEntry(
                id = "c$dd",
                month = "2026-12",
                date = "2026-12-$dd",
                fromStn = "NSZ",
                toStn = "CHOPRA",
                mode = "Bus",
                km = "6",
                amount = 40.0,
                purpose = "OHE कार्य",
                includeReturn = true
            )
        }
        val html = Ga31PrintHelper.buildConveyanceHtml(profile, "2026-12", convList)
        assertTrue(html.contains("size: A4 portrait;"))
        assertTrue(html.contains("font-size: 11px;"))
        assertTrue(html.contains("""<div class="page-break"></div>"""))
        assertTrue(html.contains("PAGE 1 TOTAL (C/F TO PAGE 2)"))
        assertTrue(html.contains("B/F TOTAL :"))
        assertTrue(html.contains("1600/-"))
        val verifiedCount = Regex("Movement Verified").findAll(html).count()
        assertEquals(1, verifiedCount)
        assertTrue(html.indexOf("Movement Verified") > html.indexOf("page-break"))
    }

    @Test
    fun `ga31 html renders NIL 0 percent one way journey without inflating total`() {
        val profile = UserProfileDoc(
            name = "Rajesh Kumar",
            desig = "Tech-II",
            rate = 625,
            hq = "NSZ",
            billUnit = "3603-241"
        )
        val ta = listOf(
            TaEntry(
                id = "1",
                month = "2026-12",
                date = "2026-12-06",
                slab = 0.0,
                percent = 0,
                purpose = "ONLY JOURNEY TO BPL",
                amount = 0.0,
                outTrain = "12155",
                outDep = "09:00",
                outArr = "10:30",
                outFrom = "NSZ",
                outTo = "BPL",
                retTrain = "",
                retDep = "",
                retArr = "",
                retFrom = "",
                retTo = ""
            ),
            TaEntry(
                id = "2",
                month = "2026-12",
                date = "2026-12-07",
                slab = 0.3,
                percent = 30,
                purpose = "SECTION WORK",
                amount = 187.5,
                outTrain = "12156",
                outDep = "08:00",
                outArr = "11:00",
                outFrom = "BPL",
                outTo = "NSZ",
                retFrom = "NSZ",
                retTo = "BPL"
            )
        )
        val html = Ga31PrintHelper.buildGa31TaHtml(profile, "2026-12", ta, emptyList())
        assertTrue(html.contains("NIL (0%)"))
        assertTrue(html.contains("<b>NIL</b>"))
        assertTrue(html.contains("01 DAYS NIL (0%)"))
        assertTrue(html.contains("total=188"))
    }

    @Test
    fun `ga31 html renders multi-leg journeys inside single date row`() {
        val profile = UserProfileDoc(
            name = "Rajesh Kumar",
            desig = "Tech-II",
            rate = 625,
            hq = "ODG",
            billUnit = "3603-241"
        )
        val ta = listOf(
            TaEntry(
                id = "m1",
                month = "2026-12",
                date = "2026-12-14",
                slab = 0.7,
                percent = 70,
                purpose = "OHE MAINTENANCE WORK",
                amount = 437.5,
                outTrain = "VAHAN",
                outDep = "08:00",
                outArr = "09:00",
                outFrom = "ODG",
                outTo = "MIG",
                retTrain = "BUS",
                retDep = "15:00",
                retArr = "17:30",
                retFrom = "BNI",
                retTo = "ODG",
                legs = listOf(
                    TaJourneyLeg("VAHAN", "08:00", "09:00", "ODG", "MIG"),
                    TaJourneyLeg("BY FOOT", "09:30", "11:00", "MIG", "BNI"),
                    TaJourneyLeg("BUS", "15:00", "17:30", "BNI", "ODG")
                )
            )
        )
        val html = Ga31PrintHelper.buildGa31TaHtml(profile, "2026-12", ta, emptyList())
        assertTrue(html.contains("VAHAN<br>BY FOOT<br>BUS"))
        assertTrue(html.contains("<b>ODG</b><br><b>MIG</b><br><b>BNI</b>"))
        assertTrue(html.contains("<b>MIG</b><br><b>BNI</b><br><b>ODG</b>"))
        assertTrue(html.contains("total=438"))
    }

    @Test
    fun `same-date ta and breakdown entries sort chronologically by time then createdAt`() {
        val lateTa = TaEntry(
            id = "a_first_id",
            month = "2026-12",
            date = "2026-12-10",
            slab = 0.3,
            percent = 30,
            outDep = "16:00",
            outArr = "19:30",
            outFrom = "NSZ",
            outTo = "ET",
            createdAt = Timestamp(1000, 0)
        )
        val earlyTa = TaEntry(
            id = "z_last_id",
            month = "2026-12",
            date = "2026-12-10",
            slab = 0.7,
            percent = 70,
            outDep = "08:00",
            outArr = "14:30",
            outFrom = "NSZ",
            outTo = "BPL",
            createdAt = Timestamp(2000, 0)
        )
        val noTimeOlder = TaEntry(
            id = "z_older",
            month = "2026-12",
            date = "2026-12-11",
            outFrom = "NSZ",
            outTo = "ODG",
            createdAt = Timestamp(1000, 0)
        )
        val noTimeNewer = TaEntry(
            id = "a_newer",
            month = "2026-12",
            date = "2026-12-11",
            outFrom = "NSZ",
            outTo = "MIG",
            createdAt = Timestamp(2000, 0)
        )

        val sorted = listOf(lateTa, earlyTa, noTimeNewer, noTimeOlder).sortedChronologically()
        assertEquals(listOf("z_last_id", "a_first_id", "z_older", "a_newer"), sorted.map { it.id })

        val profile = UserProfileDoc(name = "Test", rate = 625, hq = "NSZ")
        val html = Ga31PrintHelper.buildGa31TaHtml(profile, "2026-12", listOf(lateTa, earlyTa), emptyList())
        assertTrue(html.indexOf("08:00") < html.indexOf("16:00"))
        assertTrue(html.indexOf("BPL") < html.indexOf("ET"))

        val bdLate = BreakdownEntry(id = "a_bd", month = "2026-12", date = "2026-12-10", time = "21:00", place = "ET", purpose = "LATE")
        val bdEarly = BreakdownEntry(id = "z_bd", month = "2026-12", date = "2026-12-10", time = "09:15", place = "NSZ", purpose = "EARLY")
        assertEquals(listOf("z_bd", "a_bd"), listOf(bdLate, bdEarly).sortedChronologically().map { it.id })
    }

    @Test
    fun `ga31 html paginates front and back with more than 8 km arrows and last-page summary`() {
        val profile = UserProfileDoc(name = "Rajesh Kumar", desig = "Tech-II", empid = "PF999", rate = 625, hq = "NSZ")
        val entries = (1..20).map { day ->
            val dd = day.toString().padStart(2, '0')
            TaEntry(
                id = "t$dd",
                month = "2026-12",
                date = "2026-12-$dd",
                slab = 0.7,
                percent = 70,
                purpose = "OHE WORK $dd",
                amount = 437.5,
                outTrain = "12155",
                outDep = "08:00",
                outArr = "10:00",
                outFrom = "NSZ",
                outTo = "BPL",
                retTrain = "12156",
                retDep = "15:00",
                retArr = "17:30",
                retFrom = "BPL",
                retTo = "NSZ"
            )
        }

        val html = Ga31PrintHelper.buildGa31TaHtml(profile, "2026-12", entries, emptyList())
        assertTrue(html.contains("""<div class="page-break"></div>"""))
        assertTrue(html.contains("PAGE 1 TOTAL (C/F TO BACK / PAGE 2)"))
        assertTrue(html.contains("6563/-"))
        assertTrue(html.contains("BACK SIDE / PAGE 2 OF 2"))
        assertTrue(html.contains("""<tr class="bf-top-row">"""))
        assertTrue(html.contains("BROUGHT FORWARD (B/F) TOTAL:"))
        assertTrue(html.contains("""<td style="text-align:center;padding:2px 4px 4px;white-space:nowrap;">6563/-</td>"""))
        assertTrue(!html.contains("RAJESH KUMAR • DECEMBER 2026"))
        assertTrue(!html.contains("B/F (Brought Forward from Page 1)"))
        assertTrue(html.contains("total=8750"))

        val moreThan8Count = Regex("MORE THAN 8 KM").findAll(html).count()
        val upArrowCount = Regex("&#8593;").findAll(html).count()
        val downArrowCount = Regex("&#8595;").findAll(html).count()
        assertTrue("Expected MORE THAN 8 KM on both front and back pages", moreThan8Count >= 2)
        assertTrue("Expected up arrows on both front and back pages", upArrowCount >= 2)
        assertTrue("Expected down arrows on both front and back pages", downArrowCount >= 2)

        val summaryMatches = Regex(">SUMMARY<").findAll(html).toList()
        assertEquals(1, summaryMatches.size)
        assertTrue(summaryMatches.first().range.first > html.indexOf("page-break"))
        assertTrue(summaryMatches.first().range.first > html.indexOf("BROUGHT FORWARD (B/F) TOTAL:"))
    }

    @Test
    fun `ga31 html keeps optional col11 and col12 visible without summary overwriting them`() {
        val profile = UserProfileDoc(name = "Rajesh Kumar", desig = "Tech-II", rate = 625, hq = "NSZ")
        val ta = listOf(
            TaEntry(
                id = "c1",
                month = "2026-12",
                date = "2026-12-08",
                slab = 0.7,
                percent = 70,
                purpose = "INSPECTION",
                amount = 437.5,
                outTrain = "12155",
                outDep = "08:00",
                outArr = "10:00",
                outFrom = "NSZ",
                outTo = "BPL",
                retFrom = "BPL",
                retTo = "NSZ",
                col11 = "PASS 48219",
                col12 = "ITEM 20"
            )
        )

        val html = Ga31PrintHelper.buildGa31TaHtml(profile, "2026-12", ta, emptyList())
        assertTrue(html.contains("MORE THAN 8 KM"))
        assertTrue(html.contains("&#8593;"))
        assertTrue(html.contains("&#8595;"))
        assertTrue(html.contains("PASS 48219"))
        assertTrue(html.contains("ITEM 20"))
        assertTrue(html.contains("border:1px solid #000;min-width:225px;"))
        assertEquals(1, Regex(">SUMMARY<").findAll(html).count())
    }

    @Test
    fun `bill scanner normalizes dates months and merges scanned header`() {
        assertEquals("2026-12", BillPhotoAiScanner.normalizeMonth("12/2026", "2026-01"))
        assertEquals("2026-12", BillPhotoAiScanner.normalizeMonth("2026-12", "2026-01"))
        assertEquals("2026-05", BillPhotoAiScanner.normalizeMonth("bad", "2026-05"))

        assertEquals("2026-12-08", BillPhotoAiScanner.normalizeScanDate("08/12/2026", "2026-12"))
        assertEquals("2026-12-08", BillPhotoAiScanner.normalizeScanDate("8-12-26", "2026-12"))
        assertEquals("2026-12-14", BillPhotoAiScanner.normalizeScanDate("14", "2026-12"))

        val base = UserProfileDoc(name = "Saved Name", empid = "OLD", hq = "NSZ", rate = 625)
        val merged = BillPhotoAiScanner.mergeProfileWithHeader(
            base,
            ScannedBillHeader(name = "DEEP CHAND", empid = "453298", hq = "ASKN", rate = 1000)
        )
        assertEquals("DEEP CHAND", merged.name)
        assertEquals("453298", merged.empid)
        assertEquals("ASKN", merged.hq)
        assertEquals(1000, merged.rate)

        val convResult = ScannedBillResult(
            billType = ScannedBillType.CONV,
            month = "2026-12",
            convEntries = listOf(
                ConvEntry(date = "2026-12-02", fromStn = "NSZ", toStn = "BPL", amount = 80.0, includeReturn = true),
                ConvEntry(date = "2026-12-03", fromStn = "NSZ", toStn = "RKMP", amount = 50.0, includeReturn = false)
            )
        )
        assertEquals(2, convResult.totalCount)
        assertEquals(210.0, convResult.totalAmount, 0.001)
    }
}

