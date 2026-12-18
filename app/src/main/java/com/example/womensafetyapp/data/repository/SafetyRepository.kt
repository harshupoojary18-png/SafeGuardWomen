package com.example.womensafetyapp.data.repository

import com.example.womensafetyapp.data.local.dao.AlertDao
import com.example.womensafetyapp.data.local.dao.ContactDao
import com.example.womensafetyapp.data.local.dao.LocationDao
import com.example.womensafetyapp.data.local.dao.UserDao
import com.example.womensafetyapp.data.local.entity.AlertEntity
import com.example.womensafetyapp.data.local.entity.ContactEntity
import com.example.womensafetyapp.data.local.entity.LocationEntity
import com.example.womensafetyapp.data.local.entity.UserEntity
import com.example.womensafetyapp.util.PasswordHasher
import com.example.womensafetyapp.util.SessionStore
import com.example.womensafetyapp.util.ValidationUtils
import kotlinx.coroutines.flow.Flow

class SafetyRepository(
    private val userDao: UserDao,
    private val contactDao: ContactDao,
    private val alertDao: AlertDao,
    private val locationDao: LocationDao,
    private val sessionManager: SessionStore
) {

    fun getCurrentUserId(): Long? = sessionManager.currentUserId

    fun getLastDarkMode(): Boolean = sessionManager.lastDarkMode

    fun observeUser(userId: Long): Flow<UserEntity?> = userDao.observeUserById(userId)

    suspend fun getUserById(userId: Long): UserEntity? = userDao.getUserById(userId)

    fun observeContacts(userId: Long): Flow<List<ContactEntity>> =
        contactDao.observeContactsForUser(userId)

    suspend fun getSelectedContacts(userId: Long): List<ContactEntity> =
        contactDao.getSelectedContacts(userId)

    fun observeAlerts(userId: Long): Flow<List<AlertEntity>> =
        alertDao.observeAlertsForUser(userId)

    fun observeLatestLocation(userId: Long): Flow<LocationEntity?> =
        locationDao.observeLatestLocation(userId)

    suspend fun getLatestLocation(userId: Long): LocationEntity? =
        locationDao.getLatestLocation(userId)

    suspend fun registerUser(
        fullName: String,
        email: String,
        phone: String,
        password: String
    ): Result<UserEntity> {
        val cleanEmail = email.trim().lowercase()
        val existing = userDao.getUserByEmail(cleanEmail)
        if (existing != null) {
            return Result.failure(IllegalArgumentException("An account with this email already exists"))
        }
        val hashed = PasswordHasher.hashPassword(password)
        val newUser = UserEntity(
            fullName = fullName.trim(),
            email = cleanEmail,
            phone = ValidationUtils.normalizePhoneNumber(phone),
            passwordHash = hashed.hash,
            passwordSalt = hashed.salt,
            darkModeEnabled = sessionManager.lastDarkMode
        )
        val id = userDao.insertUser(newUser)
        val savedUser = newUser.copy(id = id)
        sessionManager.currentUserId = id
        return Result.success(savedUser)
    }

    suspend fun loginUser(email: String, password: String): Result<UserEntity> {
        val user = userDao.getUserByEmail(email.trim().lowercase())
            ?: return Result.failure(IllegalArgumentException("No account found with that email"))
        val valid = PasswordHasher.verifyPassword(
            password = password,
            expectedHash = user.passwordHash,
            saltHex = user.passwordSalt
        )
        if (!valid) {
            return Result.failure(IllegalArgumentException("Incorrect password. Please try again."))
        }
        sessionManager.currentUserId = user.id
        sessionManager.lastDarkMode = user.darkModeEnabled
        return Result.success(user)
    }

    fun logout() {
        sessionManager.clearSession()
    }

    suspend fun updateUserProfile(user: UserEntity) {
        userDao.updateUser(user)
        sessionManager.lastDarkMode = user.darkModeEnabled
    }

    suspend fun setDarkMode(userId: Long, enabled: Boolean) {
        userDao.updateDarkMode(userId, enabled)
        sessionManager.lastDarkMode = enabled
    }

    suspend fun setShakeToAlert(userId: Long, enabled: Boolean) {
        userDao.updateShakeToAlert(userId, enabled)
    }

    suspend fun setCountdownSeconds(userId: Long, seconds: Int) {
        userDao.updateCountdownSeconds(userId, seconds)
    }

    suspend fun addContact(
        userId: Long,
        name: String,
        phoneNumber: String,
        relationship: String,
        isSelectedForAlert: Boolean
    ): Long {
        val contact = ContactEntity(
            userId = userId,
            name = name.trim(),
            phoneNumber = ValidationUtils.normalizePhoneNumber(phoneNumber),
            relationship = relationship.trim().ifEmpty { "Trusted Contact" },
            isSelectedForAlert = isSelectedForAlert
        )
        return contactDao.insertContact(contact)
    }

    suspend fun updateContact(contact: ContactEntity) {
        contactDao.updateContact(
            contact.copy(
                name = contact.name.trim(),
                phoneNumber = ValidationUtils.normalizePhoneNumber(contact.phoneNumber),
                relationship = contact.relationship.trim().ifEmpty { "Trusted Contact" }
            )
        )
    }

    suspend fun deleteContact(contact: ContactEntity) {
        contactDao.deleteContact(contact)
    }

    suspend fun setContactSelected(contactId: Long, selected: Boolean) {
        contactDao.setContactSelected(contactId, selected)
    }

    suspend fun saveLocation(location: LocationEntity): Long =
        locationDao.insertLocation(location)

    suspend fun saveAlert(alert: AlertEntity): Long =
        alertDao.insertAlert(alert)

    suspend fun deleteAlert(alert: AlertEntity) =
        alertDao.deleteAlert(alert)

    suspend fun clearAlertHistory(userId: Long) =
        alertDao.clearAlertsForUser(userId)
}
