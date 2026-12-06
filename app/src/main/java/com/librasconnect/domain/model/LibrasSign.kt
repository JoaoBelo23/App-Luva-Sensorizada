package com.librasconnect.domain.model

data class LibrasSign(
    val id: Long,
    val title: String,
    val normalizedTitle: String,
    val description: String?,
    val categoryId: Long,
    val categoryName: String? = null,
    val isActive: Boolean,
    val aliases: List<LibrasSignAlias> = emptyList(),
    val videos: List<LibrasVideo> = emptyList(),
    val createdAt: Long,
    val updatedAt: Long
) {
    /**
     * Retorna todas as gravacoes ativas cujo arquivo fisico esteja disponivel,
     * ordenadas deterministicamente: gravacao principal (isPrimary) -> displayOrder -> id.
     */
    fun availableVideos(
        isFileAvailable: (String) -> Boolean = { it.isNotBlank() }
    ): List<LibrasVideo> =
        videos
            .filter { it.isActive && it.videoPath.isNotBlank() && isFileAvailable(it.videoPath) }
            .sortedWith(
                compareByDescending<LibrasVideo> { it.isPrimary }
                    .thenBy { it.displayOrder }
                    .thenBy { it.id }
            )

    /**
     * Seleciona deterministicamente a gravacao inicial do sinal.
     */
    fun resolvePrimaryVideo(
        isFileAvailable: (String) -> Boolean = { it.isNotBlank() }
    ): LibrasVideo? = availableVideos(isFileAvailable).firstOrNull()
}
