package com.example.data.repository

import android.content.Context
import com.example.data.local.AttendanceEntity
import com.example.data.local.AttendanceStatus
import com.example.data.local.DecisionPointEntity
import com.example.data.local.MeetingDao
import com.example.data.local.MeetingEntity
import com.example.data.local.MeetingWithDetails
import com.example.data.local.MemberDao
import com.example.data.local.MemberEntity
import com.example.data.local.SyncStatus
import com.example.data.preferences.SyncPreferences
import com.example.data.preferences.SyncSettingsState
import com.example.data.sync.AttendanceBackupDto
import com.example.data.sync.ConnectivityObserver
import com.example.data.sync.DecisionBackupDto
import com.example.data.sync.DriveAuthManager
import com.example.data.sync.DriveAuthOutcome
import com.example.data.sync.DriveSyncService
import com.example.data.sync.MeetingBackupPayload
import com.example.data.sync.MemberBackupDto
import com.example.data.sync.MembersBackupPayload
import com.example.data.sync.SyncScheduler
import com.example.util.PdfReportGenerator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine

sealed class SyncOutcome {
    data class Success(val syncedCount: Int, val message: String) : SyncOutcome()
    data object NotConnected : SyncOutcome()
    data object Offline : SyncOutcome()
    data class NeedsInteractiveAuth(val message: String) : SyncOutcome()
    data class Error(val message: String) : SyncOutcome()
}

class MusyawarahRepository(
    private val context: Context,
    private val memberDao: MemberDao,
    private val meetingDao: MeetingDao,
    private val syncPreferences: SyncPreferences,
    private val connectivityObserver: ConnectivityObserver,
    private val driveAuthManager: DriveAuthManager,
    private val driveSyncService: DriveSyncService
) {
    val isOnline: StateFlow<Boolean> = connectivityObserver.isOnline
    val syncSettings: Flow<SyncSettingsState> = syncPreferences.syncSettingsFlow

    val allMembers: Flow<List<MemberEntity>> = memberDao.observeAllMembers()
    val activeMembers: Flow<List<MemberEntity>> = memberDao.observeActiveMembers()
    val allMeetings: Flow<List<MeetingWithDetails>> = meetingDao.observeAllMeetings()

    val totalPendingSyncCount: Flow<Int> = combine(
        meetingDao.observePendingMeetingsCount(),
        memberDao.observePendingMembersCount()
    ) { meetingsCount, membersCount ->
        meetingsCount + membersCount
    }

    fun observeFilteredMeetings(
        query: String,
        startDateKey: Long?,
        endDateKey: Long?
    ): Flow<List<MeetingWithDetails>> =
        meetingDao.observeFilteredMeetings(query.trim(), startDateKey, endDateKey)

    fun observeMeetingById(meetingId: Long): Flow<MeetingWithDetails?> =
        meetingDao.observeMeetingById(meetingId)

    // --- Member CRUD ---

    suspend fun saveMember(member: MemberEntity): Long {
        val now = System.currentTimeMillis()
        val toSave = member.copy(
            name = member.name.trim(),
            role = member.role.trim(),
            unit = member.unit.trim(),
            phone = member.phone.trim(),
            email = member.email.trim(),
            syncStatus = SyncStatus.PENDING,
            updatedAt = now,
            createdAt = if (member.id == 0L) now else member.createdAt
        )
        val id = memberDao.insertMember(toSave)
        enqueueAutoSyncIfEnabled()
        return id
    }

    suspend fun deleteMember(member: MemberEntity) {
        memberDao.deleteMember(member)
        enqueueAutoSyncIfEnabled()
    }

    // --- Meeting CRUD ---

    suspend fun createOrUpdateMeeting(
        existingId: Long?,
        title: String,
        category: String,
        dateKey: Long,
        startTimeText: String,
        endTimeText: String,
        location: String,
        leaderName: String,
        secretaryName: String,
        agendaNotes: String,
        selectedMemberIds: Set<Long>
    ): Long {
        val now = System.currentTimeMillis()
        val meetingId = if (existingId == null || existingId == 0L) {
            val entity = MeetingEntity(
                title = title.trim(),
                category = category.trim(),
                dateKey = dateKey,
                startTimeText = startTimeText.trim().ifBlank { "19:30" },
                endTimeText = endTimeText.trim().ifBlank { "21:00" },
                location = location.trim(),
                leaderName = leaderName.trim(),
                secretaryName = secretaryName.trim(),
                agendaNotes = agendaNotes.trim(),
                syncStatus = SyncStatus.PENDING,
                createdAt = now,
                updatedAt = now
            )
            meetingDao.insertMeeting(entity)
        } else {
            val current = meetingDao.getMeetingWithDetailsOnce(existingId)?.meeting
            val updated = (current ?: MeetingEntity(id = existingId, title = title, dateKey = dateKey)).copy(
                title = title.trim(),
                category = category.trim(),
                dateKey = dateKey,
                startTimeText = startTimeText.trim().ifBlank { "19:30" },
                endTimeText = endTimeText.trim().ifBlank { "21:00" },
                location = location.trim(),
                leaderName = leaderName.trim(),
                secretaryName = secretaryName.trim(),
                agendaNotes = agendaNotes.trim(),
                syncStatus = SyncStatus.PENDING,
                updatedAt = now
            )
            meetingDao.updateMeeting(updated)
            existingId
        }

        if (selectedMemberIds.isNotEmpty()) {
            addMembersToAttendance(meetingId, selectedMemberIds)
        }
        enqueueAutoSyncIfEnabled()
        return meetingId
    }

    suspend fun deleteMeeting(meetingId: Long) {
        meetingDao.deleteMeetingById(meetingId)
        enqueueAutoSyncIfEnabled()
    }

    // --- Decisions CRUD ---

    suspend fun addDecisionPoint(
        meetingId: Long,
        content: String,
        picName: String,
        targetDateText: String
    ) {
        val nextIndex = meetingDao.getNextDecisionOrderIndex(meetingId)
        meetingDao.insertDecision(
            DecisionPointEntity(
                meetingId = meetingId,
                orderIndex = nextIndex,
                content = content.trim(),
                picName = picName.trim(),
                targetDateText = targetDateText.trim(),
                isCompleted = false
            )
        )
        meetingDao.markMeetingSyncStatus(meetingId, SyncStatus.PENDING)
        enqueueAutoSyncIfEnabled()
    }

    suspend fun updateDecisionPoint(decision: DecisionPointEntity) {
        meetingDao.updateDecision(
            decision.copy(
                content = decision.content.trim(),
                picName = decision.picName.trim(),
                targetDateText = decision.targetDateText.trim()
            )
        )
        meetingDao.markMeetingSyncStatus(decision.meetingId, SyncStatus.PENDING)
        enqueueAutoSyncIfEnabled()
    }

    suspend fun toggleDecisionCompletion(decision: DecisionPointEntity) {
        meetingDao.updateDecision(decision.copy(isCompleted = !decision.isCompleted))
        meetingDao.markMeetingSyncStatus(decision.meetingId, SyncStatus.PENDING)
        enqueueAutoSyncIfEnabled()
    }

    suspend fun deleteDecisionPoint(decision: DecisionPointEntity) {
        meetingDao.deleteDecision(decision)
        meetingDao.markMeetingSyncStatus(decision.meetingId, SyncStatus.PENDING)
        enqueueAutoSyncIfEnabled()
    }

    // --- Attendance CRUD ---

    suspend fun addMembersToAttendance(
        meetingId: Long,
        memberIds: Set<Long>,
        defaultStatus: AttendanceStatus = AttendanceStatus.HADIR
    ) {
        if (memberIds.isEmpty()) return
        val existing = meetingDao.getMeetingWithDetailsOnce(meetingId)?.attendances.orEmpty()
        val existingMemberIds = existing.mapNotNull { it.memberId }.toSet()
        val allMembersList = memberDao.getAllMembersOnce()

        val newAttendances = allMembersList
            .filter { it.id in memberIds && it.id !in existingMemberIds }
            .map { member ->
                AttendanceEntity(
                    meetingId = meetingId,
                    memberId = member.id,
                    participantName = member.name,
                    participantRole = member.role,
                    participantPhone = member.phone,
                    status = defaultStatus
                )
            }
        if (newAttendances.isNotEmpty()) {
            meetingDao.insertAttendances(newAttendances)
            meetingDao.markMeetingSyncStatus(meetingId, SyncStatus.PENDING)
            enqueueAutoSyncIfEnabled()
        }
    }

    suspend fun addGuestAttendance(
        meetingId: Long,
        name: String,
        role: String,
        phone: String,
        status: AttendanceStatus,
        note: String
    ) {
        meetingDao.insertAttendance(
            AttendanceEntity(
                meetingId = meetingId,
                memberId = null,
                participantName = name.trim(),
                participantRole = role.trim(),
                participantPhone = phone.trim(),
                status = status,
                note = note.trim()
            )
        )
        meetingDao.markMeetingSyncStatus(meetingId, SyncStatus.PENDING)
        enqueueAutoSyncIfEnabled()
    }

    suspend fun updateAttendance(attendance: AttendanceEntity) {
        meetingDao.updateAttendance(attendance)
        meetingDao.markMeetingSyncStatus(attendance.meetingId, SyncStatus.PENDING)
        enqueueAutoSyncIfEnabled()
    }

    suspend fun markAllAttendancesStatus(meetingId: Long, status: AttendanceStatus) {
        val current = meetingDao.getMeetingWithDetailsOnce(meetingId)?.attendances.orEmpty()
        current.forEach { att ->
            if (att.status != status) {
                meetingDao.updateAttendance(att.copy(status = status))
            }
        }
        meetingDao.markMeetingSyncStatus(meetingId, SyncStatus.PENDING)
        enqueueAutoSyncIfEnabled()
    }

    suspend fun deleteAttendance(attendance: AttendanceEntity) {
        meetingDao.deleteAttendance(attendance)
        meetingDao.markMeetingSyncStatus(attendance.meetingId, SyncStatus.PENDING)
        enqueueAutoSyncIfEnabled()
    }

    // --- Google Drive Sync & Restore ---

    suspend fun onDriveAuthorized(accessToken: String): SyncOutcome {
        val email = driveSyncService.fetchUserEmail(accessToken)
        syncPreferences.setDriveConnected(email = email)
        return syncPendingToDrive(explicitAccessToken = accessToken)
    }

    suspend fun setAutoSyncEnabled(enabled: Boolean) {
        syncPreferences.setAutoSyncEnabled(enabled)
        if (enabled) {
            enqueueAutoSyncIfEnabled()
        } else {
            SyncScheduler.cancelScheduledSync(context)
        }
    }

    suspend fun disconnectDrive() {
        SyncScheduler.cancelScheduledSync(context)
        syncPreferences.disconnectDrive()
    }

    suspend fun syncPendingToDrive(explicitAccessToken: String? = null): SyncOutcome {
        val settings = syncPreferences.getSnapshot()
        if (!settings.isDriveConnected && explicitAccessToken.isNullOrBlank()) {
            return SyncOutcome.NotConnected
        }
        if (!connectivityObserver.isCurrentlyOnline()) {
            syncPreferences.recordSyncStatus("Perangkat offline. Antrean menunggu koneksi.")
            enqueueAutoSyncIfEnabled()
            return SyncOutcome.Offline
        }

        val token = explicitAccessToken ?: when (val auth = driveAuthManager.authorizeDrive()) {
            is DriveAuthOutcome.Authorized -> auth.accessToken
            is DriveAuthOutcome.NeedsResolution -> {
                syncPreferences.recordSyncStatus(
                    message = "Otorisasi ulang Google Drive diperlukan.",
                    needsReauth = true
                )
                return SyncOutcome.NeedsInteractiveAuth("Silakan konfirmasi akses Google Drive Anda.")
            }
            is DriveAuthOutcome.Error -> {
                syncPreferences.recordSyncStatus(auth.message)
                return SyncOutcome.Error(auth.message)
            }
        }

        val folderResult = driveSyncService.ensureBackupFolder(token, settings.driveFolderId)
        val folderId = folderResult.getOrElse { err ->
            val needsReauth = err is DriveSyncService.DriveUnauthorizedException
            syncPreferences.recordSyncStatus(
                message = err.localizedMessage ?: "Gagal mengakses folder Google Drive.",
                needsReauth = needsReauth
            )
            return if (needsReauth) {
                SyncOutcome.NeedsInteractiveAuth(err.message ?: "Sesi Google Drive kedaluwarsa.")
            } else {
                SyncOutcome.Error(err.localizedMessage ?: "Gagal mengakses folder Google Drive.")
            }
        }
        syncPreferences.setDriveFolderId(folderId)

        var syncedMeetings = 0
        val pendingMeetings = meetingDao.getPendingMeetingsOnce()
        for (details in pendingMeetings) {
            val m = details.meeting
            val payload = MeetingBackupPayload(
                localId = m.id,
                title = m.title,
                category = m.category,
                dateKey = m.dateKey,
                startTimeText = m.startTimeText,
                endTimeText = m.endTimeText,
                location = m.location,
                leaderName = m.leaderName,
                secretaryName = m.secretaryName,
                agendaNotes = m.agendaNotes,
                createdAt = m.createdAt,
                updatedAt = m.updatedAt,
                decisions = details.decisions.sortedBy { it.orderIndex }.map { d ->
                    DecisionBackupDto(
                        orderIndex = d.orderIndex,
                        content = d.content,
                        picName = d.picName,
                        targetDateText = d.targetDateText,
                        isCompleted = d.isCompleted,
                        createdAt = d.createdAt
                    )
                },
                attendances = details.attendances.map { a ->
                    AttendanceBackupDto(
                        participantName = a.participantName,
                        participantRole = a.participantRole,
                        participantPhone = a.participantPhone,
                        status = a.status.name,
                        note = a.note,
                        checkedInAt = a.checkedInAt
                    )
                }
            )
            val jsonName = "Musyawarah_${m.dateKey}_${m.createdAt}.json"
            val jsonResult = driveSyncService.uploadOrUpdateJson(
                accessToken = token,
                folderId = folderId,
                existingFileId = m.driveFileId,
                fileName = jsonName,
                jsonContent = driveSyncService.serializeMeeting(payload)
            )
            val driveJsonId = jsonResult.getOrElse { err ->
                meetingDao.markMeetingSyncStatus(m.id, SyncStatus.FAILED)
                syncPreferences.recordSyncStatus("Sebagian gagal: ${err.localizedMessage}")
                return SyncOutcome.Error(err.localizedMessage ?: "Gagal mengunggah catatan ke Drive.")
            }

            // Also upload/update PDF report alongside JSON backup
            var drivePdfId = m.drivePdfFileId
            val pdfResult = PdfReportGenerator.generateMeetingPdf(context, details)
            if (pdfResult.isSuccess) {
                val pdf = pdfResult.getOrThrow()
                driveSyncService.uploadOrUpdatePdf(
                    accessToken = token,
                    folderId = folderId,
                    existingFileId = m.drivePdfFileId,
                    fileName = pdf.fileName,
                    pdfFile = pdf.file
                ).onSuccess { uploadedPdfId ->
                    drivePdfId = uploadedPdfId
                }
            }

            meetingDao.updateMeetingDriveSyncResult(
                meetingId = m.id,
                status = SyncStatus.SYNCED,
                driveFileId = driveJsonId,
                drivePdfFileId = drivePdfId,
                lastSyncedAt = System.currentTimeMillis()
            )
            syncedMeetings++
        }

        // Sync master members backup
        val allMembersList = memberDao.getAllMembersOnce()
        val hasPendingMembers = allMembersList.any { it.syncStatus != SyncStatus.SYNCED }
        if (hasPendingMembers || allMembersList.isNotEmpty()) {
            val membersPayload = MembersBackupPayload(
                exportedAt = System.currentTimeMillis(),
                members = allMembersList.map { mem ->
                    MemberBackupDto(
                        name = mem.name,
                        role = mem.role,
                        unit = mem.unit,
                        phone = mem.phone,
                        email = mem.email,
                        isActive = mem.isActive,
                        createdAt = mem.createdAt,
                        updatedAt = mem.updatedAt
                    )
                }
            )
            val existingMembersFileId = driveSyncService.findFileIdByName(
                accessToken = token,
                folderId = folderId,
                fileName = DriveSyncService.MEMBERS_BACKUP_FILE
            )
            driveSyncService.uploadOrUpdateJson(
                accessToken = token,
                folderId = folderId,
                existingFileId = existingMembersFileId,
                fileName = DriveSyncService.MEMBERS_BACKUP_FILE,
                jsonContent = driveSyncService.serializeMembers(membersPayload)
            ).onSuccess {
                val pendingMemberIds = allMembersList
                    .filter { it.syncStatus != SyncStatus.SYNCED }
                    .map { it.id }
                if (pendingMemberIds.isNotEmpty()) {
                    memberDao.updateSyncStatus(pendingMemberIds, SyncStatus.SYNCED)
                }
            }
        }

        val now = System.currentTimeMillis()
        val msg = if (syncedMeetings > 0) {
            "Berhasil menyinkronkan $syncedMeetings catatan musyawarah & daftar anggota."
        } else {
            "Semua data sudah tersinkron dengan Google Drive."
        }
        syncPreferences.recordSyncStatus(message = msg, timestampMs = now, needsReauth = false)
        return SyncOutcome.Success(syncedCount = syncedMeetings, message = msg)
    }

    suspend fun restoreFromDrive(explicitAccessToken: String? = null): SyncOutcome {
        if (!connectivityObserver.isCurrentlyOnline()) {
            return SyncOutcome.Offline
        }
        val settings = syncPreferences.getSnapshot()
        val token = explicitAccessToken ?: when (val auth = driveAuthManager.authorizeDrive()) {
            is DriveAuthOutcome.Authorized -> auth.accessToken
            is DriveAuthOutcome.NeedsResolution -> {
                return SyncOutcome.NeedsInteractiveAuth("Konfirmasi akses Google Drive untuk memulihkan data.")
            }
            is DriveAuthOutcome.Error -> return SyncOutcome.Error(auth.message)
        }

        val folderId = driveSyncService.ensureBackupFolder(token, settings.driveFolderId)
            .getOrElse { return SyncOutcome.Error(it.localizedMessage ?: "Folder backup Drive tidak ditemukan.") }
        syncPreferences.setDriveFolderId(folderId)

        val files = driveSyncService.listBackupJsonFiles(token, folderId)
            .getOrElse { return SyncOutcome.Error(it.localizedMessage ?: "Gagal membaca file di Google Drive.") }

        var restoredCount = 0

        // 1. Restore members
        val membersFile = files.firstOrNull { it.name == DriveSyncService.MEMBERS_BACKUP_FILE }
        if (membersFile != null) {
            driveSyncService.downloadFileText(token, membersFile.id).onSuccess { json ->
                val payload = driveSyncService.deserializeMembers(json)
                if (payload != null) {
                    val existing = memberDao.getAllMembersOnce()
                    val existingKeys = existing.map { "${it.name.lowercase()}|${it.phone}" }.toSet()
                    val newMembers = payload.members.filter {
                        "${it.name.lowercase()}|${it.phone}" !in existingKeys
                    }.map { dto ->
                        MemberEntity(
                            name = dto.name,
                            role = dto.role,
                            unit = dto.unit,
                            phone = dto.phone,
                            email = dto.email,
                            isActive = dto.isActive,
                            syncStatus = SyncStatus.SYNCED,
                            createdAt = dto.createdAt,
                            updatedAt = dto.updatedAt
                        )
                    }
                    if (newMembers.isNotEmpty()) {
                        memberDao.insertMembers(newMembers)
                        restoredCount += newMembers.size
                    }
                }
            }
        }

        // 2. Restore meetings
        val existingMeetings = meetingDao.getAllMeetingsOnce().map { it.meeting }
        val existingKeys = existingMeetings.map { "${it.dateKey}|${it.createdAt}|${it.title}" }.toSet()
        val existingDriveIds = existingMeetings.mapNotNull { it.driveFileId }.toSet()

        files.filter { it.name.startsWith("Musyawarah_") && it.name.endsWith(".json") }
            .forEach { fileDto ->
                if (fileDto.id in existingDriveIds) return@forEach
                driveSyncService.downloadFileText(token, fileDto.id).onSuccess { json ->
                    val payload = driveSyncService.deserializeMeeting(json) ?: return@onSuccess
                    val key = "${payload.dateKey}|${payload.createdAt}|${payload.title}"
                    if (key in existingKeys) return@onSuccess

                    val insertedMeetingId = meetingDao.insertMeeting(
                        MeetingEntity(
                            title = payload.title,
                            category = payload.category,
                            dateKey = payload.dateKey,
                            startTimeText = payload.startTimeText,
                            endTimeText = payload.endTimeText,
                            location = payload.location,
                            leaderName = payload.leaderName,
                            secretaryName = payload.secretaryName,
                            agendaNotes = payload.agendaNotes,
                            syncStatus = SyncStatus.SYNCED,
                            driveFileId = fileDto.id,
                            lastSyncedAt = System.currentTimeMillis(),
                            createdAt = payload.createdAt,
                            updatedAt = payload.updatedAt
                        )
                    )
                    if (payload.decisions.isNotEmpty()) {
                        meetingDao.insertDecisions(
                            payload.decisions.map { d ->
                                DecisionPointEntity(
                                    meetingId = insertedMeetingId,
                                    orderIndex = d.orderIndex,
                                    content = d.content,
                                    picName = d.picName,
                                    targetDateText = d.targetDateText,
                                    isCompleted = d.isCompleted,
                                    createdAt = d.createdAt
                                )
                            }
                        )
                    }
                    if (payload.attendances.isNotEmpty()) {
                        meetingDao.insertAttendances(
                            payload.attendances.map { a ->
                                AttendanceEntity(
                                    meetingId = insertedMeetingId,
                                    memberId = null,
                                    participantName = a.participantName,
                                    participantRole = a.participantRole,
                                    participantPhone = a.participantPhone,
                                    status = runCatching { AttendanceStatus.valueOf(a.status) }
                                        .getOrDefault(AttendanceStatus.HADIR),
                                    note = a.note,
                                    checkedInAt = a.checkedInAt
                                )
                            }
                        )
                    }
                    restoredCount++
                }
            }

        val msg = if (restoredCount > 0) {
            "Berhasil memulihkan $restoredCount data dari Google Drive."
        } else {
            "Semua data dari Google Drive sudah tersedia di perangkat ini."
        }
        syncPreferences.recordSyncStatus(message = msg, timestampMs = System.currentTimeMillis())
        return SyncOutcome.Success(syncedCount = restoredCount, message = msg)
    }

    private suspend fun enqueueAutoSyncIfEnabled() {
        val settings = syncPreferences.getSnapshot()
        if (settings.isDriveConnected && settings.autoSyncEnabled) {
            SyncScheduler.scheduleSyncWhenOnline(context)
        }
    }
}
