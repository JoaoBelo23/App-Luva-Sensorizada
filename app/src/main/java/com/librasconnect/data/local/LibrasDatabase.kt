package com.librasconnect.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.librasconnect.data.local.dao.LibrasAlphabetDao
import com.librasconnect.data.local.dao.LibrasCategoryDao
import com.librasconnect.data.local.dao.LibrasVideoDao
import com.librasconnect.data.local.entity.LibrasAlphabetEntryEntity
import com.librasconnect.data.local.entity.LibrasCategoryEntity
import com.librasconnect.data.local.entity.LibrasVideoAliasEntity
import com.librasconnect.data.local.entity.LibrasVideoEntity
import com.librasconnect.domain.model.LibrasAlphabetEntry
import com.librasconnect.domain.model.LibrasCategory

@Database(
    entities = [
        LibrasCategoryEntity::class,
        LibrasVideoEntity::class,
        LibrasVideoAliasEntity::class,
        LibrasAlphabetEntryEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class LibrasDatabase : RoomDatabase() {

    abstract fun categoryDao(): LibrasCategoryDao
    abstract fun videoDao(): LibrasVideoDao
    abstract fun alphabetDao(): LibrasAlphabetDao

    companion object {
        const val DATABASE_NAME = "libras_connect.db"

        fun create(context: Context): LibrasDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                LibrasDatabase::class.java,
                DATABASE_NAME
            ).build()
    }
}

/**
 * Inicializador idempotente das 7 categorias medicas iniciais e das 26 letras do alfabeto (A-Z).
 * Utiliza OnConflictStrategy.IGNORE sobre chaves unicas para nunca sobrescrever nem duplicar registros.
 */
object LibrasDatabaseSeeder {

    suspend fun seedCategoriesIfNeeded(
        categoryDao: LibrasCategoryDao
    ) {
        val defaultCategories = LibrasCategory.INITIAL_MEDICAL_CATEGORIES.mapIndexed { index, (name, desc) ->
            LibrasCategoryEntity(
                name = name,
                description = desc,
                displayOrder = index + 1
            )
        }
        categoryDao.insertIgnoreAll(defaultCategories)
    }

    suspend fun seedAlphabetIfNeeded(
        alphabetDao: LibrasAlphabetDao,
        clock: () -> Long = System::currentTimeMillis
    ) {
        val now = clock()
        val defaultLetters = LibrasAlphabetEntry.ALPHABET_LETTERS.map { letter ->
            LibrasAlphabetEntryEntity(
                letter = letter,
                imagePath = null,
                videoPath = null,
                description = null,
                isActive = true,
                createdAt = now,
                updatedAt = now
            )
        }
        alphabetDao.insertIgnoreAll(defaultLetters)
    }
}
