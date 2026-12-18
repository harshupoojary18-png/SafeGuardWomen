package com.example.womensafetyapp

import com.example.womensafetyapp.data.local.dao.AlertDao
import com.example.womensafetyapp.data.local.dao.ContactDao
import com.example.womensafetyapp.data.local.dao.LocationDao
import com.example.womensafetyapp.data.local.dao.UserDao
import com.example.womensafetyapp.data.local.entity.AlertEntity
import com.example.womensafetyapp.data.local.entity.ContactEntity
import com.example.womensafetyapp.data.local.entity.LocationEntity
import com.example.womensafetyapp.data.local.entity.UserEntity
import com.example.womensafetyapp.data.repository.SafetyRepository
import com.example.womensafetyapp.util.SessionStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SafetyRepositoryTest {

    @Test
    fun registerLoginAndContactSelectionFlow_worksEndToEnd() = runTest {
        val repo = createRepository()

        val regResult = repo.registerUser(
            fullName = "Priya Nair",
            email = "priya@example.com",
            phone = "+91 98765 43210",
            password = "Safety123"
        )
        assertTrue(regResult.isSuccess)
        val user = regResult.getOrThrow()
        assertEquals(user.id, repo.getCurrentUserId())

        // Duplicate email should fail cleanly
        val dupResult = repo.registerUser("Priya", "PRIYA@example.com", "9876543210", "Safety123")
        assertTrue(dupResult.isFailure)

        // Logout and verify login validation
        repo.logout()
        assertNull(repo.getCurrentUserId())

        assertTrue(repo.loginUser("priya@example.com", "WrongPass1").isFailure)
        val loginSuccess = repo.loginUser("priya@example.com", "Safety123")
        assertTrue(loginSuccess.isSuccess)
        assertNotNull(repo.getCurrentUserId())

        // Add contacts: one selected, one unselected
        val c1 = repo.addContact(user.id, "Mom", "9811111111", "Parent", isSelectedForAlert = true)
        repo.addContact(user.id, "Roommate", "9822222222", "Friend", isSelectedForAlert = false)

        val selected = repo.getSelectedContacts(user.id)
        assertEquals(1, selected.size)
        assertEquals("Mom", selected.first().name)
        assertEquals(c1, selected.first().id)
    }

    private fun createRepository(): SafetyRepository {
        val users = MutableStateFlow<List<UserEntity>>(emptyList())
        val contacts = MutableStateFlow<List<ContactEntity>>(emptyList())
        val alerts = MutableStateFlow<List<AlertEntity>>(emptyList())
        val locations = MutableStateFlow<List<LocationEntity>>(emptyList())

        val userDao = object : UserDao {
            private var nextId = 1L
            override suspend fun insertUser(user: UserEntity): Long {
                val created = user.copy(id = nextId++)
                users.value += created
                return created.id
            }
            override suspend fun updateUser(user: UserEntity) {
                users.value = users.value.map { if (it.id == user.id) user else it }
            }
            override suspend fun getUserByEmail(email: String): UserEntity? =
                users.value.firstOrNull { it.email.equals(email, ignoreCase = true) }
            override suspend fun getUserById(userId: Long): UserEntity? =
                users.value.firstOrNull { it.id == userId }
            override fun observeUserById(userId: Long): Flow<UserEntity?> =
                users.map { list -> list.firstOrNull { it.id == userId } }
            override suspend fun updateDarkMode(userId: Long, enabled: Boolean) {
                users.value = users.value.map {
                    if (it.id == userId) it.copy(darkModeEnabled = enabled) else it
                }
            }
            override suspend fun updateShakeToAlert(userId: Long, enabled: Boolean) {
                users.value = users.value.map {
                    if (it.id == userId) it.copy(shakeToAlertEnabled = enabled) else it
                }
            }
            override suspend fun updateCountdownSeconds(userId: Long, seconds: Int) {
                users.value = users.value.map {
                    if (it.id == userId) it.copy(countdownSeconds = seconds) else it
                }
            }
        }

        val contactDao = object : ContactDao {
            private var nextId = 1L
            override suspend fun insertContact(contact: ContactEntity): Long {
                val created = contact.copy(id = nextId++)
                contacts.value += created
                return created.id
            }
            override suspend fun updateContact(contact: ContactEntity) {
                contacts.value = contacts.value.map { if (it.id == contact.id) contact else it }
            }
            override suspend fun deleteContact(contact: ContactEntity) {
                contacts.value = contacts.value.filterNot { it.id == contact.id }
            }
            override fun observeContactsForUser(userId: Long): Flow<List<ContactEntity>> =
                contacts.map { list -> list.filter { it.userId == userId } }
            override suspend fun getSelectedContacts(userId: Long): List<ContactEntity> =
                contacts.value.filter { it.userId == userId && it.isSelectedForAlert }
            override suspend fun getAllContactsForUser(userId: Long): List<ContactEntity> =
                contacts.value.filter { it.userId == userId }
            override suspend fun setContactSelected(contactId: Long, isSelected: Boolean) {
                contacts.value = contacts.value.map {
                    if (it.id == contactId) it.copy(isSelectedForAlert = isSelected) else it
                }
            }
        }

        val alertDao = object : AlertDao {
            private var nextId = 1L
            override suspend fun insertAlert(alert: AlertEntity): Long {
                val created = alert.copy(id = nextId++)
                alerts.value += created
                return created.id
            }
            override suspend fun updateAlert(alert: AlertEntity) {
                alerts.value = alerts.value.map { if (it.id == alert.id) alert else it }
            }
            override suspend fun deleteAlert(alert: AlertEntity) {
                alerts.value = alerts.value.filterNot { it.id == alert.id }
            }
            override fun observeAlertsForUser(userId: Long): Flow<List<AlertEntity>> =
                alerts.map { list -> list.filter { it.userId == userId } }
            override suspend fun getAlertById(alertId: Long): AlertEntity? =
                alerts.value.firstOrNull { it.id == alertId }
            override suspend fun clearAlertsForUser(userId: Long) {
                alerts.value = alerts.value.filterNot { it.userId == userId }
            }
        }

        val locationDao = object : LocationDao {
            private var nextId = 1L
            override suspend fun insertLocation(location: LocationEntity): Long {
                val created = location.copy(id = nextId++)
                locations.value += created
                return created.id
            }
            override fun observeLatestLocation(userId: Long): Flow<LocationEntity?> =
                locations.map { list -> list.lastOrNull { it.userId == userId } }
            override suspend fun getLatestLocation(userId: Long): LocationEntity? =
                locations.value.lastOrNull { it.userId == userId }
            override fun observeRecentLocations(userId: Long): Flow<List<LocationEntity>> =
                locations.map { list -> list.filter { it.userId == userId } }
            override suspend fun clearLocationsForUser(userId: Long) {
                locations.value = locations.value.filterNot { it.userId == userId }
            }
        }

        val sessionStore = object : SessionStore {
            override var currentUserId: Long? = null
            override var lastDarkMode: Boolean = false
            override fun clearSession() {
                currentUserId = null
            }
        }

        return SafetyRepository(userDao, contactDao, alertDao, locationDao, sessionStore)
    }
}
