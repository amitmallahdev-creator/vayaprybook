package com.example

import android.app.Application
import androidx.work.Configuration
import com.example.data.backup.BackupAndCsvManager
import com.example.data.datastore.GymPreferencesDataStore
import com.example.data.local.GymBookDatabase
import com.example.data.remote.CloudSyncRepository
import com.example.data.remote.GymCloudAuthRepository
import com.example.data.remote.SyncPushWorker
import com.example.data.repository.GymRepository
import com.example.data.repository.ModuleRepository
import com.example.data.repository.ShopRepository
import com.example.notifications.NotificationHelper
import com.example.notifications.ReminderScheduler
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(application: Application) {
    private val containerScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private fun currentActorEmail(): String =
        runCatching {
            if (FirebaseApp.getApps(applicationContextProvider).isNotEmpty()) {
                Firebase.auth.currentUser?.email.orEmpty().trim().lowercase()
            } else ""
        }.getOrDefault("")

    private val applicationContextProvider = application.applicationContext

    val database: GymBookDatabase by lazy { GymBookDatabase.create(application) }
    val preferences: GymPreferencesDataStore by lazy { GymPreferencesDataStore(application) }

    val repository: GymRepository by lazy {
        GymRepository(
            db = database,
            prefs = preferences,
            currentUserEmailProvider = { currentActorEmail() },
            onLocalMutation = { SyncPushWorker.enqueue(application) }
        )
    }

    val moduleRepository: ModuleRepository by lazy {
        ModuleRepository(
            db = database,
            prefs = preferences,
            currentUserEmailProvider = { currentActorEmail() },
            onLocalMutation = { SyncPushWorker.enqueue(application) }
        )
    }

    val shopRepository: ShopRepository by lazy {
        ShopRepository(
            db = database,
            prefs = preferences,
            currentUserEmailProvider = { currentActorEmail() },
            onLocalMutation = { SyncPushWorker.enqueue(application) }
        )
    }

    val backupManager: BackupAndCsvManager by lazy {
        BackupAndCsvManager(application, database, preferences).apply {
            onLocalMutation = { SyncPushWorker.enqueue(application) }
        }
    }

    val cloudAuthRepo: GymCloudAuthRepository by lazy {
        if (FirebaseApp.getApps(application).isEmpty()) {
            FirebaseApp.initializeApp(application)
        }
        GymCloudAuthRepository(application)
    }

    val cloudSyncRepository: CloudSyncRepository by lazy {
        if (FirebaseApp.getApps(application).isEmpty()) {
            FirebaseApp.initializeApp(application)
        }
        CloudSyncRepository(
            context = application,
            db = database,
            prefs = preferences,
            backupManager = backupManager
        )
    }

    init {
        preferences.onGymSettingsMutated = {
            containerScope.launch {
                runCatching { cloudSyncRepository.pushGymSettingsIfOwner() }
            }
        }
    }
}

class GymBookApp : Application(), Configuration.Provider {
    lateinit var container: AppContainer
        private set

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().build()

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        appScope.launch {
            runCatching {
                container.preferences.ensureDeviceTag()
                val settings = container.preferences.getSnapshot()
                NotificationHelper.ensureChannels(this@GymBookApp, settings)
                ReminderScheduler.rescheduleAll(this@GymBookApp, settings)
            }
        }
    }
}
