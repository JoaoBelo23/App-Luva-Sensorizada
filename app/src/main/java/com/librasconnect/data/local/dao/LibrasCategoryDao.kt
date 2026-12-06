package com.librasconnect.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.librasconnect.data.local.entity.LibrasCategoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LibrasCategoryDao {

    @Query("SELECT * FROM libras_categories ORDER BY display_order ASC, name ASC")
    fun observeAll(): Flow<List<LibrasCategoryEntity>>

    @Query("SELECT * FROM libras_categories ORDER BY display_order ASC, name ASC")
    suspend fun getAll(): List<LibrasCategoryEntity>

    @Query("SELECT * FROM libras_categories WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): LibrasCategoryEntity?

    @Query("SELECT * FROM libras_categories WHERE LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun getByNameIgnoreCase(name: String): LibrasCategoryEntity?

    @Query("SELECT MAX(display_order) FROM libras_categories")
    suspend fun getMaxDisplayOrder(): Int?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(category: LibrasCategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnoreAll(categories: List<LibrasCategoryEntity>): List<Long>

    @Update
    suspend fun update(category: LibrasCategoryEntity): Int

    @Query("DELETE FROM libras_categories WHERE id = :id")
    suspend fun deleteById(id: Long): Int
}
