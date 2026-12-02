package com.example.util

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.data.local.AttendanceStatus
import com.example.data.local.MeetingWithDetails
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

data class GeneratedPdfResult(
    val file: File,
    val uri: Uri,
    val fileName: String
)

object PdfReportGenerator {
    private const val PAGE_WIDTH = 595 // A4 points
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_H = 42f
    private const val CONTENT_WIDTH = PAGE_WIDTH - (MARGIN_H * 2)
    private const val BOTTOM_LIMIT = PAGE_HEIGHT - 56f

    private val emeraldColor = Color.parseColor("#135D4B")
    private val emeraldSoftBg = Color.parseColor("#EAF3EF")
    private val amberColor = Color.parseColor("#C26D2D")
    private val amberSoftBg = Color.parseColor("#FDF3EB")
    private val inkColor = Color.parseColor("#181D1B")
    private val mutedColor = Color.parseColor("#55615C")
    private val borderColor = Color.parseColor("#D6DFDB")
    private val rowAltBg = Color.parseColor("#F7F9F8")

    suspend fun generateMeetingPdf(
        context: Context,
        details: MeetingWithDetails
    ): Result<GeneratedPdfResult> = withContext(Dispatchers.IO) {
        runCatching {
            val pdfDir = File(context.filesDir, "pdfs").apply { if (!exists()) mkdirs() }
            val safeTitle = details.meeting.title
                .replace(Regex("[^a-zA-Z0-9\\s_-]"), "")
                .trim()
                .replace(Regex("\\s+"), "_")
                .take(36)
                .ifBlank { "Musyawarah" }
            val fileName = "Notulen_${safeTitle}_${details.meeting.dateKey}.pdf"
            val outputFile = File(pdfDir, fileName)

            val document = PdfDocument()
            val helper = PdfDrawHelper(document)

            helper.startNewPage()
            helper.drawHeader(details)
            helper.drawMetadataBox(details)

            if (details.meeting.agendaNotes.isNotBlank()) {
                helper.drawSectionTitle("Agenda & Ringkasan Pembahasan")
                helper.drawParagraph(details.meeting.agendaNotes)
                helper.advanceY(12f)
            }

            helper.drawSectionTitle("Poin-Poin Keputusan (${details.decisions.size})")
            if (details.decisions.isEmpty()) {
                helper.drawMutedNotice("Belum ada poin keputusan yang dicatat.")
            } else {
                val sortedDecisions = details.decisions.sortedBy { it.orderIndex }
                sortedDecisions.forEachIndexed { idx, decision ->
                    helper.drawDecisionItem(
                        number = idx + 1,
                        content = decision.content,
                        pic = decision.picName,
                        target = decision.targetDateText,
                        isCompleted = decision.isCompleted
                    )
                }
            }

            helper.advanceY(14f)
            helper.drawSectionTitle("Daftar Hadir Peserta (${details.attendances.size})")
            helper.drawAttendanceSummary(details)

            if (details.attendances.isEmpty()) {
                helper.drawMutedNotice("Belum ada peserta yang tercatat.")
            } else {
                helper.drawAttendanceTableHeader()
                details.attendances.forEachIndexed { idx, att ->
                    helper.drawAttendanceRow(
                        index = idx + 1,
                        name = att.participantName,
                        role = att.participantRole,
                        status = att.status,
                        note = att.note,
                        isAlternate = idx % 2 == 1
                    )
                }
            }

            helper.drawSignatureBlock(
                leaderName = details.meeting.leaderName,
                secretaryName = details.meeting.secretaryName
            )
            helper.finishCurrentPage()

            FileOutputStream(outputFile).use { fos ->
                document.writeTo(fos)
            }
            document.close()

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outputFile
            )
            GeneratedPdfResult(file = outputFile, uri = uri, fileName = fileName)
        }
    }

    private class PdfDrawHelper(private val document: PdfDocument) {
        private var currentPage: PdfDocument.Page? = null
        private var canvas: Canvas? = null
        private var pageNumber = 0
        private var y = 40f

        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1f
            color = borderColor
        }

        private val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 16f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        private val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D8EDE6")
            textSize = 9.5f
        }
        private val sectionTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = emeraldColor
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        private val bodyBoldPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        private val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            textSize = 10f
        }
        private val mutedPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedColor
            textSize = 9f
        }
        private val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedColor
            textSize = 8.5f
        }

        fun startNewPage() {
            finishCurrentPage()
            pageNumber++
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            currentPage = document.startPage(pageInfo)
            canvas = currentPage?.canvas
            y = 40f
        }

        fun finishCurrentPage() {
            val page = currentPage ?: return
            val c = canvas ?: return
            // Footer
            fillPaint.color = borderColor
            c.drawLine(MARGIN_H, PAGE_HEIGHT - 38f, PAGE_WIDTH - MARGIN_H, PAGE_HEIGHT - 38f, strokePaint)
            c.drawText(
                "Dicetak otomatis melalui MusyawarahKu • ${DateUtils.formatTimestamp(System.currentTimeMillis())}",
                MARGIN_H,
                PAGE_HEIGHT - 24f,
                footerPaint
            )
            val pageText = "Halaman $pageNumber"
            val w = footerPaint.measureText(pageText)
            c.drawText(pageText, PAGE_WIDTH - MARGIN_H - w, PAGE_HEIGHT - 24f, footerPaint)
            document.finishPage(page)
            currentPage = null
            canvas = null
        }

        fun ensureSpace(neededHeight: Float) {
            if (y + neededHeight > BOTTOM_LIMIT) {
                startNewPage()
            }
        }

        fun advanceY(delta: Float) {
            y += delta
        }

        fun drawHeader(details: MeetingWithDetails) {
            val c = canvas ?: return
            val headerHeight = 68f
            fillPaint.color = emeraldColor
            c.drawRoundRect(
                MARGIN_H,
                y,
                PAGE_WIDTH - MARGIN_H,
                y + headerHeight,
                8f,
                8f,
                fillPaint
            )
            c.drawText("BERITA ACARA & NOTULEN MUSYAWARAH", MARGIN_H + 16f, y + 26f, titlePaint)
            c.drawText(
                "${details.meeting.category.uppercase()} • ${DateUtils.formatFullIndonesianDate(details.meeting.dateKey)}",
                MARGIN_H + 16f,
                y + 46f,
                subtitlePaint
            )
            y += headerHeight + 14f
        }

        fun drawMetadataBox(details: MeetingWithDetails) {
            val m = details.meeting
            val titleLayout = StaticLayout.Builder
                .obtain(m.title, 0, m.title.length, TextPaint(bodyBoldPaint).apply { textSize = 13f }, (CONTENT_WIDTH - 24f).toInt())
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .build()

            val infoLines = listOf(
                "Tanggal : ${DateUtils.formatFullIndonesianDate(m.dateKey)}",
                "Waktu   : ${m.startTimeText} - ${m.endTimeText} WIB",
                "Lokasi  : ${m.location.ifBlank { "-" }}",
                "Pimpinan: ${m.leaderName.ifBlank { "-" }}",
                "Notulis : ${m.secretaryName.ifBlank { "-" }}"
            )
            val boxHeight = 16f + titleLayout.height + 10f + (infoLines.size * 15f) + 12f
            ensureSpace(boxHeight)
            val c = canvas ?: return

            fillPaint.color = emeraldSoftBg
            c.drawRoundRect(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y + boxHeight, 6f, 6f, fillPaint)
            c.drawRoundRect(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y + boxHeight, 6f, 6f, strokePaint)

            var innerY = y + 14f
            c.save()
            c.translate(MARGIN_H + 12f, innerY)
            titleLayout.draw(c)
            c.restore()
            innerY += titleLayout.height + 10f

            infoLines.forEach { line ->
                c.drawText(line, MARGIN_H + 12f, innerY + 10f, bodyPaint)
                innerY += 15f
            }

            y += boxHeight + 16f
        }

        fun drawSectionTitle(text: String) {
            ensureSpace(26f)
            val c = canvas ?: return
            c.drawText(text, MARGIN_H, y + 12f, sectionTitlePaint)
            fillPaint.color = emeraldColor
            c.drawLine(MARGIN_H, y + 17f, PAGE_WIDTH - MARGIN_H, y + 17f, Paint().apply {
                color = emeraldColor
                strokeWidth = 1.4f
            })
            y += 26f
        }

        fun drawParagraph(text: String) {
            val layout = StaticLayout.Builder
                .obtain(text, 0, text.length, bodyPaint, CONTENT_WIDTH.toInt())
                .setLineSpacing(2f, 1.1f)
                .build()
            ensureSpace(layout.height + 8f)
            val c = canvas ?: return
            c.save()
            c.translate(MARGIN_H, y)
            layout.draw(c)
            c.restore()
            y += layout.height + 6f
        }

        fun drawMutedNotice(text: String) {
            ensureSpace(20f)
            canvas?.drawText(text, MARGIN_H, y + 12f, mutedPaint)
            y += 22f
        }

        fun drawDecisionItem(
            number: Int,
            content: String,
            pic: String,
            target: String,
            isCompleted: Boolean
        ) {
            val textWidth = (CONTENT_WIDTH - 42f).toInt()
            val contentLayout = StaticLayout.Builder
                .obtain(content, 0, content.length, bodyPaint, textWidth)
                .setLineSpacing(2f, 1.05f)
                .build()

            val metaParts = buildList {
                if (pic.isNotBlank()) add("PIC: $pic")
                if (target.isNotBlank()) add("Target: $target")
                add(if (isCompleted) "Status: Selesai" else "Status: Tindak Lanjut")
            }.joinToString("  •  ")

            val itemHeight = 10f + contentLayout.height + 18f
            ensureSpace(itemHeight + 6f)
            val c = canvas ?: return

            fillPaint.color = if (isCompleted) emeraldSoftBg else amberSoftBg
            c.drawRoundRect(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y + itemHeight, 5f, 5f, fillPaint)
            c.drawRoundRect(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y + itemHeight, 5f, 5f, strokePaint)

            // Number badge
            fillPaint.color = if (isCompleted) emeraldColor else amberColor
            c.drawCircle(MARGIN_H + 17f, y + 18f, 9f, fillPaint)
            val numPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 9f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            c.drawText("$number", MARGIN_H + 17f, y + 21.5f, numPaint)

            c.save()
            c.translate(MARGIN_H + 34f, y + 8f)
            contentLayout.draw(c)
            c.restore()

            c.drawText(metaParts, MARGIN_H + 34f, y + itemHeight - 7f, mutedPaint)
            y += itemHeight + 6f
        }

        fun drawAttendanceSummary(details: MeetingWithDetails) {
            ensureSpace(22f)
            val hadir = details.attendances.count { it.status == AttendanceStatus.HADIR }
            val izin = details.attendances.count { it.status == AttendanceStatus.IZIN }
            val sakit = details.attendances.count { it.status == AttendanceStatus.SAKIT }
            val alpha = details.attendances.count { it.status == AttendanceStatus.ALPHA }
            val summary = "Rekap: Hadir $hadir  |  Izin $izin  |  Sakit $sakit  |  Alpha $alpha"
            canvas?.drawText(summary, MARGIN_H, y + 10f, bodyBoldPaint)
            y += 20f
        }

        fun drawAttendanceTableHeader() {
            ensureSpace(24f)
            val c = canvas ?: return
            fillPaint.color = emeraldColor
            c.drawRect(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y + 22f, fillPaint)
            val headerText = TextPaint(bodyBoldPaint).apply { color = Color.WHITE; textSize = 9.5f }
            c.drawText("No", MARGIN_H + 6f, y + 14.5f, headerText)
            c.drawText("Nama Peserta", MARGIN_H + 34f, y + 14.5f, headerText)
            c.drawText("Jabatan / Peran", MARGIN_H + 220f, y + 14.5f, headerText)
            c.drawText("Status", MARGIN_H + 370f, y + 14.5f, headerText)
            c.drawText("Ket.", MARGIN_H + 430f, y + 14.5f, headerText)
            y += 22f
        }

        fun drawAttendanceRow(
            index: Int,
            name: String,
            role: String,
            status: AttendanceStatus,
            note: String,
            isAlternate: Boolean
        ) {
            val rowHeight = 22f
            if (y + rowHeight > BOTTOM_LIMIT) {
                startNewPage()
                drawAttendanceTableHeader()
            }
            val c = canvas ?: return
            if (isAlternate) {
                fillPaint.color = rowAltBg
                c.drawRect(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y + rowHeight, fillPaint)
            }
            c.drawRect(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y + rowHeight, strokePaint)

            val smallBody = TextPaint(bodyPaint).apply { textSize = 9f }
            c.drawText("$index", MARGIN_H + 8f, y + 14.5f, smallBody)
            c.drawText(name.take(30), MARGIN_H + 34f, y + 14.5f, smallBody)
            c.drawText(role.ifBlank { "-" }.take(24), MARGIN_H + 220f, y + 14.5f, smallBody)
            val statusPaint = TextPaint(smallBody).apply {
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                color = if (status == AttendanceStatus.HADIR) emeraldColor else amberColor
            }
            c.drawText(status.label, MARGIN_H + 370f, y + 14.5f, statusPaint)
            c.drawText(note.ifBlank { "-" }.take(14), MARGIN_H + 430f, y + 14.5f, mutedPaint)
            y += rowHeight
        }

        fun drawSignatureBlock(leaderName: String, secretaryName: String) {
            ensureSpace(92f)
            y += 22f
            val c = canvas ?: return
            val leftX = MARGIN_H + 24f
            val rightX = PAGE_WIDTH - MARGIN_H - 160f

            c.drawText("Pimpinan Musyawarah,", leftX, y, bodyPaint)
            c.drawText("Notulis,", rightX, y, bodyPaint)

            y += 46f
            c.drawLine(leftX, y, leftX + 140f, y, strokePaint)
            c.drawLine(rightX, y, rightX + 140f, y, strokePaint)
            y += 14f
            c.drawText(leaderName.ifBlank { "( ............................ )" }, leftX, y, bodyBoldPaint)
            c.drawText(secretaryName.ifBlank { "( ............................ )" }, rightX, y, bodyBoldPaint)
        }
    }
}
