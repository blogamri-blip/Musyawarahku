package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MemberDao {
    @Query("SELECT * FROM members ORDER BY isActive DESC, name ASC")
    fun observeAllMembers(): Flow<List<MemberEntity>>

    @Query("SELECT * FROM members WHERE isActive = 1 ORDER BY name ASC")
    fun observeActiveMembers(): Flow<List<MemberEntity>>

    @Query("SELECT * FROM members ORDER BY name ASC")
    suspend fun getAllMembersOnce(): List<MemberEntity>

    @Query("SELECT * FROM members WHERE id = :id")
    suspend fun getMemberById(id: Long): MemberEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMember(member: MemberEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMembers(members: List<MemberEntity>)

    @Update
    suspend fun updateMember(member: MemberEntity)

    @Delete
    suspend fun deleteMember(member: MemberEntity)

    @Query("UPDATE members SET syncStatus = :status WHERE id IN (:ids)")
    suspend fun updateSyncStatus(ids: List<Long>, status: SyncStatus)

    @Query("SELECT COUNT(*) FROM members WHERE syncStatus != 'SYNCED'")
    fun observePendingMembersCount(): Flow<Int>
}

@Dao
interface MeetingDao {
    @Transaction
    @Query(
        """
        SELECT * FROM meetings
        WHERE (:startDateKey IS NULL OR dateKey >= :startDateKey)
          AND (:endDateKey IS NULL OR dateKey <= :endDateKey)
          AND (
              :query = ''
              OR title LIKE '%' || :query || '%'
              OR location LIKE '%' || :query || '%'
              OR leaderName LIKE '%' || :query || '%'
              OR category LIKE '%' || :query || '%'
              OR agendaNotes LIKE '%' || :query || '%'
              OR EXISTS (
                  SELECT 1 FROM decision_points d
                  WHERE d.meetingId = meetings.id
                    AND (d.content LIKE '%' || :query || '%' OR d.picName LIKE '%' || :query || '%')
              )
          )
        ORDER BY dateKey DESC, updatedAt DESC
        """
    )
    fun observeFilteredMeetings(
        query: String,
        startDateKey: Long?,
        endDateKey: Long?
    ): Flow<List<MeetingWithDetails>>

    @Transaction
    @Query("SELECT * FROM meetings ORDER BY dateKey DESC, updatedAt DESC")
    fun observeAllMeetings(): Flow<List<MeetingWithDetails>>

    @Transaction
    @Query("SELECT * FROM meetings WHERE id = :meetingId")
    fun observeMeetingById(meetingId: Long): Flow<MeetingWithDetails?>

    @Transaction
    @Query("SELECT * FROM meetings WHERE id = :meetingId")
    suspend fun getMeetingWithDetailsOnce(meetingId: Long): MeetingWithDetails?

    @Transaction
    @Query("SELECT * FROM meetings WHERE syncStatus != 'SYNCED' ORDER BY updatedAt ASC")
    suspend fun getPendingMeetingsOnce(): List<MeetingWithDetails>

    @Transaction
    @Query("SELECT * FROM meetings ORDER BY dateKey DESC")
    suspend fun getAllMeetingsOnce(): List<MeetingWithDetails>

    @Query("SELECT COUNT(*) FROM meetings WHERE syncStatus != 'SYNCED'")
    fun observePendingMeetingsCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMeeting(meeting: MeetingEntity): Long

    @Update
    suspend fun updateMeeting(meeting: MeetingEntity)

    @Delete
    suspend fun deleteMeeting(meeting: MeetingEntity)

    @Query("DELETE FROM meetings WHERE id = :meetingId")
    suspend fun deleteMeetingById(meetingId: Long)

    @Query("UPDATE meetings SET syncStatus = :status, updatedAt = :updatedAt WHERE id = :meetingId")
    suspend fun markMeetingSyncStatus(
        meetingId: Long,
        status: SyncStatus,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query(
        """
        UPDATE meetings
        SET syncStatus = :status,
            driveFileId = :driveFileId,
            drivePdfFileId = :drivePdfFileId,
            lastSyncedAt = :lastSyncedAt
        WHERE id = :meetingId
        """
    )
    suspend fun updateMeetingDriveSyncResult(
        meetingId: Long,
        status: SyncStatus,
        driveFileId: String?,
        drivePdfFileId: String?,
        lastSyncedAt: Long
    )

    // Decision Points
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDecision(decision: DecisionPointEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDecisions(decisions: List<DecisionPointEntity>)

    @Update
    suspend fun updateDecision(decision: DecisionPointEntity)

    @Delete
    suspend fun deleteDecision(decision: DecisionPointEntity)

    @Query("DELETE FROM decision_points WHERE meetingId = :meetingId")
    suspend fun deleteDecisionsForMeeting(meetingId: Long)

    @Query("SELECT COALESCE(MAX(orderIndex), -1) + 1 FROM decision_points WHERE meetingId = :meetingId")
    suspend fun getNextDecisionOrderIndex(meetingId: Long): Int

    // Attendance
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttendance(attendance: AttendanceEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttendances(attendances: List<AttendanceEntity>)

    @Update
    suspend fun updateAttendance(attendance: AttendanceEntity)

    @Delete
    suspend fun deleteAttendance(attendance: AttendanceEntity)

    @Query("DELETE FROM attendance WHERE meetingId = :meetingId")
    suspend fun deleteAttendancesForMeeting(meetingId: Long)
}
