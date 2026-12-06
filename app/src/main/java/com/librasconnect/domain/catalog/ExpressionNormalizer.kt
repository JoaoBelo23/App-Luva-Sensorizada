package com.librasconnect.domain.catalog

import java.text.Normalizer
import java.util.Locale

/**
 * Normalizador deterministico de expressoes em portugues brasileiro.
 *
 * Transformacoes aplicadas:
 * 1. Conversao para minusculas (pt-BR).
 * 2. Decomposicao Unicode NFD e remocao de marcas diacriticas (acentos e cedilha).
 * 3. Substituicao de pontuacao/simbolos por espaco.
 * 4. Colapso de espacos multiplos e trim nas extremidades.
 */
object ExpressionNormalizer {

    private val ptBrLocale: Locale = Locale.forLanguageTag("pt-BR")
    private val diacriticsRegex = Regex("\\p{Mn}+")
    private val nonAlphaNumericRegex = Regex("[^\\p{L}\\p{N}]+")
    private val whitespaceRegex = Regex("\\s+")

    fun normalize(raw: String): String {
        if (raw.isBlank()) return ""

        val lower = raw.lowercase(ptBrLocale)
        val decomposed = Normalizer.normalize(lower, Normalizer.Form.NFD)
        val withoutAccents = diacriticsRegex.replace(decomposed, "")
        val alphaNumericOnly = nonAlphaNumericRegex.replace(withoutAccents, " ")

        return whitespaceRegex
            .replace(alphaNumericOnly, " ")
            .trim()
    }
}
