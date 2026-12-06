package com.librasconnect.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.librasconnect.data.local.entity.LibrasAlphabetEntryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LibrasAlphabetDao {

    @Query("SELECT * FROM libras_alphabet_entries ORDER BY letter ASC")
    fun observeAll(): Flow<List<LibrasAlphabetEntryEntity>>

    @Query("SELECT * FROM libras_alphabet_entries WHERE is_active = 1 ORDER BY letter ASC")
    fun observeActive(): Flow<List<LibrasAlphabetEntryEntity>>

    @Query("SELECT * FROM libras_alphabet_entries ORDER BY letter ASC")
    suspend fun getAll(): List<LibrasAlphabetEntryEntity>

    @Query("SELECT * FROM libras_alphabet_entries WHERE UPPER(letter) = UPPER(:letter) LIMIT 1")
    suspend fun getByLetter(letter: String): LibrasAlphabetEntryEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnoreAll(entries: List<LibrasAlphabetEntryEntity>): List<Long>

    @Update
    suspend fun update(entry: LibrasAlphabetEntryEntity): Int

    @Query("SELECT image_path FROM libras_alphabet_entries WHERE image_path IS NOT NULL")
    suspend fun getAllImagePaths(): List<String>

    @Query("SELECT video_path FROM libras_alphabet_entries WHERE video_path IS NOT NULL")
    suspend fun getAllVideoPaths(): List<String>
}
