package com.example.womensafetyapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.womensafetyapp.service.SafetyNotificationHelper
import com.example.womensafetyapp.ui.navigation.WomenSafetyApp
import com.example.womensafetyapp.ui.viewmodel.SafetyViewModel

class MainActivity : ComponentActivity() {

    private val safetyViewModel: SafetyViewModel by viewModels {
        val app = application as WomenSafetyApplication
        SafetyViewModel.Factory(
            repository = app.container.repository,
            locationHelper = app.container.locationHelper,
            smsEmergencyService = app.container.smsEmergencyService,
            onNotifyAlertStatus = { title, message ->
                SafetyNotificationHelper.showAlertStatusNotification(
                    context = applicationContext,
                    title = title,
                    message = message
                )
            }
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as WomenSafetyApplication
        setContent {
            WomenSafetyApp(
                viewModel = safetyViewModel,
                smsEmergencyService = app.container.smsEmergencyService
            )
        }
    }
}
