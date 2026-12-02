package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAddAlt1
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.local.AttendanceEntity
import com.example.data.local.AttendanceStatus
import com.example.data.local.DecisionPointEntity
import com.example.data.local.MeetingWithDetails
import com.example.data.local.MemberEntity
import com.example.ui.components.AttendanceStatusBadge
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.InitialsAvatar
import com.example.ui.components.SyncStatusBadge
import com.example.ui.theme.WhatsAppGreen
import com.example.util.DateUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeetingDetailScreen(
    details: MeetingWithDetails?,
    allMembers: List<MemberEntity>,
    isGeneratingPdf: Boolean,
    onBack: () -> Unit,
    onEditMeeting: () -> Unit,
    onDeleteMeeting: () -> Unit,
    onExportPdf: () -> Unit,
    onOpenWhatsAppShare: () -> Unit,
    onAddDecision: (content: String, picName: String, targetDate: String) -> Unit,
    onUpdateDecision: (DecisionPointEntity) -> Unit,
    onToggleDecision: (DecisionPointEntity) -> Unit,
    onDeleteDecision: (DecisionPointEntity) -> Unit,
    onAddMembersToAttendance: (Set<Long>) -> Unit,
    onAddGuestAttendance: (name: String, role: String, phone: String, status: AttendanceStatus, note: String) -> Unit,
    onUpdateAttendanceStatus: (AttendanceEntity, AttendanceStatus) -> Unit,
    onMarkAllPresent: () -> Unit,
    onDeleteAttendance: (AttendanceEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Keputusan, 1 = Daftar Hadir
    var showDeleteMeetingDialog by remember { mutableStateOf(false) }
    var showDecisionSheet by remember { mutableStateOf(false) }
    var editingDecision by remember { mutableStateOf<DecisionPointEntity?>(null) }
    var showMemberPickerSheet by remember { mutableStateOf(false) }
    var showGuestSheet by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Detail Musyawarah") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("detail_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali")
                    }
                },
                actions = {
                    if (details != null) {
                        IconButton(
                            onClick = onEditMeeting,
                            modifier = Modifier.testTag("detail_edit_button")
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit catatan")
                        }
                        IconButton(
                            onClick = { showDeleteMeetingDialog = true },
                            modifier = Modifier.testTag("detail_delete_button")
                        ) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "Hapus catatan",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        if (details == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Catatan musyawarah tidak ditemukan.", style = MaterialTheme.typography.titleMedium)
            }
            return@Scaffold
        }

        val m = details.meeting
        val sortedDecisions = remember(details.decisions) {
            details.decisions.sortedBy { it.orderIndex }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Meeting Header Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = MaterialTheme.shapes.extraSmall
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
                            style = MaterialTheme.typography.headlineSmall
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            MetaRow(
                                icon = Icons.Rounded.CalendarMonth,
                                text = DateUtils.formatFullIndonesianDate(m.dateKey)
                            )
                            MetaRow(
                                icon = Icons.Rounded.Schedule,
                                text = "${m.startTimeText} - ${m.endTimeText} WIB"
                            )
                            if (m.location.isNotBlank()) {
                                MetaRow(icon = Icons.Rounded.LocationOn, text = m.location)
                            }
                            if (m.leaderName.isNotBlank() || m.secretaryName.isNotBlank()) {
                                val leadership = buildList {
                                    if (m.leaderName.isNotBlank()) add("Pimpinan: ${m.leaderName}")
                                    if (m.secretaryName.isNotBlank()) add("Notulis: ${m.secretaryName}")
                                }.joinToString("  •  ")
                                MetaRow(icon = Icons.Rounded.Person, text = leadership)
                            }
                        }

                        if (m.agendaNotes.isNotBlank()) {
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = "Agenda / Ringkasan",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = m.agendaNotes,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        }

                        // Export PDF & WhatsApp Buttons
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onExportPdf,
                                enabled = !isGeneratingPdf,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("detail_export_pdf_button")
                            ) {
                                if (isGeneratingPdf) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                } else {
                                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null)
                                }
                                Spacer(Modifier.width(6.dp))
                                Text("Ekspor PDF")
                            }

                            Button(
                                onClick = onOpenWhatsAppShare,
                                colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("detail_whatsapp_button")
                            ) {
                                Icon(Icons.Rounded.Chat, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("WhatsApp")
                            }
                        }
                    }
                }
            }

            // Segmented Tabs: Decisions vs Attendance
            item {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        modifier = Modifier.testTag("tab_decisions")
                    ) {
                        Text("Keputusan (${sortedDecisions.size})")
                    }
                    SegmentedButton(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        modifier = Modifier.testTag("tab_attendance")
                    ) {
                        Text("Daftar Hadir (${details.attendances.size})")
                    }
                }
            }

            if (selectedTab == 0) {
                // Decision Points Toolbar
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Poin-Poin Keputusan",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Button(
                            onClick = {
                                editingDecision = null
                                showDecisionSheet = true
                            },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("add_decision_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Tambah Poin")
                        }
                    }
                }

                if (sortedDecisions.isEmpty()) {
                    item {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "Belum ada poin keputusan",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Ketuk 'Tambah Poin' untuk mencatat kesepakatan rapat beserta penanggung jawabnya.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    itemsIndexed(sortedDecisions, key = { _, item -> item.id }) { index, decision ->
                        DecisionItemCard(
                            number = index + 1,
                            decision = decision,
                            onToggle = { onToggleDecision(decision) },
                            onEdit = {
                                editingDecision = decision
                                showDecisionSheet = true
                            },
                            onDelete = { onDeleteDecision(decision) }
                        )
                    }
                }
            } else {
                // Attendance Toolbar & Summary
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        val hadir = details.attendances.count { it.status == AttendanceStatus.HADIR }
                        val izin = details.attendances.count { it.status == AttendanceStatus.IZIN }
                        val sakit = details.attendances.count { it.status == AttendanceStatus.SAKIT }
                        val alpha = details.attendances.count { it.status == AttendanceStatus.ALPHA }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AttendanceSummaryPill("Hadir: $hadir")
                            AttendanceSummaryPill("Izin: $izin")
                            AttendanceSummaryPill("Sakit: $sakit")
                            AttendanceSummaryPill("Alpha: $alpha")
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { showMemberPickerSheet = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("pick_members_button"),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                            ) {
                                Icon(Icons.Rounded.GroupAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Dari Anggota")
                            }
                            OutlinedButton(
                                onClick = { showGuestSheet = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("add_guest_button"),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                            ) {
                                Icon(Icons.Rounded.PersonAddAlt1, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Tambah Tamu")
                            }
                        }

                        if (details.attendances.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(
                                    onClick = onMarkAllPresent,
                                    modifier = Modifier.testTag("mark_all_present_button")
                                ) {
                                    Icon(Icons.Rounded.DoneAll, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Tandai Semua Hadir")
                                }
                            }
                        }
                    }
                }

                if (details.attendances.isEmpty()) {
                    item {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("Daftar hadir masih kosong", style = MaterialTheme.typography.titleSmall)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Pilih peserta dari Data Anggota atau tambahkan peserta tamu.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    itemsIndexed(details.attendances, key = { _, att -> att.id }) { _, att ->
                        AttendanceRowCard(
                            attendance = att,
                            onStatusSelected = { newStatus -> onUpdateAttendanceStatus(att, newStatus) },
                            onDelete = { onDeleteAttendance(att) }
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(32.dp)) }
        }
    }

    if (showDeleteMeetingDialog && details != null) {
        ConfirmDeleteDialog(
            title = "Hapus Catatan Musyawarah?",
            message = "Catatan \"${details.meeting.title}\" beserta seluruh poin keputusan dan daftar hadirnya akan dihapus permanen dari perangkat.",
            onConfirm = {
                showDeleteMeetingDialog = false
                onDeleteMeeting()
            },
            onDismiss = { showDeleteMeetingDialog = false }
        )
    }

    if (showDecisionSheet) {
        DecisionEditorSheet(
            initialDecision = editingDecision,
            onDismiss = { showDecisionSheet = false },
            onSave = { content, pic, target ->
                val existing = editingDecision
                if (existing == null) {
                    onAddDecision(content, pic, target)
                } else {
                    onUpdateDecision(
                        existing.copy(
                            content = content,
                            picName = pic,
                            targetDateText = target
                        )
                    )
                }
                showDecisionSheet = false
            }
        )
    }

    if (showMemberPickerSheet && details != null) {
        val alreadyIds = details.attendances.mapNotNull { it.memberId }.toSet()
        MemberPickerSheet(
            members = allMembers,
            alreadyAddedMemberIds = alreadyIds,
            onDismiss = { showMemberPickerSheet = false },
            onConfirmSelection = { ids ->
                onAddMembersToAttendance(ids)
                showMemberPickerSheet = false
            }
        )
    }

    if (showGuestSheet) {
        GuestAttendanceSheet(
            onDismiss = { showGuestSheet = false },
            onSave = { name, role, phone, status, note ->
                onAddGuestAttendance(name, role, phone, status, note)
                showGuestSheet = false
            }
        )
    }
}

@Composable
private fun MetaRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun AttendanceSummaryPill(text: String) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun DecisionItemCard(
    number: Int,
    decision: DecisionPointEntity,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("decision_card_${decision.id}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (decision.isCompleted) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            }
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Checkbox(
                checked = decision.isCompleted,
                onCheckedChange = { onToggle() },
                modifier = Modifier.testTag("decision_checkbox_${decision.id}")
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(top = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "$number. ${decision.content}",
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.Medium,
                        textDecoration = if (decision.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                    ),
                    color = if (decision.isCompleted) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
                val meta = buildList {
                    if (decision.picName.isNotBlank()) add("PIC: ${decision.picName}")
                    if (decision.targetDateText.isNotBlank()) add("Target: ${decision.targetDateText}")
                    add(if (decision.isCompleted) "Selesai" else "Tindak Lanjut")
                }.joinToString("  •  ")
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row {
                IconButton(onClick = onEdit, modifier = Modifier.testTag("decision_edit_${decision.id}")) {
                    Icon(
                        Icons.Rounded.Edit,
                        contentDescription = "Edit keputusan",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.testTag("decision_delete_${decision.id}")) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = "Hapus keputusan",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun AttendanceRowCard(
    attendance: AttendanceEntity,
    onStatusSelected: (AttendanceStatus) -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("attendance_card_${attendance.id}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                InitialsAvatar(name = attendance.participantName, modifier = Modifier.size(38.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(attendance.participantName, style = MaterialTheme.typography.titleSmall)
                    if (attendance.participantRole.isNotBlank()) {
                        Text(
                            attendance.participantRole,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                AttendanceStatusBadge(status = attendance.status)
                IconButton(onClick = onDelete, modifier = Modifier.testTag("attendance_delete_${attendance.id}")) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = "Hapus peserta",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AttendanceStatus.entries.forEach { st ->
                    FilterChip(
                        selected = attendance.status == st,
                        onClick = { onStatusSelected(st) },
                        label = { Text(st.label, style = MaterialTheme.typography.labelMedium) }
                    )
                }
            }
        }
    }
}
