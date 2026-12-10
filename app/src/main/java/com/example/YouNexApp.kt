package com.example

import android.app.Application
import android.util.Log
import com.example.data.model.FirebaseRoots
import com.example.data.network.CloudinaryUploader
import com.example.data.network.OtpApiService
import com.example.data.repository.StudentAuthRepository
import com.example.data.repository.StudentDataRepository
import com.example.data.session.SessionStore
import com.example.util.NetworkMonitor
import com.example.util.OfflineNotesManager
import com.example.util.ReminderScheduler
import com.google.firebase.FirebaseApp
import com.google.firebase.database.FirebaseDatabase

class AppContainer(application: Application) {
    val database: FirebaseDatabase = FirebaseDatabase.getInstance(FirebaseRoots.RTDB_URL)
    val sessionStore: SessionStore = SessionStore(application)
    val otpApiService: OtpApiService = OtpApiService()
    val cloudinaryUploader: CloudinaryUploader = CloudinaryUploader(application)
    val authRepository: StudentAuthRepository = StudentAuthRepository(database, sessionStore, otpApiService)
    val dataRepository: StudentDataRepository = StudentDataRepository(database)
    val networkMonitor: NetworkMonitor = NetworkMonitor(application)
    val offlineNotesManager: OfflineNotesManager = OfflineNotesManager(application)
    val reminderScheduler: ReminderScheduler = ReminderScheduler(application)
}

class YouNexApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        runCatching {
            FirebaseApp.initializeApp(this)
            FirebaseDatabase.getInstance(FirebaseRoots.RTDB_URL).setPersistenceEnabled(true)
        }.onFailure { err ->
            Log.w("YouNexApp", "Firebase init note: ${err.message}")
        }
        container = AppContainer(this)
    }
}
