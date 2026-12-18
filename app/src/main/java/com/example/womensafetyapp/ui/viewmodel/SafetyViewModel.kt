package com.example.womensafetyapp.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.womensafetyapp.data.local.entity.AlertEntity
import com.example.womensafetyapp.data.local.entity.ContactEntity
import com.example.womensafetyapp.data.local.entity.LocationEntity
import com.example.womensafetyapp.data.local.entity.UserEntity
import com.example.womensafetyapp.data.repository.SafetyRepository
import com.example.womensafetyapp.service.LocationHelper
import com.example.womensafetyapp.service.LocationSnapshot
import com.example.womensafetyapp.service.SmsDispatchResult
import com.example.womensafetyapp.service.SmsEmergencyService
import com.example.womensafetyapp.util.ValidationUtils
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface SosState {
    data object Idle : SosState
    data class CountingDown(
        val secondsRemaining: Int,
        val totalSeconds: Int,
        val triggerType: String
    ) : SosState
    data class Dispatching(val triggerType: String) : SosState
    data class ResultDialog(
        val status: String,
        val title: String,
        val message: String,
        val canOpenSmsComposer: Boolean = false,
        val composerPhones: List<String> = emptyList(),
        val composerMessage: String = "",
        val needsSettingsPermission: Boolean = false
    ) : SosState
}

data class FakeCallState(
    val callerName: String = "Mom",
    val callerNumber: String = "+1 555-0199",
    val delaySeconds: Int = 5,
    val countdownToRing: Int? = null,
    val isRinging: Boolean = false,
    val isInCall: Boolean = false,
    val activeCallSeconds: Int = 0,
    val isMuted: Boolean = false,
    val isSpeakerOn: Boolean = false
)

data class AuthUiState(
    val isRegisterMode: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class SafetyViewModel(
    private val repository: SafetyRepository,
    private val locationHelper: LocationHelper,
    private val smsEmergencyService: SmsEmergencyService,
    private val onNotifyAlertStatus: (title: String, message: String) -> Unit = { _, _ -> }
) : ViewModel() {

    private val _currentUserId = MutableStateFlow(repository.getCurrentUserId())
    val currentUserId: StateFlow<Long?> = _currentUserId.asStateFlow()

    private val _darkModeOverride = MutableStateFlow(repository.getLastDarkMode())

    val currentUser: StateFlow<UserEntity?> = _currentUserId
        .flatMapLatest { userId ->
            if (userId == null) flowOf(null) else repository.observeUser(userId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val contacts: StateFlow<List<ContactEntity>> = _currentUserId
        .flatMapLatest { userId ->
            if (userId == null) flowOf(emptyList()) else repository.observeContacts(userId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val alerts: StateFlow<List<AlertEntity>> = _currentUserId
        .flatMapLatest { userId ->
            if (userId == null) flowOf(emptyList()) else repository.observeAlerts(userId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val latestLocation: StateFlow<LocationEntity?> = _currentUserId
        .flatMapLatest { userId ->
            if (userId == null) flowOf(null) else repository.observeLatestLocation(userId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val darkModeEnabled: StateFlow<Boolean> = currentUser
        .flatMapLatest { user ->
            if (user != null) flowOf(user.darkModeEnabled) else _darkModeOverride
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), repository.getLastDarkMode())

    private val _authState = MutableStateFlow(AuthUiState())
    val authState: StateFlow<AuthUiState> = _authState.asStateFlow()

    private val _sosState = MutableStateFlow<SosState>(SosState.Idle)
    val sosState: StateFlow<SosState> = _sosState.asStateFlow()

    private val _fakeCallState = MutableStateFlow(FakeCallState())
    val fakeCallState: StateFlow<FakeCallState> = _fakeCallState.asStateFlow()

    private val _isFetchingLocation = MutableStateFlow(false)
    val isFetchingLocation: StateFlow<Boolean> = _isFetchingLocation.asStateFlow()

    private val _locationStatusMessage = MutableStateFlow<String?>(null)
    val locationStatusMessage: StateFlow<String?> = _locationStatusMessage.asStateFlow()

    private val _uiEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val uiEvents: SharedFlow<String> = _uiEvents.asSharedFlow()

    private var sosCountdownJob: Job? = null
    private var fakeCallJob: Job? = null
    private var activeFakeCallTimerJob: Job? = null

    init {
        viewModelScope.launch {
            _currentUserId.filterNotNull().collect { userId ->
                val user = repository.getUserById(userId)
                if (user == null) {
                    repository.logout()
                    _currentUserId.value = null
                } else {
                    _darkModeOverride.value = user.darkModeEnabled
                }
            }
        }
    }

    // region Authentication
    fun setRegisterMode(isRegister: Boolean) {
        _authState.update { it.copy(isRegisterMode = isRegister, errorMessage = null) }
    }

    fun clearAuthError() {
        _authState.update { it.copy(errorMessage = null) }
    }

    fun login(email: String, password: String) {
        val emailErr = ValidationUtils.validateEmail(email)
        if (emailErr != null) {
            _authState.update { it.copy(errorMessage = emailErr) }
            return
        }
        if (password.isBlank()) {
            _authState.update { it.copy(errorMessage = "Password is required") }
            return
        }

        viewModelScope.launch {
            _authState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = repository.loginUser(email, password)
            result.fold(
                onSuccess = { user ->
                    _darkModeOverride.value = user.darkModeEnabled
                    _currentUserId.value = user.id
                    _authState.update { it.copy(isLoading = false, errorMessage = null) }
                    _uiEvents.tryEmit("Welcome back, ${user.fullName}!")
                },
                onFailure = { error ->
                    _authState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = error.message ?: "Login failed"
                        )
                    }
                }
            )
        }
    }

    fun register(fullName: String, email: String, phone: String, password: String, confirm: String) {
        val error = ValidationUtils.validateName(fullName)
            ?: ValidationUtils.validateEmail(email)
            ?: ValidationUtils.validatePhone(phone)
            ?: ValidationUtils.validatePassword(password)
            ?: ValidationUtils.validateConfirmPassword(password, confirm)

        if (error != null) {
            _authState.update { it.copy(errorMessage = error) }
            return
        }

        viewModelScope.launch {
            _authState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = repository.registerUser(fullName, email, phone, password)
            result.fold(
                onSuccess = { user ->
                    _currentUserId.value = user.id
                    _authState.update { it.copy(isLoading = false, errorMessage = null) }
                    _uiEvents.tryEmit("Account created! Add trusted contacts to enable SOS alerts.")
                },
                onFailure = { err ->
                    _authState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = err.message ?: "Registration failed"
                        )
                    }
                }
            )
        }
    }

    fun logout() {
        cancelSosCountdown(logCancellation = false)
        endFakeCall()
        repository.logout()
        _currentUserId.value = null
        _authState.value = AuthUiState()
    }
    // endregion

    // region Trusted Contacts
    fun saveContact(
        existingContact: ContactEntity? = null,
        name: String,
        phone: String,
        relationship: String,
        isSelectedForAlert: Boolean,
        onValidationError: (String) -> Unit,
        onSuccess: () -> Unit
    ) {
        val userId = _currentUserId.value ?: return
        val error = ValidationUtils.validateName(name) ?: ValidationUtils.validatePhone(phone)
        if (error != null) {
            onValidationError(error)
            return
        }

        viewModelScope.launch {
            if (existingContact == null) {
                repository.addContact(
                    userId = userId,
                    name = name,
                    phoneNumber = phone,
                    relationship = relationship,
                    isSelectedForAlert = isSelectedForAlert
                )
                _uiEvents.tryEmit("Trusted contact \"$name\" added")
            } else {
                repository.updateContact(
                    existingContact.copy(
                        name = name,
                        phoneNumber = phone,
                        relationship = relationship,
                        isSelectedForAlert = isSelectedForAlert
                    )
                )
                _uiEvents.tryEmit("Contact \"$name\" updated")
            }
            onSuccess()
        }
    }

    fun toggleContactSelected(contact: ContactEntity) {
        viewModelScope.launch {
            repository.setContactSelected(contact.id, !contact.isSelectedForAlert)
        }
    }

    fun deleteContact(contact: ContactEntity) {
        viewModelScope.launch {
            repository.deleteContact(contact)
            _uiEvents.tryEmit("Removed ${contact.name} from trusted contacts")
        }
    }
    // endregion

    // region Location Sharing
    fun refreshCurrentLocation(silent: Boolean = false) {
        val userId = _currentUserId.value ?: return
        if (!locationHelper.hasLocationPermission()) {
            _locationStatusMessage.value =
                "Location permission is needed to capture your GPS coordinates."
            if (!silent) {
                _uiEvents.tryEmit("Please grant Location permission to fetch GPS coordinates.")
            }
            return
        }

        viewModelScope.launch {
            _isFetchingLocation.value = true
            _locationStatusMessage.value = "Fetching GPS coordinates..."
            val result = locationHelper.fetchCurrentLocation()
            _isFetchingLocation.value = false
            result.fold(
                onSuccess = { snapshot ->
                    saveSnapshotToRoom(userId, snapshot)
                    _locationStatusMessage.value = "Location updated: ${snapshot.addressSummary}"
                    if (!silent) {
                        _uiEvents.tryEmit("Current location updated")
                    }
                },
                onFailure = { error ->
                    val msg = error.message ?: "Unable to fetch location"
                    _locationStatusMessage.value = msg
                    if (!silent) _uiEvents.tryEmit(msg)
                }
            )
        }
    }

    fun buildLocationShareMessage(): String? {
        val loc = latestLocation.value ?: return null
        val userName = currentUser.value?.fullName ?: "I"
        return buildString {
            append("$userName is sharing live safety location.\n")
            append("Area: ${loc.addressSummary}\n")
            append("Coordinates: ${"%.5f".format(loc.latitude)}, ${"%.5f".format(loc.longitude)}\n")
            append("Map: ${loc.mapsUrl}")
        }
    }

    private suspend fun saveSnapshotToRoom(userId: Long, snapshot: LocationSnapshot): LocationEntity {
        val entity = LocationEntity(
            userId = userId,
            latitude = snapshot.latitude,
            longitude = snapshot.longitude,
            accuracyMeters = snapshot.accuracyMeters,
            addressSummary = snapshot.addressSummary,
            mapsUrl = snapshot.mapsUrl
        )
        val id = repository.saveLocation(entity)
        return entity.copy(id = id)
    }
    // endregion

    // region SOS Countdown & Dispatch
    fun triggerSosCountdown(triggerType: String = "SOS Button") {
        if (_sosState.value is SosState.CountingDown || _sosState.value is SosState.Dispatching) {
            return
        }
        val user = currentUser.value ?: return
        val total = user.countdownSeconds.coerceIn(3, 15)

        sosCountdownJob?.cancel()
        sosCountdownJob = viewModelScope.launch {
            for (remaining in total downTo 1) {
                _sosState.value = SosState.CountingDown(
                    secondsRemaining = remaining,
                    totalSeconds = total,
                    triggerType = triggerType
                )
                delay(1_000L)
            }
            executeSosDispatch(triggerType)
        }
    }

    fun sendSosImmediately() {
        val current = _sosState.value
        val triggerType = if (current is SosState.CountingDown) current.triggerType else "SOS Button"
        sosCountdownJob?.cancel()
        viewModelScope.launch {
            executeSosDispatch(triggerType)
        }
    }

    fun cancelSosCountdown(logCancellation: Boolean = true) {
        val wasCountingDown = _sosState.value as? SosState.CountingDown
        sosCountdownJob?.cancel()
        sosCountdownJob = null
        _sosState.value = SosState.Idle

        if (logCancellation && wasCountingDown != null) {
            val userId = _currentUserId.value ?: return
            viewModelScope.launch {
                val loc = repository.getLatestLocation(userId)
                repository.saveAlert(
                    AlertEntity(
                        userId = userId,
                        triggerType = wasCountingDown.triggerType,
                        recipientNames = "Cancelled before sending",
                        recipientPhones = "",
                        recipientCount = 0,
                        messageBody = "SOS alert cancelled during countdown.",
                        latitude = loc?.latitude,
                        longitude = loc?.longitude,
                        addressText = loc?.addressSummary ?: "Not captured",
                        status = AlertEntity.STATUS_CANCELLED,
                        statusDetail = "Cancelled by user during ${wasCountingDown.totalSeconds}s countdown"
                    )
                )
            }
            _uiEvents.tryEmit("SOS alert cancelled safely")
        }
    }

    fun dismissSosResult() {
        _sosState.value = SosState.Idle
    }

    fun logComposerFallbackAlert(phones: List<String>, message: String) {
        val userId = _currentUserId.value ?: return
        viewModelScope.launch {
            val loc = repository.getLatestLocation(userId)
            val selected = repository.getSelectedContacts(userId)
            repository.saveAlert(
                AlertEntity(
                    userId = userId,
                    triggerType = "SOS Composer Fallback",
                    recipientNames = selected.joinToString(", ") { it.name }.ifEmpty { "Selected Contacts" },
                    recipientPhones = phones.joinToString(", "),
                    recipientCount = phones.size,
                    messageBody = message,
                    latitude = loc?.latitude,
                    longitude = loc?.longitude,
                    addressText = loc?.addressSummary ?: "Location unavailable",
                    status = AlertEntity.STATUS_SMS_COMPOSER,
                    statusDetail = "Opened device SMS app because direct SEND_SMS permission was denied"
                )
            )
            _sosState.value = SosState.Idle
        }
    }

    private suspend fun executeSosDispatch(triggerType: String) {
        val userId = _currentUserId.value ?: run {
            _sosState.value = SosState.Idle
            return
        }
        val user = repository.getUserById(userId) ?: run {
            _sosState.value = SosState.Idle
            return
        }

        _sosState.value = SosState.Dispatching(triggerType)

        val selectedContacts = repository.getSelectedContacts(userId)
        if (selectedContacts.isEmpty()) {
            val loc = repository.getLatestLocation(userId)
            repository.saveAlert(
                AlertEntity(
                    userId = userId,
                    triggerType = triggerType,
                    recipientNames = "None selected",
                    recipientPhones = "",
                    recipientCount = 0,
                    messageBody = user.emergencyMessage,
                    latitude = loc?.latitude,
                    longitude = loc?.longitude,
                    addressText = loc?.addressSummary ?: "Unavailable",
                    status = AlertEntity.STATUS_NO_CONTACTS,
                    statusDetail = "No trusted contacts selected for SOS alerts."
                )
            )
            _sosState.value = SosState.ResultDialog(
                status = AlertEntity.STATUS_NO_CONTACTS,
                title = "No Trusted Contacts Selected",
                message = "Please add at least one trusted contact and mark them as Selected for SOS Alerts in the Contacts tab."
            )
            return
        }

        // Capture fresh GPS location if permission is granted, otherwise use last known stored location
        val freshLocation: LocationEntity? = if (locationHelper.hasLocationPermission()) {
            locationHelper.fetchCurrentLocation().getOrNull()?.let { snap ->
                saveSnapshotToRoom(userId, snap)
            }
        } else {
            null
        } ?: repository.getLatestLocation(userId)

        val smsMessage = buildEmergencySmsBody(user, freshLocation)
        val namesStr = selectedContacts.joinToString(", ") { it.name }
        val phonesList = selectedContacts.map { it.phoneNumber }
        val phonesStr = phonesList.joinToString(", ")

        val smsResult = smsEmergencyService.sendEmergencySms(selectedContacts, smsMessage)

        val (status, detail, resultDialog) = when (smsResult) {
            is SmsDispatchResult.Success -> {
                val msg = "Emergency SMS sent to ${smsResult.sentCount} contact(s): ${smsResult.recipientNames.joinToString(", ")}"
                onNotifyAlertStatus("SOS Alert Sent", msg)
                Triple(
                    AlertEntity.STATUS_SENT,
                    msg,
                    SosState.ResultDialog(
                        status = AlertEntity.STATUS_SENT,
                        title = "Emergency Alert Sent",
                        message = msg + if (freshLocation != null) {
                            "\n\nLocation included:\n${freshLocation.addressSummary}"
                        } else {
                            "\n\nNote: Live GPS unavailable (permission denied or GPS off)."
                        }
                    )
                )
            }
            is SmsDispatchResult.Partial -> {
                val msg = "Sent to ${smsResult.sentCount} contact(s), failed for ${smsResult.failedCount}. ${smsResult.detail}"
                onNotifyAlertStatus("SOS Partially Sent", msg)
                Triple(
                    AlertEntity.STATUS_PARTIAL,
                    msg,
                    SosState.ResultDialog(
                        status = AlertEntity.STATUS_PARTIAL,
                        title = "Partially Sent",
                        message = msg,
                        canOpenSmsComposer = true,
                        composerPhones = phonesList,
                        composerMessage = smsMessage
                    )
                )
            }
            is SmsDispatchResult.PermissionDenied -> {
                val msg = "SMS permission was denied. Grant SMS permission in Settings or open your SMS app with the pre-filled SOS message."
                Triple(
                    AlertEntity.STATUS_PERMISSION_DENIED,
                    msg,
                    SosState.ResultDialog(
                        status = AlertEntity.STATUS_PERMISSION_DENIED,
                        title = "SMS Permission Needed",
                        message = msg,
                        canOpenSmsComposer = true,
                        composerPhones = phonesList,
                        composerMessage = smsMessage,
                        needsSettingsPermission = true
                    )
                )
            }
            is SmsDispatchResult.Failed -> {
                val msg = "Could not send automatic SMS: ${smsResult.reason}. You can still send via your default SMS app or call emergency services."
                Triple(
                    AlertEntity.STATUS_FAILED,
                    smsResult.reason,
                    SosState.ResultDialog(
                        status = AlertEntity.STATUS_FAILED,
                        title = "SMS Delivery Failed",
                        message = msg,
                        canOpenSmsComposer = true,
                        composerPhones = phonesList,
                        composerMessage = smsMessage
                    )
                )
            }
            SmsDispatchResult.NoContacts -> {
                Triple(
                    AlertEntity.STATUS_NO_CONTACTS,
                    "No trusted contacts selected.",
                    SosState.ResultDialog(
                        status = AlertEntity.STATUS_NO_CONTACTS,
                        title = "No Trusted Contacts",
                        message = "Add and select at least one trusted contact first."
                    )
                )
            }
        }

        repository.saveAlert(
            AlertEntity(
                userId = userId,
                triggerType = triggerType,
                recipientNames = namesStr,
                recipientPhones = phonesStr,
                recipientCount = selectedContacts.size,
                messageBody = smsMessage,
                latitude = freshLocation?.latitude,
                longitude = freshLocation?.longitude,
                addressText = freshLocation?.addressSummary ?: "Location unavailable",
                status = status,
                statusDetail = detail
            )
        )

        _sosState.value = resultDialog
    }

    private fun buildEmergencySmsBody(user: UserEntity, location: LocationEntity?): String {
        return buildString {
            append("[SOS ALERT from ${user.fullName}] ")
            append(user.emergencyMessage.trim())
            if (user.bloodGroup.isNotBlank()) {
                append(" Blood Group: ${user.bloodGroup.trim()}.")
            }
            if (location != null) {
                append(" My location (${location.addressSummary}): ${location.mapsUrl}")
            }
        }
    }
    // endregion

    // region Alert History
    fun deleteAlert(alert: AlertEntity) {
        viewModelScope.launch {
            repository.deleteAlert(alert)
            _uiEvents.tryEmit("Alert record deleted")
        }
    }

    fun clearAllAlerts() {
        val userId = _currentUserId.value ?: return
        viewModelScope.launch {
            repository.clearAlertHistory(userId)
            _uiEvents.tryEmit("Alert history cleared")
        }
    }
    // endregion

    // region Profile & Safety Preferences
    fun toggleDarkMode() {
        val userId = _currentUserId.value
        val next = !darkModeEnabled.value
        _darkModeOverride.value = next
        if (userId != null) {
            viewModelScope.launch {
                repository.setDarkMode(userId, next)
            }
        }
    }

    fun setShakeToAlert(enabled: Boolean) {
        val userId = _currentUserId.value ?: return
        viewModelScope.launch {
            repository.setShakeToAlert(userId, enabled)
            _uiEvents.tryEmit(
                if (enabled) "Shake-to-Alert enabled" else "Shake-to-Alert disabled"
            )
        }
    }

    fun updateCountdownSeconds(seconds: Int) {
        val userId = _currentUserId.value ?: return
        viewModelScope.launch {
            repository.setCountdownSeconds(userId, seconds.coerceIn(3, 15))
            _uiEvents.tryEmit("SOS countdown set to ${seconds}s")
        }
    }

    fun updateProfileDetails(
        fullName: String,
        phone: String,
        emergencyMessage: String,
        bloodGroup: String,
        medicalNotes: String,
        emergencyCallNumber: String,
        onError: (String) -> Unit,
        onSuccess: () -> Unit
    ) {
        val user = currentUser.value ?: return
        val error = ValidationUtils.validateName(fullName)
            ?: ValidationUtils.validatePhone(phone)
            ?: ValidationUtils.validateEmergencyMessage(emergencyMessage)
            ?: if (emergencyCallNumber.filter { it.isDigit() || it == '+' }.length < 3) {
                "Enter a valid emergency helpline number (at least 3 digits)"
            } else null

        if (error != null) {
            onError(error)
            return
        }

        viewModelScope.launch {
            repository.updateUserProfile(
                user.copy(
                    fullName = fullName.trim(),
                    phone = ValidationUtils.normalizePhoneNumber(phone),
                    emergencyMessage = emergencyMessage.trim(),
                    bloodGroup = bloodGroup.trim(),
                    medicalNotes = medicalNotes.trim(),
                    emergencyCallNumber = emergencyCallNumber.trim()
                )
            )
            _uiEvents.tryEmit("Safety profile saved")
            onSuccess()
        }
    }
    // endregion

    // region Fake Call
    fun updateFakeCallConfig(callerName: String, callerNumber: String, delaySeconds: Int) {
        _fakeCallState.update {
            it.copy(
                callerName = callerName.ifBlank { "Mom" },
                callerNumber = callerNumber.ifBlank { "+1 555-0199" },
                delaySeconds = delaySeconds
            )
        }
    }

    fun scheduleFakeCall(onTriggerFakeCallScreen: () -> Unit) {
        fakeCallJob?.cancel()
        val delaySecs = _fakeCallState.value.delaySeconds
        if (delaySecs <= 0) {
            startFakeCallRinging()
            onTriggerFakeCallScreen()
            return
        }

        fakeCallJob = viewModelScope.launch {
            for (remaining in delaySecs downTo 1) {
                _fakeCallState.update { it.copy(countdownToRing = remaining) }
                delay(1_000L)
            }
            _fakeCallState.update { it.copy(countdownToRing = null) }
            startFakeCallRinging()
            onTriggerFakeCallScreen()
        }
    }

    fun cancelScheduledFakeCall() {
        fakeCallJob?.cancel()
        fakeCallJob = null
        _fakeCallState.update { it.copy(countdownToRing = null) }
        _uiEvents.tryEmit("Scheduled fake call cancelled")
    }

    fun startFakeCallRinging() {
        activeFakeCallTimerJob?.cancel()
        _fakeCallState.update {
            it.copy(
                countdownToRing = null,
                isRinging = true,
                isInCall = false,
                activeCallSeconds = 0,
                isMuted = false,
                isSpeakerOn = false
            )
        }
    }

    fun answerFakeCall() {
        _fakeCallState.update {
            it.copy(isRinging = false, isInCall = true, activeCallSeconds = 0)
        }
        activeFakeCallTimerJob?.cancel()
        activeFakeCallTimerJob = viewModelScope.launch {
            while (true) {
                delay(1_000L)
                _fakeCallState.update { it.copy(activeCallSeconds = it.activeCallSeconds + 1) }
            }
        }
    }

    fun toggleFakeCallMute() {
        _fakeCallState.update { it.copy(isMuted = !it.isMuted) }
    }

    fun toggleFakeCallSpeaker() {
        _fakeCallState.update { it.copy(isSpeakerOn = !it.isSpeakerOn) }
    }

    fun endFakeCall() {
        fakeCallJob?.cancel()
        activeFakeCallTimerJob?.cancel()
        _fakeCallState.update {
            it.copy(
                countdownToRing = null,
                isRinging = false,
                isInCall = false,
                activeCallSeconds = 0,
                isMuted = false,
                isSpeakerOn = false
            )
        }
    }
    // endregion

    class Factory(
        private val repository: SafetyRepository,
        private val locationHelper: LocationHelper,
        private val smsEmergencyService: SmsEmergencyService,
        private val onNotifyAlertStatus: (title: String, message: String) -> Unit
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(SafetyViewModel::class.java)) {
                return SafetyViewModel(
                    repository = repository,
                    locationHelper = locationHelper,
                    smsEmergencyService = smsEmergencyService,
                    onNotifyAlertStatus = onNotifyAlertStatus
                ) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
