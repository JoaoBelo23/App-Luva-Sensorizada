package com.librasconnect.domain.catalog

import com.librasconnect.domain.model.LibrasVideo

data class ExpressionMatchResult(
    val matchedInput: String,
    val normalizedExpression: String,
    val video: LibrasVideo
)

/**
 * Mecanismo deterministico de correspondencia exata normalizada.
 *
 * Regras de seguranca clinica:
 * - Nunca faz correspondencia aproximada, semantica ou por substring solta.
 * - Ignora videos inativos ou com arquivo de video ausente.
 * - Nao associa automaticamente expressoes desconhecidas a nenhum video.
 */
class ExpressionMatcher(
    private val normalizer: ExpressionNormalizer = ExpressionNormalizer,
    private val isVideoFileAvailable: (String) -> Boolean = { it.isNotBlank() }
) {

    fun match(input: String, videos: List<LibrasVideo>): ExpressionMatchResult? =
        matchCandidates(listOf(input), videos)

    fun matchCandidates(
        candidates: List<String>,
        videos: List<LibrasVideo>
    ): ExpressionMatchResult? {
        if (candidates.isEmpty() || videos.isEmpty()) return null

        val eligibleVideos = videos.filter { video ->
            video.isActive &&
                video.videoPath.isNotBlank() &&
                isVideoFileAvailable(video.videoPath)
        }
        if (eligibleVideos.isEmpty()) return null

        for (candidate in candidates) {
            val normalizedCandidate = normalizer.normalize(candidate)
            if (normalizedCandidate.isEmpty()) continue

            // 1. Prioridade: correspondencia exata em aliases cadastrados
            val byAlias = eligibleVideos.firstOrNull { video ->
                video.aliases.any { alias ->
                    alias.normalizedExpression == normalizedCandidate
                }
            }
            if (byAlias != null) {
                return ExpressionMatchResult(
                    matchedInput = candidate,
                    normalizedExpression = normalizedCandidate,
                    video = byAlias
                )
            }

            // 2. Correspondencia exata com o proprio titulo normalizado do video ativo
            val byTitle = eligibleVideos.firstOrNull { video ->
                normalizer.normalize(video.title) == normalizedCandidate
            }
            if (byTitle != null) {
                return ExpressionMatchResult(
                    matchedInput = candidate,
                    normalizedExpression = normalizedCandidate,
                    video = byTitle
                )
            }
        }

        return null
    }
}
