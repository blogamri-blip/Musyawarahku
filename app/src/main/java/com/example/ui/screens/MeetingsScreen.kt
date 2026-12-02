package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.AttendanceStatus
import com.example.data.local.MeetingWithDetails
import com.example.data.preferences.SyncSettingsState
import com.example.ui.MeetingFilterState
import com.example.ui.components.ConnectivitySyncPill
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.SyncStatusBadge
import com.example.ui.theme.WhatsAppGreen
import com.example.util.DateQuickFilter
import com.example.util.DateUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeetingsScreen(
    meetings: List<MeetingWithDetails>,
    totalMeetingsCount: Int,
    filterState: MeetingFilterState,
    isOnline: Boolean,
    syncSettings: SyncSettingsState,
    pendingSyncCount: Int,
    onSearchQueryChange: (String) -> Unit,
    onSelectQuickFilter: (DateQuickFilter) -> Unit,
    onCustomDateRangeSelected: (Long, Long) -> Unit,
    onClearFilters: () -> Unit,
    onOpenSyncScreen: () -> Unit,
    onOpenMeetingDetail: (Long) -> Unit,
    onCreateMeeting: () -> Unit,
    onQuickPdfExport: (MeetingWithDetails) -> Unit,
    onQuickWhatsAppShare: (MeetingWithDetails) -> Unit,
    modifier: Modifier = Modifier
) {
    var showDateRangeSheet by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onCreateMeeting,
                icon = { Icon(Icons.Rounded.Add, contentDescription = "Buat catatan baru") },
                text = { Text("Catat Musyawarah") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("fab_create_meeting")
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Editorial Top Header Card
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "MusyawarahKu",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Notulen offline, keputusan & daftar hadir",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        ConnectivitySyncPill(
                            isOnline = isOnline,
                            isDriveConnected = syncSettings.isDriveConnected,
                            pendingCount = pendingSyncCount,
                            onClick = onOpenSyncScreen
                        )
                    }

                    // Summary Strip
                    val totalDecisions = meetings.sumOf { it.decisions.size }
                    val completedDecisions = meetings.sumOf { m -> m.decisions.count { it.isCompleted } }
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.18f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.08f)
                                        )
                                    )
                                )
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                StatSummaryItem(
                                    label = "Musyawarah",
                                    value = "$totalMeetingsCount",
                                    modifier = Modifier.weight(1f)
                                )
                                StatSummaryItem(
                                    label = "Keputusan",
                                    value = "$completedDecisions/$totalDecisions",
                                    modifier = Modifier.weight(1f)
                                )
                                StatSummaryItem(
                                    label = "Antrean Sync",
                                    value = "$pendingSyncCount",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    // Search Bar
                    OutlinedTextField(
                        value = filterState.query,
                        onValueChange = onSearchQueryChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("meeting_search_input"),
                        placeholder = { Text("Cari topik, lokasi, pimpinan, atau keputusan...") },
                        leadingIcon = {
                            Icon(Icons.Rounded.Search, contentDescription = "Cari catatan")
                        },
                        trailingIcon = {
                            if (filterState.query.isNotEmpty()) {
                                IconButton(
                                    onClick = { onSearchQueryChange("") },
                                    modifier = Modifier.testTag("clear_meeting_search_button")
                                ) {
                                    Icon(Icons.Rounded.Clear, contentDescription = "Hapus pencarian")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        )
                    )

                    // Quick Date Filter Chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        DateQuickFilter.entries.forEach { quick ->
                            val isSelected = filterState.quickFilter == quick
                            val labelText = if (quick == DateQuickFilter.CUSTOM &&
                                filterState.customStartDateKey != null &&
                                filterState.customEndDateKey != null
                            ) {
                                if (filterState.customStartDateKey == filterState.customEndDateKey) {
                                    DateUtils.formatMediumDate(filterState.customStartDateKey)
                                } else {
                                    "${DateUtils.formatMediumDate(filterState.customStartDateKey)} - ${
                                        DateUtils.formatMediumDate(filterState.customEndDateKey)
                                    }"
                                }
                            } else {
                                quick.label
                            }

                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    if (quick == DateQuickFilter.CUSTOM) {
                                        showDateRangeSheet = true
                                    } else {
                                        onSelectQuickFilter(quick)
                                    }
                                },
                                label = { Text(labelText) },
                                leadingIcon = if (quick == DateQuickFilter.CUSTOM) {
                                    {
                                        Icon(
                                            Icons.Rounded.DateRange,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                } else null,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier.testTag("date_filter_${quick.name.lowercase()}")
                            )
                        }
                    }

                    // Active filter notice
                    val hasActiveFilter = filterState.query.isNotBlank() || filterState.quickFilter != DateQuickFilter.ALL
                    AnimatedVisibility(visible = hasActiveFilter) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Menampilkan ${meetings.size} dari $totalMeetingsCount catatan",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TextButton(
                                onClick = onClearFilters,
                                modifier = Modifier.testTag("reset_filters_button")
                            ) {
                                Text("Reset Filter")
                            }
                        }
                    }
                }
            }

            if (meetings.isEmpty()) {
                item {
                    val isFiltering = filterState.query.isNotBlank() || filterState.quickFilter != DateQuickFilter.ALL
                    EmptyStatePanel(
                        title = if (isFiltering) {
                            "Tidak ada catatan yang cocok"
                        } else {
                            "Mulai Catatan Musyawarah Pertama"
                        },
                        subtitle = if (isFiltering) {
                            "Coba ubah kata kunci pencarian atau pilih rentang tanggal lainnya."
                        } else {
                            "Rekam poin-poin keputusan, kelola daftar hadir peserta secara offline, ekspor ke PDF, kirim ke WhatsApp, dan sinkronkan ke Google Drive."
                        },
                        actionLabel = if (isFiltering) "Tampilkan Semua" else "Buat Catatan Baru",
                        onAction = if (isFiltering) onClearFilters else onCreateMeeting,
                        showBannerImage = !isFiltering
                    )
                }
            } else {
                items(meetings, key = { it.meeting.id }) { item ->
                    MeetingCard(
                        details = item,
                        onClick = { onOpenMeetingDetail(item.meeting.id) },
                        onPdfClick = { onQuickPdfExport(item) },
                        onWhatsAppClick = { onQuickWhatsAppShare(item) }
                    )
                }
            }
        }
    }

    if (showDateRangeSheet) {
        DateRangePickerSheet(
            initialStartKey = filterState.customStartDateKey,
            initialEndKey = filterState.customEndDateKey,
            onDismiss = { showDateRangeSheet = false },
            onApply = { startKey, endKey ->
                onCustomDateRangeSelected(startKey, endKey)
                showDateRangeSheet = false
            }
        )
    }
}

@Composable
private fun StatSummaryItem(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun MeetingCard(
    details: MeetingWithDetails,
    onClick: () -> Unit,
    onPdfClick: () -> Unit,
    onWhatsAppClick: () -> Unit
) {
    val m = details.meeting
    val totalDecisions = details.decisions.size
    val doneDecisions = details.decisions.count { it.isCompleted }
    val hadirCount = details.attendances.count { it.status == AttendanceStatus.HADIR }
    val totalAttendees = details.attendances.size

    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("meeting_card_${m.id}"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                // Calendar Date Badge
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.width(56.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = DateUtils.formatMonthShort(m.dateKey),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = DateUtils.formatDayNumber(m.dateKey),
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = DateUtils.formatYear(m.dateKey),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = m.category,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        SyncStatusBadge(syncStatus = m.syncStatus)
                    }

                    Text(
                        text = m.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "${m.startTimeText} - ${m.endTimeText} WIB",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (m.location.isNotBlank()) {
                            Text("•", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = m.location,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Metrics & Progress
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "$doneDecisions/$totalDecisions Keputusan",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Groups,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (totalAttendees > 0) "Hadir $hadirCount/$totalAttendees" else "Belum ada absensi",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            if (totalDecisions > 0) {
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { doneDecisions.toFloat() / totalDecisions.toFloat() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Quick Actions: PDF & WhatsApp
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onPdfClick,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("card_pdf_btn_${m.id}"),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(
                        Icons.Rounded.PictureAsPdf,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Ekspor PDF", style = MaterialTheme.typography.labelMedium)
                }

                OutlinedButton(
                    onClick = onWhatsAppClick,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("card_wa_btn_${m.id}"),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    border = BorderStroke(1.dp, WhatsAppGreen.copy(alpha = 0.5f))
                ) {
                    Icon(
                        Icons.Rounded.Share,
                        contentDescription = null,
                        tint = WhatsAppGreen,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "WhatsApp",
                        style = MaterialTheme.typography.labelMedium,
                        color = WhatsAppGreen
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateRangePickerSheet(
    initialStartKey: Long?,
    initialEndKey: Long?,
    onDismiss: () -> Unit,
    onApply: (Long, Long) -> Unit
) {
    val state = rememberDateRangePickerState(
        initialSelectedStartDateMillis = initialStartKey?.let { DateUtils.dateKeyToUtcMillis(it) },
        initialSelectedEndDateMillis = initialEndKey?.let { DateUtils.dateKeyToUtcMillis(it) }
    )

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Pilih Tanggal / Rentang",
                    style = MaterialTheme.typography.titleLarge
                )
                TextButton(
                    onClick = {
                        val startMillis = state.selectedStartDateMillis
                        val endMillis = state.selectedEndDateMillis ?: startMillis
                        if (startMillis != null && endMillis != null) {
                            onApply(
                                DateUtils.millisToDateKey(startMillis),
                                DateUtils.millisToDateKey(endMillis)
                            )
                        }
                    },
                    enabled = state.selectedStartDateMillis != null,
                    modifier = Modifier.testTag("apply_date_range_button")
                ) {
                    Text("Terapkan")
                }
            }
            Text(
                text = "Ketuk satu tanggal untuk pencarian hari tertentu, atau ketuk dua tanggal untuk rentang.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            DateRangePicker(
                state = state,
                title = null,
                headline = null,
                showModeToggle = false,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(420.dp)
            )
        }
    }
}
