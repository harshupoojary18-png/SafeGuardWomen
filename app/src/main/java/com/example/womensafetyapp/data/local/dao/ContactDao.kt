package com.example.womensafetyapp.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.womensafetyapp.data.local.entity.ContactEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ContactDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertContact(contact: ContactEntity): Long

    @Update
    suspend fun updateContact(contact: ContactEntity)

    @Delete
    suspend fun deleteContact(contact: ContactEntity)

    @Query("SELECT * FROM trusted_contacts WHERE userId = :userId ORDER BY isSelectedForAlert DESC, name ASC")
    fun observeContactsForUser(userId: Long): Flow<List<ContactEntity>>

    @Query("SELECT * FROM trusted_contacts WHERE userId = :userId AND isSelectedForAlert = 1 ORDER BY name ASC")
    suspend fun getSelectedContacts(userId: Long): List<ContactEntity>

    @Query("SELECT * FROM trusted_contacts WHERE userId = :userId ORDER BY name ASC")
    suspend fun getAllContactsForUser(userId: Long): List<ContactEntity>

    @Query("UPDATE trusted_contacts SET isSelectedForAlert = :isSelected WHERE id = :contactId")
    suspend fun setContactSelected(contactId: Long, isSelected: Boolean)
}
