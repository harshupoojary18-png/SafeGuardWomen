package com.example.womensafetyapp

import android.app.Application
import com.example.womensafetyapp.data.local.SafetyDatabase
import com.example.womensafetyapp.data.repository.SafetyRepository
import com.example.womensafetyapp.service.LocationHelper
import com.example.womensafetyapp.service.SafetyNotificationHelper
import com.example.womensafetyapp.service.SmsEmergencyService
import com.example.womensafetyapp.util.SessionManager

class AppContainer(application: Application) {
    val database: SafetyDatabase by lazy { SafetyDatabase.getInstance(application) }
    val sessionManager: SessionManager by lazy { SessionManager(application) }
    val repository: SafetyRepository by lazy {
        SafetyRepository(
            userDao = database.userDao(),
            contactDao = database.contactDao(),
            alertDao = database.alertDao(),
            locationDao = database.locationDao(),
            sessionManager = sessionManager
        )
    }
    val locationHelper: LocationHelper by lazy { LocationHelper(application) }
    val smsEmergencyService: SmsEmergencyService by lazy { SmsEmergencyService(application) }
}

class WomenSafetyApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        SafetyNotificationHelper.ensureChannel(this)
    }
}
