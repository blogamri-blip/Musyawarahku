package com.example.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import com.example.data.local.AttendanceStatus
import com.example.data.local.MeetingWithDetails
import java.net.URLEncoder

object WhatsAppShareHelper {

    fun buildFormattedSummary(details: MeetingWithDetails): String {
        val m = details.meeting
        val sb = StringBuilder()
        sb.appendLine("*NOTULEN MUSYAWARAH*")
        sb.appendLine("*${m.title}*")
        sb.appendLine()
        sb.appendLine("Tanggal: ${DateUtils.formatFullIndonesianDate(m.dateKey)}")
        sb.appendLine("Waktu: ${m.startTimeText} - ${m.endTimeText} WIB")
        if (m.location.isNotBlank()) sb.appendLine("Lokasi: ${m.location}")
        if (m.leaderName.isNotBlank()) sb.appendLine("Pimpinan: ${m.leaderName}")
        if (m.secretaryName.isNotBlank()) sb.appendLine("Notulis: ${m.secretaryName}")

        if (m.agendaNotes.isNotBlank()) {
            sb.appendLine()
            sb.appendLine("*Agenda / Ringkasan:*")
            sb.appendLine(m.agendaNotes.trim())
        }

        sb.appendLine()
        sb.appendLine("*Poin-Poin Keputusan (${details.decisions.size}):*")
        if (details.decisions.isEmpty()) {
            sb.appendLine("- Belum ada poin keputusan.")
        } else {
            details.decisions.sortedBy { it.orderIndex }.forEachIndexed { index, item ->
                val statusIcon = if (item.isCompleted) "[Selesai]" else "[Tindak Lanjut]"
                val picPart = if (item.picName.isNotBlank()) " — PIC: ${item.picName}" else ""
                sb.appendLine("${index + 1}. $statusIcon ${item.content}$picPart")
            }
        }

        val hadirList = details.attendances.filter { it.status == AttendanceStatus.HADIR }
        val izinCount = details.attendances.count { it.status == AttendanceStatus.IZIN }
        val sakitCount = details.attendances.count { it.status == AttendanceStatus.SAKIT }
        val alphaCount = details.attendances.count { it.status == AttendanceStatus.ALPHA }

        sb.appendLine()
        sb.appendLine("*Daftar Hadir (${details.attendances.size} Peserta):*")
        sb.appendLine("Hadir: ${hadirList.size} | Izin: $izinCount | Sakit: $sakitCount | Alpha: $alphaCount")
        if (hadirList.isNotEmpty()) {
            sb.appendLine("Hadir: ${hadirList.joinToString(", ") { it.participantName }}")
        }

        sb.appendLine()
        sb.append("_Dicatat melalui MusyawarahKu_")
        return sb.toString()
    }

    fun shareTextToWhatsApp(context: Context, text: String) {
        val waPackage = findInstalledWhatsAppPackage(context)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            if (waPackage != null) {
                setPackage(waPackage)
            }
        }
        try {
            if (waPackage != null) {
                context.startActivity(intent)
            } else {
                context.startActivity(Intent.createChooser(intent, "Kirim Notulen ke WhatsApp"))
            }
        } catch (_: Exception) {
            val fallback = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            }
            context.startActivity(Intent.createChooser(fallback, "Kirim Notulen"))
        }
    }

    fun sharePdfToWhatsApp(context: Context, pdfUri: Uri, caption: String) {
        val waPackage = findInstalledWhatsAppPackage(context)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, pdfUri)
            putExtra(Intent.EXTRA_TEXT, caption)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (waPackage != null) {
                setPackage(waPackage)
            }
        }
        try {
            if (waPackage != null) {
                context.startActivity(intent)
            } else {
                context.startActivity(Intent.createChooser(intent, "Kirim Laporan PDF"))
            }
        } catch (_: Exception) {
            val fallback = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, pdfUri)
                putExtra(Intent.EXTRA_TEXT, caption)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(fallback, "Kirim Laporan PDF"))
        }
    }

    fun sendToPhoneViaWhatsApp(context: Context, phoneRaw: String, text: String): Boolean {
        val normalized = normalizeIndonesianPhone(phoneRaw) ?: return false
        val encoded = URLEncoder.encode(text, "UTF-8")
        val uri = Uri.parse("https://wa.me/$normalized?text=$encoded")
        val intent = Intent(Intent.ACTION_VIEW, uri)
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun copySummaryToClipboard(context: Context, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Notulen Musyawarah", text))
    }

    fun normalizeIndonesianPhone(raw: String): String? {
        val digits = raw.filter { it.isDigit() }
        if (digits.length < 8) return null
        return when {
            digits.startsWith("0") -> "62" + digits.drop(1)
            digits.startsWith("62") -> digits
            digits.startsWith("8") -> "62$digits"
            else -> digits
        }
    }

    private fun findInstalledWhatsAppPackage(context: Context): String? {
        val pm = context.packageManager
        val candidates = listOf("com.whatsapp", "com.whatsapp.w4b")
        return candidates.firstOrNull { pkg ->
            runCatching {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(pkg, PackageManager.GET_ACTIVITIES)
                true
            }.getOrDefault(false)
        }
    }
}
