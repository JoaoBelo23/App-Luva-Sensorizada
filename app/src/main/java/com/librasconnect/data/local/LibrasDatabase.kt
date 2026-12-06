package com.librasconnect.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.execSQL
import com.librasconnect.data.local.dao.CommunicationHistoryDao
import com.librasconnect.data.local.dao.LibrasAlphabetDao
import com.librasconnect.data.local.dao.LibrasCategoryDao
import com.librasconnect.data.local.dao.LibrasSignDao
import com.librasconnect.data.local.entity.CommunicationHistoryEntity
import com.librasconnect.data.local.entity.LibrasAlphabetEntryEntity
import com.librasconnect.data.local.entity.LibrasCategoryEntity
import com.librasconnect.data.local.entity.LibrasSignAliasEntity
import com.librasconnect.data.local.entity.LibrasSignEntity
import com.librasconnect.data.local.entity.LibrasVideoEntity
import com.librasconnect.domain.catalog.ExpressionNormalizer
import com.librasconnect.domain.model.LibrasAlphabetEntry
import com.librasconnect.domain.model.LibrasCategory

@Database(
    entities = [
        LibrasCategoryEntity::class,
        LibrasSignEntity::class,
        LibrasSignAliasEntity::class,
        LibrasVideoEntity::class,
        LibrasAlphabetEntryEntity::class,
        CommunicationHistoryEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class LibrasDatabase : RoomDatabase() {

    abstract fun categoryDao(): LibrasCategoryDao
    abstract fun signDao(): LibrasSignDao
    abstract fun alphabetDao(): LibrasAlphabetDao
    abstract fun historyDao(): CommunicationHistoryDao

    companion object {
        const val DATABASE_NAME = "libras_connect.db"

        /**
         * Evolucao Room v1 -> v2:
         * Separa Conceito/Sinal (libras_signs), Expressoes (libras_sign_aliases)
         * e Gravacoes/Variantes (libras_videos), preservando integralmente os dados v1.
         */
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                executeMigration1To2(SupportDbRunner(db))
            }

            override fun migrate(connection: SQLiteConnection) {
                executeMigration1To2(SqliteConnectionRunner(connection))
            }
        }

        /**
         * Evolucao Room v2 -> v3:
         * Adiciona tabela local communication_history com expiracao automatica de 24 horas.
         */
        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                executeMigration2To3(db::execSQL)
            }

            override fun migrate(connection: SQLiteConnection) {
                executeMigration2To3(connection::execSQL)
            }
        }

        fun create(context: Context): LibrasDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                LibrasDatabase::class.java,
                DATABASE_NAME
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()
    }
}

private fun executeMigration2To3(exec: (String) -> Unit) {
    exec(
        """
        CREATE TABLE IF NOT EXISTS `communication_history` (
            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `recognized_text` TEXT NOT NULL,
            `matched_sign_id` INTEGER,
            `matched_sign_title` TEXT,
            `video_relative_path` TEXT,
            `video_id` INTEGER,
            `created_at` INTEGER NOT NULL,
            `expires_at` INTEGER NOT NULL,
            FOREIGN KEY(`matched_sign_id`) REFERENCES `libras_signs`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
        )
        """.trimIndent()
    )
    exec(
        "CREATE INDEX IF NOT EXISTS `index_communication_history_matched_sign_id` ON `communication_history` (`matched_sign_id`)"
    )
    exec(
        "CREATE INDEX IF NOT EXISTS `index_communication_history_expires_at` ON `communication_history` (`expires_at`)"
    )
    exec(
        "CREATE INDEX IF NOT EXISTS `index_communication_history_created_at` ON `communication_history` (`created_at`)"
    )
}

private data class LegacyV1VideoRow(
    val id: Long,
    val title: String,
    val description: String?,
    val categoryId: Long,
    val videoPath: String,
    val thumbnailPath: String?,
    val isActive: Int,
    val createdAt: Long,
    val updatedAt: Long
)

private data class LegacyV1AliasRow(
    val videoId: Long,
    val expression: String,
    val normalizedExpression: String
)

private interface MigrationSqlRunner {
    fun exec(sql: String)
    fun readLegacyVideos(): List<LegacyV1VideoRow>
    fun readLegacyAliases(): List<LegacyV1AliasRow>
    fun insertSign(
        id: Long,
        title: String,
        normalizedTitle: String,
        description: String?,
        categoryId: Long,
        isActive: Int,
        createdAt: Long,
        updatedAt: Long
    )
    fun insertVideoV2(
        id: Long,
        signId: Long,
        variantLabel: String?,
        videoPath: String,
        thumbnailPath: String?,
        isPrimary: Int,
        displayOrder: Int,
        isActive: Int,
        createdAt: Long,
        updatedAt: Long
    )
    fun insertAliasIgnore(
        signId: Long,
        expression: String,
        normalizedExpression: String
    )
}

private fun executeMigration1To2(runner: MigrationSqlRunner) {
    // 1. Cria tabela de conceitos/sinais (libras_signs) e seus indices
    runner.exec(
        """
        CREATE TABLE IF NOT EXISTS `libras_signs` (
            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `title` TEXT NOT NULL,
            `normalized_title` TEXT NOT NULL,
            `description` TEXT,
            `category_id` INTEGER NOT NULL,
            `is_active` INTEGER NOT NULL,
            `created_at` INTEGER NOT NULL,
            `updated_at` INTEGER NOT NULL,
            FOREIGN KEY(`category_id`) REFERENCES `libras_categories`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT
        )
        """.trimIndent()
    )
    runner.exec(
        "CREATE UNIQUE INDEX IF NOT EXISTS `index_libras_signs_normalized_title` ON `libras_signs` (`normalized_title`)"
    )
    runner.exec(
        "CREATE INDEX IF NOT EXISTS `index_libras_signs_category_id` ON `libras_signs` (`category_id`)"
    )
    runner.exec(
        "CREATE INDEX IF NOT EXISTS `index_libras_signs_is_active` ON `libras_signs` (`is_active`)"
    )

    // 2. Cria tabela de expressoes do sinal (libras_sign_aliases) com unicidade global de normalized_expression
    runner.exec(
        """
        CREATE TABLE IF NOT EXISTS `libras_sign_aliases` (
            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `sign_id` INTEGER NOT NULL,
            `expression` TEXT NOT NULL,
            `normalized_expression` TEXT NOT NULL,
            FOREIGN KEY(`sign_id`) REFERENCES `libras_signs`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
        )
        """.trimIndent()
    )
    runner.exec(
        "CREATE INDEX IF NOT EXISTS `index_libras_sign_aliases_sign_id` ON `libras_sign_aliases` (`sign_id`)"
    )
    runner.exec(
        "CREATE UNIQUE INDEX IF NOT EXISTS `index_libras_sign_aliases_normalized_expression` ON `libras_sign_aliases` (`normalized_expression`)"
    )

    // 3. Cria nova tabela de gravacoes/variantes (libras_videos_v2)
    runner.exec(
        """
        CREATE TABLE IF NOT EXISTS `libras_videos_v2` (
            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `sign_id` INTEGER NOT NULL,
            `variant_label` TEXT,
            `video_path` TEXT NOT NULL,
            `thumbnail_path` TEXT,
            `is_primary` INTEGER NOT NULL,
            `display_order` INTEGER NOT NULL,
            `is_active` INTEGER NOT NULL,
            `created_at` INTEGER NOT NULL,
            `updated_at` INTEGER NOT NULL,
            FOREIGN KEY(`sign_id`) REFERENCES `libras_signs`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
        )
        """.trimIndent()
    )

    // 4. Migra dados existentes preservando sinais, gravacoes e aliases
    val legacyVideos = runner.readLegacyVideos()
    val legacyAliases = runner.readLegacyAliases()

    val signIdByNormalizedTitle = LinkedHashMap<String, Long>()
    val variantCountBySignId = LinkedHashMap<Long, Int>()
    val signIdByLegacyVideoId = LinkedHashMap<Long, Long>()

    for (legacyVideo in legacyVideos) {
        val normalizedTitle = ExpressionNormalizer.normalize(legacyVideo.title)
            .ifEmpty { "sinal_${legacyVideo.id}" }

        val existingSignId = signIdByNormalizedTitle[normalizedTitle]
        val targetSignId: Long
        val isPrimary: Int
        val displayOrder: Int

        if (existingSignId == null) {
            targetSignId = legacyVideo.id
            signIdByNormalizedTitle[normalizedTitle] = targetSignId
            variantCountBySignId[targetSignId] = 1
            isPrimary = 1
            displayOrder = 1

            runner.insertSign(
                id = targetSignId,
                title = legacyVideo.title,
                normalizedTitle = normalizedTitle,
                description = legacyVideo.description,
                categoryId = legacyVideo.categoryId,
                isActive = legacyVideo.isActive,
                createdAt = legacyVideo.createdAt,
                updatedAt = legacyVideo.updatedAt
            )
        } else {
            targetSignId = existingSignId
            displayOrder = (variantCountBySignId[targetSignId] ?: 1) + 1
            variantCountBySignId[targetSignId] = displayOrder
            isPrimary = 0
        }

        signIdByLegacyVideoId[legacyVideo.id] = targetSignId

        runner.insertVideoV2(
            id = legacyVideo.id,
            signId = targetSignId,
            variantLabel = null,
            videoPath = legacyVideo.videoPath,
            thumbnailPath = legacyVideo.thumbnailPath,
            isPrimary = isPrimary,
            displayOrder = displayOrder,
            isActive = legacyVideo.isActive,
            createdAt = legacyVideo.createdAt,
            updatedAt = legacyVideo.updatedAt
        )
    }

    for (legacyAlias in legacyAliases) {
        val targetSignId = signIdByLegacyVideoId[legacyAlias.videoId] ?: continue
        val normalized = ExpressionNormalizer.normalize(legacyAlias.expression)
            .ifEmpty { legacyAlias.normalizedExpression }
        if (normalized.isEmpty()) continue
        runner.insertAliasIgnore(
            signId = targetSignId,
            expression = legacyAlias.expression,
            normalizedExpression = normalized
        )
    }

    // 5. Remove tabelas legadas e promove libras_videos_v2 -> libras_videos
    runner.exec("DROP TABLE `libras_video_aliases`")
    runner.exec("DROP TABLE `libras_videos`")
    runner.exec("ALTER TABLE `libras_videos_v2` RENAME TO `libras_videos`")
    runner.exec(
        "CREATE INDEX IF NOT EXISTS `index_libras_videos_sign_id` ON `libras_videos` (`sign_id`)"
    )
    runner.exec(
        "CREATE INDEX IF NOT EXISTS `index_libras_videos_is_active` ON `libras_videos` (`is_active`)"
    )
}

private class SupportDbRunner(
    private val db: SupportSQLiteDatabase
) : MigrationSqlRunner {
    override fun exec(sql: String) = db.execSQL(sql)

    override fun readLegacyVideos(): List<LegacyV1VideoRow> {
        val list = mutableListOf<LegacyV1VideoRow>()
        db.query(
            """
            SELECT id, title, description, category_id, video_path, thumbnail_path, is_active, created_at, updated_at
            FROM libras_videos
            ORDER BY is_active DESC, id ASC
            """.trimIndent()
        ).use { cursor ->
            while (cursor.moveToNext()) {
                list += LegacyV1VideoRow(
                    id = cursor.getLong(0),
                    title = cursor.getString(1),
                    description = if (cursor.isNull(2)) null else cursor.getString(2),
                    categoryId = cursor.getLong(3),
                    videoPath = cursor.getString(4),
                    thumbnailPath = if (cursor.isNull(5)) null else cursor.getString(5),
                    isActive = cursor.getInt(6),
                    createdAt = cursor.getLong(7),
                    updatedAt = cursor.getLong(8)
                )
            }
        }
        return list
    }

    override fun readLegacyAliases(): List<LegacyV1AliasRow> {
        val list = mutableListOf<LegacyV1AliasRow>()
        db.query(
            "SELECT video_id, expression, normalized_expression FROM libras_video_aliases ORDER BY id ASC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                list += LegacyV1AliasRow(
                    videoId = cursor.getLong(0),
                    expression = cursor.getString(1),
                    normalizedExpression = cursor.getString(2)
                )
            }
        }
        return list
    }

    override fun insertSign(
        id: Long,
        title: String,
        normalizedTitle: String,
        description: String?,
        categoryId: Long,
        isActive: Int,
        createdAt: Long,
        updatedAt: Long
    ) {
        db.execSQL(
            """
            INSERT INTO `libras_signs` (`id`, `title`, `normalized_title`, `description`, `category_id`, `is_active`, `created_at`, `updated_at`)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?)
            """.trimIndent(),
            arrayOf<Any?>(id, title, normalizedTitle, description, categoryId, isActive, createdAt, updatedAt)
        )
    }

    override fun insertVideoV2(
        id: Long,
        signId: Long,
        variantLabel: String?,
        videoPath: String,
        thumbnailPath: String?,
        isPrimary: Int,
        displayOrder: Int,
        isActive: Int,
        createdAt: Long,
        updatedAt: Long
    ) {
        db.execSQL(
            """
            INSERT INTO `libras_videos_v2` (`id`, `sign_id`, `variant_label`, `video_path`, `thumbnail_path`, `is_primary`, `display_order`, `is_active`, `created_at`, `updated_at`)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """.trimIndent(),
            arrayOf<Any?>(
                id,
                signId,
                variantLabel,
                videoPath,
                thumbnailPath,
                isPrimary,
                displayOrder,
                isActive,
                createdAt,
                updatedAt
            )
        )
    }

    override fun insertAliasIgnore(
        signId: Long,
        expression: String,
        normalizedExpression: String
    ) {
        db.execSQL(
            """
            INSERT OR IGNORE INTO `libras_sign_aliases` (`sign_id`, `expression`, `normalized_expression`)
            VALUES (?, ?, ?)
            """.trimIndent(),
            arrayOf<Any?>(signId, expression, normalizedExpression)
        )
    }
}

private class SqliteConnectionRunner(
    private val connection: SQLiteConnection
) : MigrationSqlRunner {
    override fun exec(sql: String) = connection.execSQL(sql)

    override fun readLegacyVideos(): List<LegacyV1VideoRow> {
        val list = mutableListOf<LegacyV1VideoRow>()
        connection.prepare(
            """
            SELECT id, title, description, category_id, video_path, thumbnail_path, is_active, created_at, updated_at
            FROM libras_videos
            ORDER BY is_active DESC, id ASC
            """.trimIndent()
        ).use { stmt ->
            while (stmt.step()) {
                list += LegacyV1VideoRow(
                    id = stmt.getLong(0),
                    title = stmt.getText(1),
                    description = if (stmt.isNull(2)) null else stmt.getText(2),
                    categoryId = stmt.getLong(3),
                    videoPath = stmt.getText(4),
                    thumbnailPath = if (stmt.isNull(5)) null else stmt.getText(5),
                    isActive = stmt.getLong(6).toInt(),
                    createdAt = stmt.getLong(7),
                    updatedAt = stmt.getLong(8)
                )
            }
        }
        return list
    }

    override fun readLegacyAliases(): List<LegacyV1AliasRow> {
        val list = mutableListOf<LegacyV1AliasRow>()
        connection.prepare(
            "SELECT video_id, expression, normalized_expression FROM libras_video_aliases ORDER BY id ASC"
        ).use { stmt ->
            while (stmt.step()) {
                list += LegacyV1AliasRow(
                    videoId = stmt.getLong(0),
                    expression = stmt.getText(1),
                    normalizedExpression = stmt.getText(2)
                )
            }
        }
        return list
    }

    override fun insertSign(
        id: Long,
        title: String,
        normalizedTitle: String,
        description: String?,
        categoryId: Long,
        isActive: Int,
        createdAt: Long,
        updatedAt: Long
    ) {
        connection.prepare(
            """
            INSERT INTO `libras_signs` (`id`, `title`, `normalized_title`, `description`, `category_id`, `is_active`, `created_at`, `updated_at`)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?)
            """.trimIndent()
        ).use { stmt ->
            stmt.bindLong(1, id)
            stmt.bindText(2, title)
            stmt.bindText(3, normalizedTitle)
            if (description == null) stmt.bindNull(4) else stmt.bindText(4, description)
            stmt.bindLong(5, categoryId)
            stmt.bindLong(6, isActive.toLong())
            stmt.bindLong(7, createdAt)
            stmt.bindLong(8, updatedAt)
            stmt.step()
        }
    }

    override fun insertVideoV2(
        id: Long,
        signId: Long,
        variantLabel: String?,
        videoPath: String,
        thumbnailPath: String?,
        isPrimary: Int,
        displayOrder: Int,
        isActive: Int,
        createdAt: Long,
        updatedAt: Long
    ) {
        connection.prepare(
            """
            INSERT INTO `libras_videos_v2` (`id`, `sign_id`, `variant_label`, `video_path`, `thumbnail_path`, `is_primary`, `display_order`, `is_active`, `created_at`, `updated_at`)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """.trimIndent()
        ).use { stmt ->
            stmt.bindLong(1, id)
            stmt.bindLong(2, signId)
            if (variantLabel == null) stmt.bindNull(3) else stmt.bindText(3, variantLabel)
            stmt.bindText(4, videoPath)
            if (thumbnailPath == null) stmt.bindNull(5) else stmt.bindText(5, thumbnailPath)
            stmt.bindLong(6, isPrimary.toLong())
            stmt.bindLong(7, displayOrder.toLong())
            stmt.bindLong(8, isActive.toLong())
            stmt.bindLong(9, createdAt)
            stmt.bindLong(10, updatedAt)
            stmt.step()
        }
    }

    override fun insertAliasIgnore(
        signId: Long,
        expression: String,
        normalizedExpression: String
    ) {
        connection.prepare(
            """
            INSERT OR IGNORE INTO `libras_sign_aliases` (`sign_id`, `expression`, `normalized_expression`)
            VALUES (?, ?, ?)
            """.trimIndent()
        ).use { stmt ->
            stmt.bindLong(1, signId)
            stmt.bindText(2, expression)
            stmt.bindText(3, normalizedExpression)
            stmt.step()
        }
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
