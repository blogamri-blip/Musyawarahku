package com.example.data.sync

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class DriveFileListResponse(
    val files: List<DriveFileDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class DriveFileDto(
    val id: String,
    val name: String,
    val mimeType: String? = null,
    val modifiedTime: String? = null
)

@JsonClass(generateAdapter = true)
data class UserInfoResponse(
    val email: String? = null,
    val name: String? = null
)

@JsonClass(generateAdapter = true)
data class DecisionBackupDto(
    val orderIndex: Int,
    val content: String,
    val picName: String,
    val targetDateText: String,
    val isCompleted: Boolean,
    val createdAt: Long
)

@JsonClass(generateAdapter = true)
data class AttendanceBackupDto(
    val participantName: String,
    val participantRole: String,
    val participantPhone: String,
    val status: String,
    val note: String,
    val checkedInAt: Long
)

@JsonClass(generateAdapter = true)
data class MeetingBackupPayload(
    val localId: Long,
    val title: String,
    val category: String,
    val dateKey: Long,
    val startTimeText: String,
    val endTimeText: String,
    val location: String,
    val leaderName: String,
    val secretaryName: String,
    val agendaNotes: String,
    val createdAt: Long,
    val updatedAt: Long,
    val decisions: List<DecisionBackupDto>,
    val attendances: List<AttendanceBackupDto>
)

@JsonClass(generateAdapter = true)
data class MemberBackupDto(
    val name: String,
    val role: String,
    val unit: String,
    val phone: String,
    val email: String,
    val isActive: Boolean,
    val createdAt: Long,
    val updatedAt: Long
)

@JsonClass(generateAdapter = true)
data class MembersBackupPayload(
    val exportedAt: Long,
    val members: List<MemberBackupDto>
)
