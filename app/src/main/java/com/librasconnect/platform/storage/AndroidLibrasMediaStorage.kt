package com.librasconnect.platform.storage

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.librasconnect.domain.storage.LibrasMediaStorage
import com.librasconnect.domain.storage.MediaCategory
import com.librasconnect.domain.storage.MediaImportSource
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Locale
import java.util.UUID

/**
 * Implementacao segura de [LibrasMediaStorage] no armazenamento interno privado do aplicativo.
 *
 * Garantias:
 * - Armazena arquivos apenas dentro de <filesDir>/libras_media/.
 * - Retorna sempre caminhos relativos com separador POSIX ('/'), independentes do dispositivo.
 * - Valida tipo de arquivo, conteudo nao vazio e escopo canonico antes de qualquer exclusao.
 * - Escreve em arquivo temporario (.part) antes de mover para o destino final, evitando arquivos corrompidos.
 */
class AndroidLibrasMediaStorage(
    managedRootDirectory: File,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val idProvider: () -> String = { UUID.randomUUID().toString().replace("-", "").take(12) }
) : LibrasMediaStorage {

    constructor(context: Context) : this(
        managedRootDirectory = File(context.applicationContext.filesDir, ROOT_FOLDER_NAME)
    )

    private val managedRootCanonical: File = managedRootDirectory.canonicalFile

    override suspend fun importMedia(
        category: MediaCategory,
        source: MediaImportSource,
        nameHint: String
    ): Result<String> = withContext(ioDispatcher) {
        runCatching {
            val extension = validateAndResolveExtension(category, source)
            val subfolder = subfolderFor(category)
            val targetDir = File(managedRootCanonical, subfolder).canonicalFile
            ensureInsideManagedRoot(targetDir)

            if (!targetDir.exists() && !targetDir.mkdirs()) {
                throw IOException("Não foi possível criar o diretório de mídia: $subfolder")
            }

            val safePrefix = sanitizeFilePrefix(nameHint)
            val uniqueId = idProvider()
            val finalFileName = "${safePrefix}_${uniqueId}.$extension"
            val tempFile = File(targetDir, "$finalFileName.part")
            val finalFile = File(targetDir, finalFileName)
            ensureInsideManagedRoot(finalFile)

            try {
                val inputStream = source.openStream()
                    ?: throw IOException("Não foi possível abrir o arquivo selecionado.")

                val bytesCopied = inputStream.use { input ->
                    tempFile.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }

                if (bytesCopied <= 0L) {
                    throw IllegalArgumentException("O arquivo selecionado está vazio.")
                }

                Files.move(
                    tempFile.toPath(),
                    finalFile.toPath(),
                    StandardCopyOption.REPLACE_EXISTING
                )
            } finally {
                if (tempFile.exists()) {
                    runCatching { tempFile.delete() }
                }
            }

            "$subfolder/$finalFileName"
        }
    }

    override suspend fun deleteManagedFile(relativePath: String): Result<Boolean> =
        withContext(ioDispatcher) {
            runCatching {
                val resolved = resolveManagedFileStrict(relativePath)
                if (!resolved.exists()) {
                    false
                } else {
                    if (!resolved.isFile) {
                        throw IllegalArgumentException("O caminho informado não é um arquivo regular.")
                    }
                    resolved.delete()
                }
            }
        }

    override fun exists(relativePath: String): Boolean {
        val file = resolveManagedFile(relativePath) ?: return false
        return file.isFile && file.length() > 0L
    }

    override fun resolveManagedFile(relativePath: String): File? =
        runCatching { resolveManagedFileStrict(relativePath) }.getOrNull()

    override suspend fun cleanupOrphanFiles(referencedRelativePaths: Set<String>): Int =
        withContext(ioDispatcher) {
            if (!managedRootCanonical.exists()) return@withContext 0

            val normalizedKeepSet = referencedRelativePaths
                .map { normalizeRelativeSeparators(it).trimStart('/') }
                .filter { it.isNotEmpty() }
                .toSet()

            var deletedCount = 0
            managedRootCanonical.walkTopDown()
                .filter { it.isFile }
                .forEach { file ->
                    val canonical = runCatching { file.canonicalFile }.getOrNull() ?: return@forEach
                    if (!isStrictlyInsideManagedRoot(canonical)) return@forEach

                    val relPath = canonical.relativeTo(managedRootCanonical)
                        .invariantSeparatorsPath

                    if (relPath !in normalizedKeepSet) {
                        if (runCatching { canonical.delete() }.getOrDefault(false)) {
                            deletedCount++
                        }
                    }
                }

            deletedCount
        }

    private fun resolveManagedFileStrict(relativePath: String): File {
        val trimmed = relativePath.trim()
        require(trimmed.isNotEmpty()) { "Caminho relativo vazio." }

        val normalized = normalizeRelativeSeparators(trimmed)
        require(!normalized.startsWith("/")) {
            "Caminhos absolutos não são permitidos: $relativePath"
        }
        require(!WINDOWS_DRIVE_REGEX.containsMatchIn(normalized)) {
            "Caminhos absolutos do sistema não são permitidos: $relativePath"
        }

        val segments = normalized.split('/')
        require(segments.none { it.isEmpty() || it == "." || it == ".." }) {
            "Caminho relativo inválido: $relativePath"
        }

        val candidate = File(managedRootCanonical, normalized).canonicalFile
        ensureInsideManagedRoot(candidate)
        return candidate
    }

    private fun ensureInsideManagedRoot(targetCanonical: File) {
        if (!isStrictlyInsideManagedRoot(targetCanonical)) {
            throw SecurityException(
                "Operação bloqueada: caminho fora do diretório privado gerenciado pelo aplicativo."
            )
        }
    }

    private fun isStrictlyInsideManagedRoot(targetCanonical: File): Boolean {
        val rootPathWithSep = managedRootCanonical.path + File.separator
        return targetCanonical != managedRootCanonical &&
            targetCanonical.path.startsWith(rootPathWithSep)
    }

    private fun validateAndResolveExtension(
        category: MediaCategory,
        source: MediaImportSource
    ): String {
        val normalizedMime = source.mimeType?.trim()?.lowercase(Locale.ROOT)
        val hintExtension = source.fileNameHint
            ?.substringAfterLast('.', missingDelimiterValue = "")
            ?.trim()
            ?.lowercase(Locale.ROOT)
            ?.takeIf { it.isNotEmpty() }

        return when (category) {
            MediaCategory.CATALOG_VIDEO,
            MediaCategory.ALPHABET_VIDEO -> {
                val isValidVideoMime = normalizedMime == "video/mp4"
                val isFallbackMp4 = (normalizedMime == null || normalizedMime == "application/octet-stream") &&
                    hintExtension == "mp4"
                require(isValidVideoMime || isFallbackMp4) {
                    "Formato de vídeo inválido (${source.mimeType ?: hintExtension ?: "desconhecido"}). Utilize arquivos MP4."
                }
                "mp4"
            }

            MediaCategory.CATALOG_THUMBNAIL,
            MediaCategory.ALPHABET_IMAGE -> {
                when {
                    normalizedMime == "image/png" -> "png"
                    normalizedMime == "image/jpeg" || normalizedMime == "image/jpg" -> "jpg"
                    normalizedMime == "image/webp" -> "webp"
                    (normalizedMime == null || normalizedMime == "application/octet-stream") &&
                        hintExtension in ALLOWED_IMAGE_EXTENSIONS -> {
                        if (hintExtension == "jpeg") "jpg" else hintExtension!!
                    }
                    else -> throw IllegalArgumentException(
                        "Formato de imagem inválido (${source.mimeType ?: hintExtension ?: "desconhecido"}). Utilize PNG, JPG ou WEBP."
                    )
                }
            }
        }
    }

    private fun subfolderFor(category: MediaCategory): String = when (category) {
        MediaCategory.CATALOG_VIDEO -> "catalog/videos"
        MediaCategory.CATALOG_THUMBNAIL -> "catalog/thumbnails"
        MediaCategory.ALPHABET_IMAGE -> "alphabet/images"
        MediaCategory.ALPHABET_VIDEO -> "alphabet/videos"
    }

    private fun sanitizeFilePrefix(raw: String): String {
        val cleaned = raw.lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(24)
        return cleaned.ifEmpty { "media" }
    }

    private fun normalizeRelativeSeparators(path: String): String =
        path.replace('\\', '/')

    companion object {
        const val ROOT_FOLDER_NAME = "libras_media"
        private val WINDOWS_DRIVE_REGEX = Regex("^[a-zA-Z]:")
        private val ALLOWED_IMAGE_EXTENSIONS = setOf("png", "jpg", "jpeg", "webp")

        fun sourceFromUri(context: Context, uri: Uri): MediaImportSource {
            val resolver = context.contentResolver
            val mimeType = resolver.getType(uri)
            val displayName = runCatching {
                resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            if (idx >= 0) cursor.getString(idx) else null
                        } else {
                            null
                        }
                    }
            }.getOrNull() ?: uri.lastPathSegment

            return MediaImportSource(
                mimeType = mimeType,
                fileNameHint = displayName,
                openStream = { resolver.openInputStream(uri) }
            )
        }
    }
}
