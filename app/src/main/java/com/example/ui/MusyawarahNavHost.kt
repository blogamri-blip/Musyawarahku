package com.example.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.local.MeetingWithDetails
import com.example.ui.screens.MeetingDetailScreen
import com.example.ui.screens.MeetingEditorScreen
import com.example.ui.screens.MeetingsScreen
import com.example.ui.screens.MembersScreen
import com.example.ui.screens.PdfActionSheet
import com.example.ui.screens.SyncScreen
import com.example.ui.screens.WhatsAppShareSheet
import com.example.util.GeneratedPdfResult
import com.example.util.WhatsAppShareHelper

private object Routes {
    const val MEETINGS = "meetings"
    const val MEMBERS = "members"
    const val SYNC = "sync"
    const val MEETING_DETAIL = "meeting_detail/{meetingId}"
    const val MEETING_EDITOR = "meeting_editor?meetingId={meetingId}"

    fun meetingDetail(id: Long) = "meeting_detail/$id"
    fun meetingEditor(id: Long? = null) = if (id != null) "meeting_editor?meetingId=$id" else "meeting_editor"
}

private data class TopDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val topDestinations = listOf(
    TopDestination(
        route = Routes.MEETINGS,
        label = "Musyawarah",
        selectedIcon = Icons.Rounded.Description,
        unselectedIcon = Icons.Outlined.Description
    ),
    TopDestination(
        route = Routes.MEMBERS,
        label = "Anggota",
        selectedIcon = Icons.Rounded.Groups,
        unselectedIcon = Icons.Outlined.Groups
    ),
    TopDestination(
        route = Routes.SYNC,
        label = "Sinkron",
        selectedIcon = Icons.Rounded.CloudSync,
        unselectedIcon = Icons.Outlined.CloudSync
    )
)

@Composable
fun MusyawarahAppRoot(viewModel: MusyawarahViewModel) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val filteredMeetings by viewModel.filteredMeetings.collectAsStateWithLifecycle()
    val allMeetings by viewModel.allMeetings.collectAsStateWithLifecycle()
    val filterState by viewModel.filterState.collectAsStateWithLifecycle()
    val filteredMembers by viewModel.filteredMembers.collectAsStateWithLifecycle()
    val allMembers by viewModel.allMembers.collectAsStateWithLifecycle()
    val memberQuery by viewModel.memberQuery.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val syncSettings by viewModel.syncSettings.collectAsStateWithLifecycle()
    val pendingSyncCount by viewModel.pendingSyncCount.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val isGeneratingPdf by viewModel.isGeneratingPdf.collectAsStateWithLifecycle()

    var activePdfResult by remember { mutableStateOf<GeneratedPdfResult?>(null) }
    var activeWhatsAppMeeting by remember { mutableStateOf<MeetingWithDetails?>(null) }

    // Google Drive OAuth IntentSender launcher
    val driveAuthLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        viewModel.handleDriveAuthActivityResult(result.data)
    }

    // SAF CreateDocument launcher to save generated PDF to device Downloads/folder
    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { targetUri ->
        val pdf = activePdfResult ?: return@rememberLauncherForActivityResult
        if (targetUri != null) {
            runCatching {
                context.contentResolver.openOutputStream(targetUri)?.use { out ->
                    pdf.file.inputStream().use { input ->
                        input.copyTo(out)
                    }
                }
            }.onSuccess {
                viewModel.showMessage("PDF berhasil disimpan ke perangkat")
            }.onFailure {
                viewModel.showMessage("Gagal menyimpan file PDF")
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.uiEvents.collect { event ->
            when (event) {
                is UiEvent.ShowMessage -> {
                    snackbarHostState.showSnackbar(event.text)
                }
                is UiEvent.LaunchDriveResolution -> {
                    driveAuthLauncher.launch(
                        IntentSenderRequest.Builder(event.pendingIntent.intentSender).build()
                    )
                }
                is UiEvent.PdfReady -> {
                    if (event.shareToWhatsAppImmediately) {
                        WhatsAppShareHelper.sharePdfToWhatsApp(
                            context = context,
                            pdfUri = event.result.uri,
                            caption = "Laporan Notulen Musyawarah (${event.result.fileName})"
                        )
                    } else {
                        activePdfResult = event.result
                    }
                }
            }
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showTopLevelNav = currentRoute in topDestinations.map { it.route }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (showTopLevelNav && !useNavRail) {
                    NavigationBar(windowInsets = WindowInsets.navigationBars) {
                        topDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(dest.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag("nav_${dest.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showTopLevelNav && useNavRail) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        topDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(dest.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag("rail_${dest.route}")
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = Routes.MEETINGS,
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 840.dp)
                    ) {
                        composable(Routes.MEETINGS) {
                            MeetingsScreen(
                                meetings = filteredMeetings,
                                totalMeetingsCount = allMeetings.size,
                                filterState = filterState,
                                isOnline = isOnline,
                                syncSettings = syncSettings,
                                pendingSyncCount = pendingSyncCount,
                                onSearchQueryChange = viewModel::updateSearchQuery,
                                onSelectQuickFilter = viewModel::selectQuickDateFilter,
                                onCustomDateRangeSelected = viewModel::setCustomDateRange,
                                onClearFilters = viewModel::clearFilters,
                                onOpenSyncScreen = {
                                    navController.navigate(Routes.SYNC) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                onOpenMeetingDetail = { id ->
                                    navController.navigate(Routes.meetingDetail(id))
                                },
                                onCreateMeeting = {
                                    navController.navigate(Routes.meetingEditor(null))
                                },
                                onQuickPdfExport = { details ->
                                    viewModel.generatePdfReport(details, shareToWhatsAppImmediately = false)
                                },
                                onQuickWhatsAppShare = { details ->
                                    activeWhatsAppMeeting = details
                                }
                            )
                        }

                        composable(Routes.MEMBERS) {
                            MembersScreen(
                                members = filteredMembers,
                                totalMembersCount = allMembers.size,
                                searchQuery = memberQuery,
                                onSearchQueryChange = viewModel::updateMemberSearchQuery,
                                onSaveMember = viewModel::saveMember,
                                onDeleteMember = viewModel::deleteMember,
                                onShowMessage = viewModel::showMessage
                            )
                        }

                        composable(Routes.SYNC) {
                            SyncScreen(
                                isOnline = isOnline,
                                isSyncing = isSyncing,
                                syncSettings = syncSettings,
                                pendingSyncCount = pendingSyncCount,
                                meetings = allMeetings,
                                onConnectDrive = viewModel::connectAndSyncGoogleDrive,
                                onDisconnectDrive = viewModel::disconnectDrive,
                                onSyncNow = viewModel::syncNow,
                                onRestoreFromDrive = viewModel::restoreFromDrive,
                                onToggleAutoSync = viewModel::setAutoSyncEnabled,
                                onOpenMeetingDetail = { id ->
                                    navController.navigate(Routes.meetingDetail(id))
                                }
                            )
                        }

                        composable(
                            route = Routes.MEETING_DETAIL,
                            arguments = listOf(navArgument("meetingId") { type = NavType.LongType })
                        ) { entry ->
                            val meetingId = entry.arguments?.getLong("meetingId") ?: 0L
                            val details by remember(meetingId) {
                                viewModel.observeMeeting(meetingId)
                            }.collectAsStateWithLifecycle()

                            MeetingDetailScreen(
                                details = details,
                                allMembers = allMembers,
                                isGeneratingPdf = isGeneratingPdf,
                                onBack = { navController.popBackStack() },
                                onEditMeeting = {
                                    navController.navigate(Routes.meetingEditor(meetingId))
                                },
                                onDeleteMeeting = {
                                    viewModel.deleteMeeting(meetingId) {
                                        navController.popBackStack()
                                    }
                                },
                                onExportPdf = {
                                    details?.let { viewModel.generatePdfReport(it, false) }
                                },
                                onOpenWhatsAppShare = {
                                    details?.let { activeWhatsAppMeeting = it }
                                },
                                onAddDecision = { content, pic, target ->
                                    viewModel.addDecision(meetingId, content, pic, target)
                                },
                                onUpdateDecision = viewModel::updateDecision,
                                onToggleDecision = viewModel::toggleDecision,
                                onDeleteDecision = viewModel::deleteDecision,
                                onAddMembersToAttendance = { memberIds ->
                                    viewModel.addMembersToAttendance(meetingId, memberIds)
                                },
                                onAddGuestAttendance = { name, role, phone, status, note ->
                                    viewModel.addGuestAttendance(meetingId, name, role, phone, status, note)
                                },
                                onUpdateAttendanceStatus = viewModel::updateAttendanceStatus,
                                onMarkAllPresent = { viewModel.markAllPresent(meetingId) },
                                onDeleteAttendance = viewModel::deleteAttendance
                            )
                        }

                        composable(
                            route = Routes.MEETING_EDITOR,
                            arguments = listOf(
                                navArgument("meetingId") {
                                    type = NavType.LongType
                                    defaultValue = -1L
                                }
                            )
                        ) { entry ->
                            val argId = entry.arguments?.getLong("meetingId") ?: -1L
                            val existingId = argId.takeIf { it > 0L }
                            val existingDetails = if (existingId != null) {
                                remember(existingId) { viewModel.observeMeeting(existingId) }
                                    .collectAsStateWithLifecycle().value
                            } else {
                                null
                            }

                            MeetingEditorScreen(
                                existingMeeting = existingDetails,
                                activeMembers = allMembers.filter { it.isActive },
                                onBack = { navController.popBackStack() },
                                onSave = { id, title, cat, dateKey, start, end, loc, leader, sec, agenda, memberIds ->
                                    viewModel.saveMeeting(
                                        existingId = id,
                                        title = title,
                                        category = cat,
                                        dateKey = dateKey,
                                        startTimeText = start,
                                        endTimeText = end,
                                        location = loc,
                                        leaderName = leader,
                                        secretaryName = sec,
                                        agendaNotes = agenda,
                                        selectedMemberIds = memberIds
                                    ) { savedId ->
                                        if (id == null) {
                                            navController.navigate(Routes.meetingDetail(savedId)) {
                                                popUpTo(Routes.MEETINGS)
                                            }
                                        } else {
                                            navController.popBackStack()
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    activePdfResult?.let { pdf ->
        PdfActionSheet(
            pdfResult = pdf,
            onDismiss = { activePdfResult = null },
            onPreviewPdf = {
                val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(pdf.uri, "application/pdf")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                runCatching {
                    context.startActivity(Intent.createChooser(viewIntent, "Buka Laporan PDF"))
                }.onFailure {
                    viewModel.showMessage("Tidak ada aplikasi pembaca PDF yang terpasang.")
                }
            },
            onSaveToDevice = {
                savePdfLauncher.launch(pdf.fileName)
            },
            onSharePdfWhatsApp = {
                WhatsAppShareHelper.sharePdfToWhatsApp(
                    context = context,
                    pdfUri = pdf.uri,
                    caption = "Laporan Notulen Musyawarah (${pdf.fileName})"
                )
            }
        )
    }

    activeWhatsAppMeeting?.let { meetingDetails ->
        WhatsAppShareSheet(
            details = meetingDetails,
            onDismiss = { activeWhatsAppMeeting = null },
            onSendSummaryText = { text ->
                WhatsAppShareHelper.shareTextToWhatsApp(context, text)
            },
            onSendPdfToWhatsApp = {
                activeWhatsAppMeeting = null
                viewModel.generatePdfReport(meetingDetails, shareToWhatsAppImmediately = true)
            },
            onSendDirectToPhone = { phone, text ->
                val ok = WhatsAppShareHelper.sendToPhoneViaWhatsApp(context, phone, text)
                if (!ok) {
                    viewModel.showMessage("Nomor WhatsApp tidak valid")
                }
            },
            onCopyText = { text ->
                WhatsAppShareHelper.copySummaryToClipboard(context, text)
                viewModel.showMessage("Ringkasan notulen disalin ke clipboard")
                activeWhatsAppMeeting = null
            }
        )
    }
}
