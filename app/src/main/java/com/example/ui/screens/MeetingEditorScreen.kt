package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.MeetingWithDetails
import com.example.data.local.MemberEntity
import com.example.util.DateUtils

private val meetingCategories = listOf(
    "Musyawarah Warga",
    "Rapat Rutin",
    "Koordinasi",
    "Evaluasi",
    "Musyawarah Khusus"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeetingEditorScreen(
    existingMeeting: MeetingWithDetails?,
    activeMembers: List<MemberEntity>,
    onBack: () -> Unit,
    onSave: (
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
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(meetingCategories.first()) }
    var dateKey by remember { mutableLongStateOf(DateUtils.todayDateKey()) }
    var startTimeText by remember { mutableStateOf("19:30") }
    var endTimeText by remember { mutableStateOf("21:00") }
    var location by remember { mutableStateOf("") }
    var leaderName by remember { mutableStateOf("") }
    var secretaryName by remember { mutableStateOf("") }
    var agendaNotes by remember { mutableStateOf("") }
    var selectedMemberIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var titleError by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var initializedForId by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(existingMeeting?.meeting?.id) {
        val m = existingMeeting?.meeting
        if (m != null && initializedForId != m.id) {
            initializedForId = m.id
            title = m.title
            category = m.category
            dateKey = m.dateKey
            startTimeText = m.startTimeText
            endTimeText = m.endTimeText
            location = m.location
            leaderName = m.leaderName
            secretaryName = m.secretaryName
            agendaNotes = m.agendaNotes
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (existingMeeting == null) "Catat Musyawarah Baru" else "Edit Catatan Musyawarah"
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("editor_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali")
                    }
                },
                actions = {
                    TextButton(
                        onClick = {
                            if (title.isBlank()) {
                                titleError = true
                            } else {
                                onSave(
                                    existingMeeting?.meeting?.id,
                                    title,
                                    category,
                                    dateKey,
                                    startTimeText,
                                    endTimeText,
                                    location,
                                    leaderName,
                                    secretaryName,
                                    agendaNotes,
                                    selectedMemberIds
                                )
                            }
                        },
                        modifier = Modifier.testTag("editor_top_save_button")
                    ) {
                        Text("Simpan")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        if (it.isNotBlank()) titleError = false
                    },
                    label = { Text("Judul / Topik Musyawarah *") },
                    placeholder = { Text("Misal: Musyawarah Rencana Kerja RW 04") },
                    isError = titleError,
                    supportingText = if (titleError) {
                        { Text("Judul musyawarah wajib diisi") }
                    } else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("meeting_title_input")
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Kategori Musyawarah",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        meetingCategories.forEach { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = { category = cat },
                                label = { Text(cat) }
                            )
                        }
                    }
                }
            }

            item {
                OutlinedCard(
                    onClick = { showDatePicker = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("meeting_date_picker_card"),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                Icons.Rounded.CalendarToday,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text(
                                    text = "Tanggal Musyawarah",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = DateUtils.formatFullIndonesianDate(dateKey),
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                        }
                        Text(
                            text = "Ubah",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = startTimeText,
                        onValueChange = { startTimeText = it },
                        label = { Text("Jam Mulai") },
                        leadingIcon = { Icon(Icons.Rounded.Schedule, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("meeting_start_time_input")
                    )
                    OutlinedTextField(
                        value = endTimeText,
                        onValueChange = { endTimeText = it },
                        label = { Text("Jam Selesai") },
                        leadingIcon = { Icon(Icons.Rounded.Schedule, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("meeting_end_time_input")
                    )
                }
            }

            item {
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = { Text("Lokasi / Tempat") },
                    placeholder = { Text("Balai Warga / Aula / Online") },
                    leadingIcon = { Icon(Icons.Rounded.LocationOn, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("meeting_location_input")
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = leaderName,
                        onValueChange = { leaderName = it },
                        label = { Text("Pimpinan Rapat") },
                        leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("meeting_leader_input")
                    )
                    OutlinedTextField(
                        value = secretaryName,
                        onValueChange = { secretaryName = it },
                        label = { Text("Notulis") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("meeting_secretary_input")
                    )
                }
            }

            item {
                OutlinedTextField(
                    value = agendaNotes,
                    onValueChange = { agendaNotes = it },
                    label = { Text("Agenda & Ringkasan Pembahasan") },
                    placeholder = { Text("Tuliskan latar belakang atau agenda pokok musyawarah...") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("meeting_agenda_input")
                )
            }

            // Quick initial member selection when creating a new meeting
            if (existingMeeting == null && activeMembers.isNotEmpty()) {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Pilih Peserta Hadir Awal (${selectedMemberIds.size}/${activeMembers.size})",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                TextButton(
                                    onClick = {
                                        selectedMemberIds = if (selectedMemberIds.size == activeMembers.size) {
                                            emptySet()
                                        } else {
                                            activeMembers.map { it.id }.toSet()
                                        }
                                    }
                                ) {
                                    Text(
                                        if (selectedMemberIds.size == activeMembers.size) "Kosongkan" else "Pilih Semua"
                                    )
                                }
                            }

                            activeMembers.forEach { member ->
                                val checked = member.id in selectedMemberIds
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            selectedMemberIds = if (checked) {
                                                selectedMemberIds - member.id
                                            } else {
                                                selectedMemberIds + member.id
                                            }
                                        }
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = { isChecked ->
                                            selectedMemberIds = if (isChecked) {
                                                selectedMemberIds + member.id
                                            } else {
                                                selectedMemberIds - member.id
                                            }
                                        }
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text(member.name, style = MaterialTheme.typography.bodyMedium)
                                        if (member.role.isNotBlank()) {
                                            Text(
                                                member.role,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = {
                        if (title.isBlank()) {
                            titleError = true
                        } else {
                            onSave(
                                existingMeeting?.meeting?.id,
                                title,
                                category,
                                dateKey,
                                startTimeText,
                                endTimeText,
                                location,
                                leaderName,
                                secretaryName,
                                agendaNotes,
                                selectedMemberIds
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("save_meeting_button")
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (existingMeeting == null) "Simpan & Lanjut Isi Keputusan" else "Simpan Perubahan"
                    )
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = DateUtils.dateKeyToUtcMillis(dateKey)
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            dateKey = DateUtils.millisToDateKey(millis)
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("Pilih")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Batal")
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}
