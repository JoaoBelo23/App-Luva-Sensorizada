package com.librasconnect.domain.catalog

import com.librasconnect.domain.model.LibrasSign
import com.librasconnect.domain.model.LibrasVideo

data class ExpressionMatchResult(
    val matchedInput: String,
    val normalizedExpression: String,
    val sign: LibrasSign,
    val primaryVideo: LibrasVideo,
    val availableVideos: List<LibrasVideo>
)

/**
 * Mecanismo deterministico de correspondencia exata normalizada sobre sinais (LibrasSign).
 *
 * Regras de seguranca:
 * - Nunca faz correspondencia aproximada, semantica ou por substring solta.
 * - Exige sinal ativo com ao menos uma gravacao ativa cujo arquivo fisico exista em disco.
 * - Seleciona deterministicamente a gravacao inicial (isPrimary -> displayOrder -> id)
 *   e expoe as demais gravacoes validas do mesmo sinal em [ExpressionMatchResult.availableVideos].
 */
class ExpressionMatcher(
    private val normalizer: ExpressionNormalizer = ExpressionNormalizer,
    private val isVideoFileAvailable: (String) -> Boolean = { it.isNotBlank() }
) {

    fun match(input: String, signs: List<LibrasSign>): ExpressionMatchResult? =
        matchCandidates(listOf(input), signs)

    fun matchCandidates(
        candidates: List<String>,
        signs: List<LibrasSign>
    ): ExpressionMatchResult? {
        if (candidates.isEmpty() || signs.isEmpty()) return null

        val eligibleSignsWithVideos = signs.mapNotNull { sign ->
            if (!sign.isActive) return@mapNotNull null
            val validVideos = sign.availableVideos(isVideoFileAvailable)
            if (validVideos.isEmpty()) null else sign to validVideos
        }
        if (eligibleSignsWithVideos.isEmpty()) return null

        for (candidate in candidates) {
            val normalizedCandidate = normalizer.normalize(candidate)
            if (normalizedCandidate.isEmpty()) continue

            // 1. Prioridade: correspondencia exata em aliases cadastrados do sinal
            val byAlias = eligibleSignsWithVideos.firstOrNull { (sign, _) ->
                sign.aliases.any { alias ->
                    alias.normalizedExpression == normalizedCandidate
                }
            }
            if (byAlias != null) {
                val (matchedSign, validVideos) = byAlias
                return ExpressionMatchResult(
                    matchedInput = candidate,
                    normalizedExpression = normalizedCandidate,
                    sign = matchedSign,
                    primaryVideo = validVideos.first(),
                    availableVideos = validVideos
                )
            }

            // 2. Correspondencia exata com o titulo normalizado do sinal ativo
            val byTitle = eligibleSignsWithVideos.firstOrNull { (sign, _) ->
                val signNormTitle = sign.normalizedTitle.ifEmpty { normalizer.normalize(sign.title) }
                signNormTitle == normalizedCandidate
            }
            if (byTitle != null) {
                val (matchedSign, validVideos) = byTitle
                return ExpressionMatchResult(
                    matchedInput = candidate,
                    normalizedExpression = normalizedCandidate,
                    sign = matchedSign,
                    primaryVideo = validVideos.first(),
                    availableVideos = validVideos
                )
            }
        }

        return null
    }
}
