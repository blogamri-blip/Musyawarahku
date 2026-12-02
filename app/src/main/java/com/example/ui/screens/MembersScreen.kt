package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.MemberEntity
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.InitialsAvatar
import com.example.ui.components.SyncStatusBadge
import com.example.ui.theme.WhatsAppGreen
import com.example.util.WhatsAppShareHelper

@Composable
fun MembersScreen(
    members: List<MemberEntity>,
    totalMembersCount: Int,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onSaveMember: (MemberEntity) -> Unit,
    onDeleteMember: (MemberEntity) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showOnlyActive by remember { mutableStateOf(false) }
    var editingMember by remember { mutableStateOf<MemberEntity?>(null) }
    var showEditorSheet by remember { mutableStateOf(false) }
    var memberToDelete by remember { mutableStateOf<MemberEntity?>(null) }

    val displayedMembers = remember(members, showOnlyActive) {
        if (showOnlyActive) members.filter { it.isActive } else members
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    editingMember = null
                    showEditorSheet = true
                },
                icon = { Icon(Icons.Rounded.PersonAdd, contentDescription = "Tambah anggota") },
                text = { Text("Tambah Anggota") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("fab_add_member")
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
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Data Anggota",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "$totalMembersCount anggota terdaftar • Tersimpan offline",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("member_search_input"),
                        placeholder = { Text("Cari nama, jabatan, unit, atau nomor HP...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Cari anggota") },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchQueryChange("") }) {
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

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !showOnlyActive,
                            onClick = { showOnlyActive = false },
                            label = { Text("Semua (${members.size})") },
                            modifier = Modifier.testTag("filter_members_all")
                        )
                        FilterChip(
                            selected = showOnlyActive,
                            onClick = { showOnlyActive = true },
                            label = { Text("Aktif (${members.count { it.isActive }})") },
                            modifier = Modifier.testTag("filter_members_active")
                        )
                    }
                }
            }

            if (displayedMembers.isEmpty()) {
                item {
                    EmptyStatePanel(
                        title = if (searchQuery.isNotBlank()) "Anggota tidak ditemukan" else "Belum Ada Data Anggota",
                        subtitle = if (searchQuery.isNotBlank()) {
                            "Coba kata kunci pencarian lain."
                        } else {
                            "Tambahkan daftar anggota musyawarah agar pencatatan daftar hadir menjadi cepat dan rapi."
                        },
                        actionLabel = if (searchQuery.isNotBlank()) "Reset Pencarian" else "Tambah Anggota Pertama",
                        onAction = {
                            if (searchQuery.isNotBlank()) {
                                onSearchQueryChange("")
                            } else {
                                editingMember = null
                                showEditorSheet = true
                            }
                        },
                        showBannerImage = false
                    )
                }
            } else {
                items(displayedMembers, key = { it.id }) { member ->
                    MemberCard(
                        member = member,
                        onEdit = {
                            editingMember = member
                            showEditorSheet = true
                        },
                        onDelete = { memberToDelete = member },
                        onWhatsApp = {
                            val ok = WhatsAppShareHelper.sendToPhoneViaWhatsApp(
                                context = context,
                                phoneRaw = member.phone,
                                text = "Halo ${member.name},"
                            )
                            if (!ok) {
                                onShowMessage("Nomor WhatsApp belum valid untuk ${member.name}")
                            }
                        }
                    )
                }
            }
        }
    }

    if (showEditorSheet) {
        MemberEditorSheet(
            initialMember = editingMember,
            onDismiss = { showEditorSheet = false },
            onSave = { saved ->
                onSaveMember(saved)
                showEditorSheet = false
            }
        )
    }

    memberToDelete?.let { target ->
        ConfirmDeleteDialog(
            title = "Hapus Anggota?",
            message = "Data ${target.name} akan dihapus dari daftar anggota master. Catatan daftar hadir musyawarah terdahulu tetap tersimpan.",
            onConfirm = {
                onDeleteMember(target)
                memberToDelete = null
            },
            onDismiss = { memberToDelete = null }
        )
    }
}

@Composable
private fun MemberCard(
    member: MemberEntity,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onWhatsApp: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("member_card_${member.id}"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            InitialsAvatar(name = member.name, isActive = member.isActive)

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = member.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (!member.isActive) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "Nonaktif",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                val roleUnit = listOf(member.role, member.unit)
                    .filter { it.isNotBlank() }
                    .joinToString(" • ")
                if (roleUnit.isNotBlank()) {
                    Text(
                        text = roleUnit,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (member.phone.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Phone,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = member.phone,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                SyncStatusBadge(syncStatus = member.syncStatus)
            }

            Column(horizontalAlignment = Alignment.End) {
                Row {
                    if (member.phone.isNotBlank()) {
                        IconButton(
                            onClick = onWhatsApp,
                            modifier = Modifier.testTag("member_wa_btn_${member.id}")
                        ) {
                            Icon(
                                Icons.Rounded.Chat,
                                contentDescription = "Hubungi lewat WhatsApp",
                                tint = WhatsAppGreen
                            )
                        }
                    }
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.testTag("member_edit_btn_${member.id}")
                    ) {
                        Icon(
                            Icons.Rounded.Edit,
                            contentDescription = "Edit anggota",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("member_delete_btn_${member.id}")
                    ) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Hapus anggota",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MemberEditorSheet(
    initialMember: MemberEntity?,
    onDismiss: () -> Unit,
    onSave: (MemberEntity) -> Unit
) {
    var name by remember { mutableStateOf(initialMember?.name ?: "") }
    var role by remember { mutableStateOf(initialMember?.role ?: "") }
    var unit by remember { mutableStateOf(initialMember?.unit ?: "") }
    var phone by remember { mutableStateOf(initialMember?.phone ?: "") }
    var email by remember { mutableStateOf(initialMember?.email ?: "") }
    var isActive by remember { mutableStateOf(initialMember?.isActive ?: true) }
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
                text = if (initialMember == null) "Tambah Anggota Musyawarah" else "Ubah Data Anggota",
                style = MaterialTheme.typography.titleLarge
            )

            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    if (it.isNotBlank()) nameError = false
                },
                label = { Text("Nama Lengkap *") },
                isError = nameError,
                supportingText = if (nameError) {
                    { Text("Nama anggota wajib diisi") }
                } else null,
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("member_name_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = role,
                    onValueChange = { role = it },
                    label = { Text("Jabatan / Peran") },
                    placeholder = { Text("Misal: Ketua / Anggota") },
                    leadingIcon = { Icon(Icons.Rounded.Badge, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("member_role_input")
                )

                OutlinedTextField(
                    value = unit,
                    onValueChange = { unit = it },
                    label = { Text("Bidang / Unit") },
                    placeholder = { Text("Misal: RT 04") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("member_unit_input")
                )
            }

            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text("Nomor WhatsApp") },
                placeholder = { Text("0812xxxxxxxx") },
                leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("member_phone_input")
            )

            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Email (Opsional)") },
                leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("member_email_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Status Anggota Aktif", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Muncul sebagai pilihan cepat di daftar hadir",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = isActive,
                    onCheckedChange = { isActive = it },
                    modifier = Modifier.testTag("member_active_switch")
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = {
                    if (name.isBlank()) {
                        nameError = true
                    } else {
                        onSave(
                            (initialMember ?: MemberEntity(name = name, role = role)).copy(
                                name = name,
                                role = role,
                                unit = unit,
                                phone = phone,
                                email = email,
                                isActive = isActive
                            )
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("save_member_button")
            ) {
                Text(if (initialMember == null) "Simpan Anggota" else "Perbarui Anggota")
            }
        }
    }
}
