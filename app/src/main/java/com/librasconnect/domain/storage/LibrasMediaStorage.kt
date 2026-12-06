package com.librasconnect.domain.storage

import java.io.File
import java.io.InputStream

enum class MediaCategory {
    CATALOG_VIDEO,
    CATALOG_THUMBNAIL,
    ALPHABET_IMAGE,
    ALPHABET_VIDEO
}

/**
 * Fonte de importacao de midia desacoplada de classes Android (Uri/ContentResolver).
 */
class MediaImportSource(
    val mimeType: String?,
    val fileNameHint: String? = null,
    val openStream: () -> InputStream?
)

/**
 * Contrato de gerenciamento de arquivos de video e imagem no armazenamento privado do aplicativo.
 * Todos os caminhos retornados e aceitos sao caminhos RELATIVOS ao diretorio gerenciado.
 */
interface LibrasMediaStorage {
    suspend fun importMedia(
        category: MediaCategory,
        source: MediaImportSource,
        nameHint: String = "item"
    ): Result<String>

    suspend fun deleteManagedFile(relativePath: String): Result<Boolean>
    fun exists(relativePath: String): Boolean
    fun resolveManagedFile(relativePath: String): File?
    suspend fun cleanupOrphanFiles(referencedRelativePaths: Set<String>): Int
}
