package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.AttendanceStatus
import com.example.data.local.DecisionPointEntity
import com.example.data.local.MeetingWithDetails
import com.example.data.local.MemberEntity
import com.example.ui.components.InitialsAvatar
import com.example.ui.theme.WhatsAppGreen
import com.example.util.GeneratedPdfResult
import com.example.util.WhatsAppShareHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DecisionEditorSheet(
    initialDecision: DecisionPointEntity?,
    onDismiss: () -> Unit,
    onSave: (content: String, picName: String, targetDateText: String) -> Unit
) {
    var content by remember { mutableStateOf(initialDecision?.content ?: "") }
    var picName by remember { mutableStateOf(initialDecision?.picName ?: "") }
    var targetDate by remember { mutableStateOf(initialDecision?.targetDateText ?: "") }
    var contentError by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (initialDecision == null) "Tambah Poin Keputusan" else "Ubah Poin Keputusan",
                style = MaterialTheme.typography.titleLarge
            )

            OutlinedTextField(
                value = content,
                onValueChange = {
                    content = it
                    if (it.isNotBlank()) contentError = false
                },
                label = { Text("Isi Keputusan / Kesepakatan *") },
                placeholder = { Text("Misal: Kerja bakti lingkungan dilaksanakan Minggu pukul 07.00") },
                isError = contentError,
                supportingText = if (contentError) {
                    { Text("Isi keputusan wajib diisi") }
                } else null,
                minLines = 3,
                maxLines = 5,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("decision_content_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = picName,
                    onValueChange = { picName = it },
                    label = { Text("Penanggung Jawab") },
                    placeholder = { Text("PIC") },
                    leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("decision_pic_input")
                )
                OutlinedTextField(
                    value = targetDate,
                    onValueChange = { targetDate = it },
                    label = { Text("Target / Tenggat") },
                    placeholder = { Text("Misal: 10 Des") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("decision_target_input")
                )
            }

            Button(
                onClick = {
                    if (content.isBlank()) {
                        contentError = true
                    } else {
                        onSave(content, picName, targetDate)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("save_decision_button")
            ) {
                Text(if (initialDecision == null) "Simpan Keputusan" else "Perbarui Keputusan")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemberPickerSheet(
    members: List<MemberEntity>,
    alreadyAddedMemberIds: Set<Long>,
    onDismiss: () -> Unit,
    onConfirmSelection: (Set<Long>) -> Unit
) {
    val availableMembers = remember(members, alreadyAddedMemberIds) {
        members.filter { it.id !in alreadyAddedMemberIds }
    }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Pilih dari Data Anggota",
                    style = MaterialTheme.typography.titleLarge
                )
                if (availableMembers.isNotEmpty()) {
                    TextButton(
                        onClick = {
                            selectedIds = if (selectedIds.size == availableMembers.size) {
                                emptySet()
                            } else {
                                availableMembers.map { it.id }.toSet()
                            }
                        }
                    ) {
                        Text(
                            if (selectedIds.size == availableMembers.size) "Batal Semua" else "Pilih Semua"
                        )
                    }
                }
            }

            if (availableMembers.isEmpty()) {
                Text(
                    text = if (members.isEmpty()) {
                        "Belum ada data anggota master. Tambahkan di tab Anggota atau gunakan Tambah Tamu."
                    } else {
                        "Semua anggota terdaftar sudah masuk ke daftar hadir musyawarah ini."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(availableMembers, key = { it.id }) { member ->
                        val checked = member.id in selectedIds
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = if (checked) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedIds = if (checked) {
                                        selectedIds - member.id
                                    } else {
                                        selectedIds + member.id
                                    }
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { isChecked ->
                                        selectedIds = if (isChecked) {
                                            selectedIds + member.id
                                        } else {
                                            selectedIds - member.id
                                        }
                                    }
                                )
                                Spacer(Modifier.width(8.dp))
                                InitialsAvatar(name = member.name, modifier = Modifier.size(36.dp))
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(member.name, style = MaterialTheme.typography.titleSmall)
                                    val roleUnit = listOf(member.role, member.unit)
                                        .filter { it.isNotBlank() }
                                        .joinToString(" • ")
                                    if (roleUnit.isNotBlank()) {
                                        Text(
                                            roleUnit,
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

            Button(
                onClick = { onConfirmSelection(selectedIds) },
                enabled = selectedIds.isNotEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("confirm_pick_members_button")
            ) {
                Text("Tambahkan (${selectedIds.size} Peserta)")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuestAttendanceSheet(
    onDismiss: () -> Unit,
    onSave: (name: String, role: String, phone: String, status: AttendanceStatus, note: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var role by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var status by remember { mutableStateOf(AttendanceStatus.HADIR) }
    var nameError by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Tambah Peserta Tamu / Non-Anggota",
                style = MaterialTheme.typography.titleLarge
            )

            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    if (it.isNotBlank()) nameError = false
                },
                label = { Text("Nama Peserta *") },
                isError = nameError,
                supportingText = if (nameError) {
                    { Text("Nama peserta wajib diisi") }
                } else null,
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("guest_name_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = role,
                    onValueChange = { role = it },
                    label = { Text("Peran / Asal") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("No. WhatsApp") },
                    leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AttendanceStatus.entries.forEach { st ->
                    FilterChip(
                        selected = status == st,
                        onClick = { status = st },
                        label = { Text(st.label) }
                    )
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Keterangan (Opsional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    if (name.isBlank()) {
                        nameError = true
                    } else {
                        onSave(name, role, phone, status, note)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("save_guest_button")
            ) {
                Text("Tambahkan ke Daftar Hadir")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfActionSheet(
    pdfResult: GeneratedPdfResult,
    onDismiss: () -> Unit,
    onPreviewPdf: () -> Unit,
    onSaveToDevice: () -> Unit,
    onSharePdfWhatsApp: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    Icons.Rounded.PictureAsPdf,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text("Laporan PDF Siap", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = pdfResult.fileName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Button(
                onClick = onPreviewPdf,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("pdf_preview_button")
            ) {
                Icon(Icons.Rounded.OpenInNew, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Buka / Pratinjau PDF")
            }

            OutlinedButton(
                onClick = onSaveToDevice,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("pdf_save_device_button")
            ) {
                Icon(Icons.Rounded.Download, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Simpan ke Penyimpanan Perangkat")
            }

            Button(
                onClick = onSharePdfWhatsApp,
                colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("pdf_share_whatsapp_button")
            ) {
                Icon(Icons.Rounded.Send, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Kirim File PDF ke WhatsApp")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WhatsAppShareSheet(
    details: MeetingWithDetails,
    onDismiss: () -> Unit,
    onSendSummaryText: (String) -> Unit,
    onSendPdfToWhatsApp: () -> Unit,
    onSendDirectToPhone: (phone: String, text: String) -> Unit,
    onCopyText: (String) -> Unit
) {
    val summaryText = remember(details) { WhatsAppShareHelper.buildFormattedSummary(details) }
    val contactsWithPhone = remember(details.attendances) {
        details.attendances.filter {
            WhatsAppShareHelper.normalizeIndonesianPhone(it.participantPhone) != null
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Kirim Hasil Catatan ke WhatsApp", style = MaterialTheme.typography.titleLarge)

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Text(
                    text = summaryText,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 150.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp)
                )
            }

            Button(
                onClick = { onSendSummaryText(summaryText) },
                colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("wa_send_text_button")
            ) {
                Icon(Icons.Rounded.Chat, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Kirim Ringkasan Teks ke WhatsApp")
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onSendPdfToWhatsApp,
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .testTag("wa_send_pdf_button"),
                    contentPadding = PaddingValues(horizontal = 8.dp)
                ) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Kirim PDF", style = MaterialTheme.typography.labelLarge)
                }

                OutlinedButton(
                    onClick = { onCopyText(summaryText) },
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .testTag("wa_copy_text_button"),
                    contentPadding = PaddingValues(horizontal = 8.dp)
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Salin Teks", style = MaterialTheme.typography.labelLarge)
                }
            }

            if (contactsWithPhone.isNotEmpty()) {
                Text(
                    text = "Kirim Langsung ke Peserta (${contactsWithPhone.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    contactsWithPhone.forEach { att ->
                        OutlinedButton(
                            onClick = { onSendDirectToPhone(att.participantPhone, summaryText) }
                        ) {
                            Icon(
                                Icons.Rounded.Chat,
                                contentDescription = null,
                                tint = WhatsAppGreen,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(att.participantName)
                        }
                    }
                }
            }
        }
    }
}
