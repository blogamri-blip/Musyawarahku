package com.example

import com.example.data.local.AttendanceEntity
import com.example.data.local.AttendanceStatus
import com.example.data.local.DecisionPointEntity
import com.example.data.local.MeetingEntity
import com.example.data.local.MeetingWithDetails
import com.example.util.DateQuickFilter
import com.example.util.DateUtils
import com.example.util.WhatsAppShareHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun `date utils formats dateKey and quick ranges accurately`() {
        val dateKey = 20261202L
        assertEquals("02", DateUtils.formatDayNumber(dateKey))
        assertEquals("2026", DateUtils.formatYear(dateKey))
        val (todayStart, todayEnd) = DateUtils.getQuickFilterRange(DateQuickFilter.TODAY)
        assertEquals(todayStart, todayEnd)
    }

    @Test
    fun `whatsapp helper normalizes Indonesian phone numbers and builds summary`() {
        assertEquals("6281234567890", WhatsAppShareHelper.normalizeIndonesianPhone("0812-3456-7890"))
        assertEquals("6281234567890", WhatsAppShareHelper.normalizeIndonesianPhone("+62 812 3456 7890"))

        val details = MeetingWithDetails(
            meeting = MeetingEntity(
                id = 1L,
                title = "Musyawarah Kerja Bakti",
                dateKey = 20261202L,
                location = "Balai Warga",
                leaderName = "Budi Santoso",
                secretaryName = "Siti Aminah",
                agendaNotes = "Persiapan kerja bakti"
            ),
            decisions = listOf(
                DecisionPointEntity(
                    id = 1L,
                    meetingId = 1L,
                    orderIndex = 0,
                    content = "Pelaksanaan Minggu pagi pukul 07.00",
                    picName = "Pak Joko",
                    isCompleted = true
                )
            ),
            attendances = listOf(
                AttendanceEntity(
                    id = 1L,
                    meetingId = 1L,
                    participantName = "Budi Santoso",
                    participantRole = "Ketua RT",
                    status = AttendanceStatus.HADIR
                )
            )
        )

        val summary = WhatsAppShareHelper.buildFormattedSummary(details)
        assertTrue(summary.contains("*NOTULEN MUSYAWARAH*"))
        assertTrue(summary.contains("Musyawarah Kerja Bakti"))
        assertTrue(summary.contains("Pelaksanaan Minggu pagi pukul 07.00"))
        assertTrue(summary.contains("Budi Santoso"))
    }
}
