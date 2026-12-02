package com.example.ui

import android.app.Application
import android.app.PendingIntent
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.MusyawarahApp
import com.example.data.local.AttendanceEntity
import com.example.data.local.AttendanceStatus
import com.example.data.local.DecisionPointEntity
import com.example.data.local.MeetingWithDetails
import com.example.data.local.MemberEntity
import com.example.data.preferences.SyncSettingsState
import com.example.data.repository.MusyawarahRepository
import com.example.data.repository.SyncOutcome
import com.example.data.sync.DriveAuthManager
import com.example.data.sync.DriveAuthOutcome
import com.example.util.DateQuickFilter
import com.example.util.DateUtils
import com.example.util.GeneratedPdfResult
import com.example.util.PdfReportGenerator
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MeetingFilterState(
    val query: String = "",
    val quickFilter: DateQuickFilter = DateQuickFilter.ALL,
    val customStartDateKey: Long? = null,
    val customEndDateKey: Long? = null
) {
    val effectiveDateRange: Pair<Long?, Long?>
        get() = when (quickFilter) {
            DateQuickFilter.CUSTOM -> customStartDateKey to customEndDateKey
            else -> DateUtils.getQuickFilterRange(quickFilter)
        }
}

sealed class UiEvent {
    data class ShowMessage(val text: String) : UiEvent()
    data class LaunchDriveResolution(val pendingIntent: PendingIntent) : UiEvent()
    data class PdfReady(val result: GeneratedPdfResult, val shareToWhatsAppImmediately: Boolean) : UiEvent()
}

@OptIn(ExperimentalCoroutinesApi::class)
class MusyawarahViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as MusyawarahApp
    private val repository: MusyawarahRepository = app.container.repository
    private val driveAuthManager: DriveAuthManager = app.container.driveAuthManager

    private val _filterState = MutableStateFlow(MeetingFilterState())
    val filterState: StateFlow<MeetingFilterState> = _filterState.asStateFlow()

    private val _memberQuery = MutableStateFlow("")
    val memberQuery: StateFlow<String> = _memberQuery.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _isGeneratingPdf = MutableStateFlow(false)
    val isGeneratingPdf: StateFlow<Boolean> = _isGeneratingPdf.asStateFlow()

    private val _uiEvents = MutableSharedFlow<UiEvent>()
    val uiEvents: SharedFlow<UiEvent> = _uiEvents.asSharedFlow()

    private var pendingDriveActionAfterAuth: DrivePostAuthAction = DrivePostAuthAction.SYNC

    private enum class DrivePostAuthAction {
        SYNC,
        RESTORE
    }

    val isOnline: StateFlow<Boolean> = repository.isOnline
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val syncSettings: StateFlow<SyncSettingsState> = repository.syncSettings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SyncSettingsState())

    val pendingSyncCount: StateFlow<Int> = repository.totalPendingSyncCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val allMeetings: StateFlow<List<MeetingWithDetails>> = repository.allMeetings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredMeetings: StateFlow<List<MeetingWithDetails>> = _filterState
        .flatMapLatest { filter ->
            val (start, end) = filter.effectiveDateRange
            repository.observeFilteredMeetings(filter.query, start, end)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allMembers: StateFlow<List<MemberEntity>> = repository.allMembers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredMembers: StateFlow<List<MemberEntity>> = combine(
        repository.allMembers,
        _memberQuery
    ) { members, query ->
        val trimmed = query.trim().lowercase()
        if (trimmed.isBlank()) {
            members
        } else {
            members.filter {
                it.name.lowercase().contains(trimmed) ||
                    it.role.lowercase().contains(trimmed) ||
                    it.unit.lowercase().contains(trimmed) ||
                    it.phone.contains(trimmed)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun observeMeeting(meetingId: Long): StateFlow<MeetingWithDetails?> =
        repository.observeMeetingById(meetingId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // --- Search & Date Filters ---

    fun updateSearchQuery(query: String) {
        _filterState.value = _filterState.value.copy(query = query)
    }

    fun selectQuickDateFilter(filter: DateQuickFilter) {
        _filterState.value = _filterState.value.copy(
            quickFilter = filter,
            customStartDateKey = if (filter != DateQuickFilter.CUSTOM) null else _filterState.value.customStartDateKey,
            customEndDateKey = if (filter != DateQuickFilter.CUSTOM) null else _filterState.value.customEndDateKey
        )
    }

    fun setCustomDateRange(startDateKey: Long, endDateKey: Long) {
        _filterState.value = _filterState.value.copy(
            quickFilter = DateQuickFilter.CUSTOM,
            customStartDateKey = minOf(startDateKey, endDateKey),
            customEndDateKey = maxOf(startDateKey, endDateKey)
        )
    }

    fun clearFilters() {
        _filterState.value = MeetingFilterState()
    }

    fun updateMemberSearchQuery(query: String) {
        _memberQuery.value = query
    }

    // --- Member CRUD ---

    fun saveMember(member: MemberEntity) {
        viewModelScope.launch {
            repository.saveMember(member)
            _uiEvents.emit(
                UiEvent.ShowMessage(
                    if (member.id == 0L) "Anggota ditambahkan" else "Data anggota diperbarui"
                )
            )
        }
    }

    fun deleteMember(member: MemberEntity) {
        viewModelScope.launch {
            repository.deleteMember(member)
            _uiEvents.emit(UiEvent.ShowMessage("${member.name} dihapus dari daftar anggota"))
        }
    }

    // --- Meeting CRUD ---

    fun saveMeeting(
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
        selectedMemberIds: Set<Long>,
        onSaved: (Long) -> Unit
    ) {
        viewModelScope.launch {
            val savedId = repository.createOrUpdateMeeting(
                existingId = existingId,
                title = title,
                category = category,
                dateKey = dateKey,
                startTimeText = startTimeText,
                endTimeText = endTimeText,
                location = location,
                leaderName = leaderName,
                secretaryName = secretaryName,
                agendaNotes = agendaNotes,
                selectedMemberIds = selectedMemberIds
            )
            _uiEvents.emit(
                UiEvent.ShowMessage(
                    if (existingId == null || existingId == 0L) {
                        "Catatan musyawarah disimpan offline"
                    } else {
                        "Catatan musyawarah diperbarui"
                    }
                )
            )
            onSaved(savedId)
        }
    }

    fun deleteMeeting(meetingId: Long, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteMeeting(meetingId)
            _uiEvents.emit(UiEvent.ShowMessage("Catatan musyawarah dihapus"))
            onDeleted()
        }
    }

    // --- Decision Points ---

    fun addDecision(meetingId: Long, content: String, picName: String, targetDateText: String) {
        if (content.isBlank()) return
        viewModelScope.launch {
            repository.addDecisionPoint(meetingId, content, picName, targetDateText)
            _uiEvents.emit(UiEvent.ShowMessage("Poin keputusan ditambahkan"))
        }
    }

    fun updateDecision(decision: DecisionPointEntity) {
        viewModelScope.launch {
            repository.updateDecisionPoint(decision)
            _uiEvents.emit(UiEvent.ShowMessage("Poin keputusan diperbarui"))
        }
    }

    fun toggleDecision(decision: DecisionPointEntity) {
        viewModelScope.launch {
            repository.toggleDecisionCompletion(decision)
        }
    }

    fun deleteDecision(decision: DecisionPointEntity) {
        viewModelScope.launch {
            repository.deleteDecisionPoint(decision)
            _uiEvents.emit(UiEvent.ShowMessage("Poin keputusan dihapus"))
        }
    }

    // --- Attendance ---

    fun addMembersToAttendance(meetingId: Long, memberIds: Set<Long>) {
        if (memberIds.isEmpty()) return
        viewModelScope.launch {
            repository.addMembersToAttendance(meetingId, memberIds)
            _uiEvents.emit(UiEvent.ShowMessage("${memberIds.size} peserta ditambahkan ke daftar hadir"))
        }
    }

    fun addGuestAttendance(
        meetingId: Long,
        name: String,
        role: String,
        phone: String,
        status: AttendanceStatus,
        note: String
    ) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.addGuestAttendance(meetingId, name, role, phone, status, note)
            _uiEvents.emit(UiEvent.ShowMessage("Peserta tamu ditambahkan"))
        }
    }

    fun updateAttendanceStatus(attendance: AttendanceEntity, newStatus: AttendanceStatus) {
        viewModelScope.launch {
            repository.updateAttendance(attendance.copy(status = newStatus))
        }
    }

    fun markAllPresent(meetingId: Long) {
        viewModelScope.launch {
            repository.markAllAttendancesStatus(meetingId, AttendanceStatus.HADIR)
            _uiEvents.emit(UiEvent.ShowMessage("Semua peserta ditandai Hadir"))
        }
    }

    fun deleteAttendance(attendance: AttendanceEntity) {
        viewModelScope.launch {
            repository.deleteAttendance(attendance)
        }
    }

    // --- PDF Export ---

    fun generatePdfReport(details: MeetingWithDetails, shareToWhatsAppImmediately: Boolean = false) {
        viewModelScope.launch {
            _isGeneratingPdf.value = true
            val result = PdfReportGenerator.generateMeetingPdf(getApplication(), details)
            _isGeneratingPdf.value = false
            result.fold(
                onSuccess = { pdf ->
                    _uiEvents.emit(UiEvent.PdfReady(pdf, shareToWhatsAppImmediately))
                },
                onFailure = { err ->
                    _uiEvents.emit(
                        UiEvent.ShowMessage("Gagal membuat PDF: ${err.localizedMessage ?: "Kesalahan tidak diketahui"}")
                    )
                }
            )
        }
    }

    // --- Google Drive OAuth & Sync ---

    fun connectAndSyncGoogleDrive() {
        pendingDriveActionAfterAuth = DrivePostAuthAction.SYNC
        startDriveAuthorizationAndRun()
    }

    fun syncNow() {
        viewModelScope.launch {
            if (!isOnline.value) {
                _uiEvents.emit(
                    UiEvent.ShowMessage("Perangkat sedang offline. Sinkronisasi akan berjalan otomatis saat kembali online.")
                )
                return@launch
            }
            _isSyncing.value = true
            when (val outcome = repository.syncPendingToDrive()) {
                is SyncOutcome.Success -> {
                    _isSyncing.value = false
                    _uiEvents.emit(UiEvent.ShowMessage(outcome.message))
                }
                is SyncOutcome.NotConnected -> {
                    _isSyncing.value = false
                    connectAndSyncGoogleDrive()
                }
                is SyncOutcome.Offline -> {
                    _isSyncing.value = false
                    _uiEvents.emit(UiEvent.ShowMessage("Perangkat offline. Menunggu koneksi internet."))
                }
                is SyncOutcome.NeedsInteractiveAuth -> {
                    _isSyncing.value = false
                    pendingDriveActionAfterAuth = DrivePostAuthAction.SYNC
                    startDriveAuthorizationAndRun()
                }
                is SyncOutcome.Error -> {
                    _isSyncing.value = false
                    _uiEvents.emit(UiEvent.ShowMessage(outcome.message))
                }
            }
        }
    }

    fun restoreFromDrive() {
        viewModelScope.launch {
            if (!isOnline.value) {
                _uiEvents.emit(UiEvent.ShowMessage("Perlu koneksi internet untuk memulihkan data dari Google Drive."))
                return@launch
            }
            _isSyncing.value = true
            when (val outcome = repository.restoreFromDrive()) {
                is SyncOutcome.Success -> {
                    _isSyncing.value = false
                    _uiEvents.emit(UiEvent.ShowMessage(outcome.message))
                }
                is SyncOutcome.NeedsInteractiveAuth -> {
                    _isSyncing.value = false
                    pendingDriveActionAfterAuth = DrivePostAuthAction.RESTORE
                    startDriveAuthorizationAndRun()
                }
                is SyncOutcome.Offline -> {
                    _isSyncing.value = false
                    _uiEvents.emit(UiEvent.ShowMessage("Perangkat sedang offline."))
                }
                is SyncOutcome.NotConnected -> {
                    _isSyncing.value = false
                    pendingDriveActionAfterAuth = DrivePostAuthAction.RESTORE
                    startDriveAuthorizationAndRun()
                }
                is SyncOutcome.Error -> {
                    _isSyncing.value = false
                    _uiEvents.emit(UiEvent.ShowMessage(outcome.message))
                }
            }
        }
    }

    fun handleDriveAuthActivityResult(data: Intent?) {
        viewModelScope.launch {
            val tokenResult = driveAuthManager.extractTokenFromIntent(data)
            tokenResult.fold(
                onSuccess = { token ->
                    _isSyncing.value = true
                    val outcome = when (pendingDriveActionAfterAuth) {
                        DrivePostAuthAction.SYNC -> repository.onDriveAuthorized(token)
                        DrivePostAuthAction.RESTORE -> {
                            repository.onDriveAuthorized(token)
                            repository.restoreFromDrive(explicitAccessToken = token)
                        }
                    }
                    _isSyncing.value = false
                    val msg = when (outcome) {
                        is SyncOutcome.Success -> outcome.message
                        is SyncOutcome.Error -> outcome.message
                        is SyncOutcome.Offline -> "Akun terhubung. Sinkronisasi menunggu koneksi internet."
                        else -> "Google Drive berhasil dihubungkan."
                    }
                    _uiEvents.emit(UiEvent.ShowMessage(msg))
                },
                onFailure = { err ->
                    _uiEvents.emit(
                        UiEvent.ShowMessage(err.localizedMessage ?: "Otorisasi Google Drive dibatalkan.")
                    )
                }
            )
        }
    }

    fun setAutoSyncEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAutoSyncEnabled(enabled)
        }
    }

    fun disconnectDrive() {
        viewModelScope.launch {
            repository.disconnectDrive()
            _uiEvents.emit(UiEvent.ShowMessage("Integrasi Google Drive diputuskan"))
        }
    }

    private fun startDriveAuthorizationAndRun() {
        viewModelScope.launch {
            if (!isOnline.value) {
                _uiEvents.emit(UiEvent.ShowMessage("Hubungkan perangkat ke internet untuk otorisasi Google Drive."))
                return@launch
            }
            _isSyncing.value = true
            when (val auth = driveAuthManager.authorizeDrive()) {
                is DriveAuthOutcome.Authorized -> {
                    val outcome = when (pendingDriveActionAfterAuth) {
                        DrivePostAuthAction.SYNC -> repository.onDriveAuthorized(auth.accessToken)
                        DrivePostAuthAction.RESTORE -> {
                            repository.onDriveAuthorized(auth.accessToken)
                            repository.restoreFromDrive(auth.accessToken)
                        }
                    }
                    _isSyncing.value = false
                    val msg = when (outcome) {
                        is SyncOutcome.Success -> outcome.message
                        is SyncOutcome.Error -> outcome.message
                        else -> "Sinkronisasi selesai."
                    }
                    _uiEvents.emit(UiEvent.ShowMessage(msg))
                }
                is DriveAuthOutcome.NeedsResolution -> {
                    _isSyncing.value = false
                    _uiEvents.emit(UiEvent.LaunchDriveResolution(auth.pendingIntent))
                }
                is DriveAuthOutcome.Error -> {
                    _isSyncing.value = false
                    _uiEvents.emit(UiEvent.ShowMessage(auth.message))
                }
            }
        }
    }

    fun showMessage(text: String) {
        viewModelScope.launch {
            _uiEvents.emit(UiEvent.ShowMessage(text))
        }
    }

    class Factory(private val application: Application) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(MusyawarahViewModel::class.java)) {
                return MusyawarahViewModel(application) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class")
        }
    }
}
