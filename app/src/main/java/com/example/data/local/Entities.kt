package com.example.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

enum class SyncStatus {
    PENDING,
    SYNCED,
    FAILED
}

enum class AttendanceStatus(val label: String) {
    HADIR("Hadir"),
    IZIN("Izin"),
    SAKIT("Sakit"),
    ALPHA("Alpha")
}

@Entity(tableName = "members")
data class MemberEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val role: String,
    val unit: String = "",
    val phone: String = "",
    val email: String = "",
    val isActive: Boolean = true,
    val syncStatus: SyncStatus = SyncStatus.PENDING,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "meetings",
    indices = [Index(value = ["dateKey"])]
)
data class MeetingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val category: String = "Musyawarah Warga",
    /** Stored as YYYYMMDD (e.g. 20261202L) for timezone-safe fast date queries */
    val dateKey: Long,
    val startTimeText: String = "19:30",
    val endTimeText: String = "21:00",
    val location: String = "",
    val leaderName: String = "",
    val secretaryName: String = "",
    val agendaNotes: String = "",
    val syncStatus: SyncStatus = SyncStatus.PENDING,
    val driveFileId: String? = null,
    val drivePdfFileId: String? = null,
    val lastSyncedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "decision_points",
    foreignKeys = [
        ForeignKey(
            entity = MeetingEntity::class,
            parentColumns = ["id"],
            childColumns = ["meetingId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["meetingId"])]
)
data class DecisionPointEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val meetingId: Long,
    val orderIndex: Int = 0,
    val content: String,
    val picName: String = "",
    val targetDateText: String = "",
    val isCompleted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "attendance",
    foreignKeys = [
        ForeignKey(
            entity = MeetingEntity::class,
            parentColumns = ["id"],
            childColumns = ["meetingId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = MemberEntity::class,
            parentColumns = ["id"],
            childColumns = ["memberId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index(value = ["meetingId"]), Index(value = ["memberId"])]
)
data class AttendanceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val meetingId: Long,
    val memberId: Long? = null,
    val participantName: String,
    val participantRole: String = "",
    val participantPhone: String = "",
    val status: AttendanceStatus = AttendanceStatus.HADIR,
    val note: String = "",
    val checkedInAt: Long = System.currentTimeMillis()
)

data class MeetingWithDetails(
    @Embedded val meeting: MeetingEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "meetingId"
    )
    val decisions: List<DecisionPointEntity>,
    @Relation(
        parentColumn = "id",
        entityColumn = "meetingId"
    )
    val attendances: List<AttendanceEntity>
)
