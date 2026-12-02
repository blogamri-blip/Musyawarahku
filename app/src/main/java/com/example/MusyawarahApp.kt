package com.example

import android.app.Application
import com.example.data.local.AppDatabase
import com.example.data.preferences.SyncPreferences
import com.example.data.repository.MusyawarahRepository
import com.example.data.sync.ConnectivityObserver
import com.example.data.sync.DriveAuthManager
import com.example.data.sync.DriveSyncService
import com.example.data.sync.SyncScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

class AppContainer(application: Application) {
    val database: AppDatabase = AppDatabase.getInstance(application)
    val syncPreferences = SyncPreferences(application)
    val connectivityObserver = ConnectivityObserver(application)
    val driveAuthManager = DriveAuthManager(application)
    val driveSyncService = DriveSyncService()

    val repository = MusyawarahRepository(
        context = application,
        memberDao = database.memberDao(),
        meetingDao = database.meetingDao(),
        syncPreferences = syncPreferences,
        connectivityObserver = connectivityObserver,
        driveAuthManager = driveAuthManager,
        driveSyncService = driveSyncService
    )
}

class MusyawarahApp : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)

        // Automatically schedule/trigger sync whenever connectivity transitions back online
        appScope.launch {
            container.connectivityObserver.isOnline
                .drop(1)
                .distinctUntilChanged()
                .collect { online ->
                    if (online) {
                        val settings = container.syncPreferences.getSnapshot()
                        if (settings.isDriveConnected && settings.autoSyncEnabled) {
                            SyncScheduler.scheduleSyncWhenOnline(this@MusyawarahApp)
                        }
                    }
                }
        }
    }
}
