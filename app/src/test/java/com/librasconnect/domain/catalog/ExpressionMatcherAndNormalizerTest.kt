package com.librasconnect.domain.catalog

import com.librasconnect.domain.model.LibrasSign
import com.librasconnect.domain.model.LibrasSignAlias
import com.librasconnect.domain.model.LibrasVideo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ExpressionMatcherAndNormalizerTest {

    @Test
    fun `normaliza maiusculas, minusculas, acentos, cedilha, pontuacao e espacos multiplos`() {
        assertEquals(
            "estou com dor de cabeca",
            ExpressionNormalizer.normalize("  Estou   com DOR-de-cabeça!! \n\t ")
        )
        assertEquals(
            "atencao medicacao",
            ExpressionNormalizer.normalize("Atenção: Medicação?!")
        )
        assertEquals(
            "",
            ExpressionNormalizer.normalize("   ... !? ---   ")
        )
    }

    @Test
    fun `correspondencia exata encontra sinal ativo por alias ou titulo e seleciona gravacao primaria deterministica`() {
        val dorSign = sampleSign(
            id = 10L,
            title = "Dor",
            isActive = true,
            aliases = listOf(
                "Estou com dor.",
                "Está doendo",
                "Sinto dor"
            ),
            videos = listOf(
                LibrasVideo(
                    id = 101L,
                    signId = 10L,
                    variantLabel = "Articulador 2",
                    videoPath = "catalog/videos/dor_art2.mp4",
                    thumbnailPath = null,
                    isPrimary = false,
                    displayOrder = 2,
                    isActive = true,
                    createdAt = 1000L,
                    updatedAt = 1000L
                ),
                LibrasVideo(
                    id = 100L,
                    signId = 10L,
                    variantLabel = "Articulador 1",
                    videoPath = "catalog/videos/dor_art1.mp4",
                    thumbnailPath = null,
                    isPrimary = true,
                    displayOrder = 1,
                    isActive = true,
                    createdAt = 1000L,
                    updatedAt = 1000L
                )
            )
        )
        val febreSign = sampleSign(
            id = 20L,
            title = "Febre alta",
            isActive = true,
            aliases = listOf("Estou com febre")
        )

        val matcher = ExpressionMatcher()

        val matchAlias = matcher.match("  ESTÁ   DOENDO!! ", listOf(dorSign, febreSign))
        assertNotNull(matchAlias)
        assertEquals(10L, matchAlias?.sign?.id)
        assertEquals(100L, matchAlias?.primaryVideo?.id)
        assertEquals(listOf(100L, 101L), matchAlias?.availableVideos?.map { it.id })
        assertEquals("esta doendo", matchAlias?.normalizedExpression)

        val matchTitle = matcher.match("febre alta", listOf(dorSign, febreSign))
        assertNotNull(matchTitle)
        assertEquals(20L, matchTitle?.sign?.id)
    }

    @Test
    fun `seleciona proxima gravacao valida quando a primaria esta inativa ou sem arquivo fisico`() {
        val sign = sampleSign(
            id = 15L,
            title = "Medicação",
            isActive = true,
            aliases = listOf("Preciso de remédio"),
            videos = listOf(
                LibrasVideo(
                    id = 1L,
                    signId = 15L,
                    variantLabel = "Primária ausente",
                    videoPath = "catalog/videos/ausente.mp4",
                    thumbnailPath = null,
                    isPrimary = true,
                    displayOrder = 1,
                    isActive = true,
                    createdAt = 1000L,
                    updatedAt = 1000L
                ),
                LibrasVideo(
                    id = 2L,
                    signId = 15L,
                    variantLabel = "Secundária disponível",
                    videoPath = "catalog/videos/remedio_v2.mp4",
                    thumbnailPath = null,
                    isPrimary = false,
                    displayOrder = 2,
                    isActive = true,
                    createdAt = 1000L,
                    updatedAt = 1000L
                )
            )
        )

        val matcher = ExpressionMatcher(
            isVideoFileAvailable = { path -> path == "catalog/videos/remedio_v2.mp4" }
        )

        val result = matcher.match("preciso de remedio", listOf(sign))
        assertNotNull(result)
        assertEquals(2L, result?.primaryVideo?.id)
        assertEquals(listOf(2L), result?.availableVideos?.map { it.id })
    }

    @Test
    fun `rejeita expressoes desconhecidas, frases negativas, sinais inativos e sinais sem arquivo valido`() {
        val activeDor = sampleSign(
            id = 1L,
            title = "Dor",
            videoPath = "catalog/videos/dor.mp4",
            isActive = true,
            aliases = listOf("Estou com dor", "Sinto dor")
        )
        val inactiveTosse = sampleSign(
            id = 2L,
            title = "Tosse",
            videoPath = "catalog/videos/tosse.mp4",
            isActive = false,
            aliases = listOf("Estou tossindo")
        )
        val missingFileAlergia = sampleSign(
            id = 3L,
            title = "Alergia",
            videoPath = "catalog/videos/inexistente.mp4",
            isActive = true,
            aliases = listOf("Tenho alergia")
        )

        val existingFiles = setOf("catalog/videos/dor.mp4", "catalog/videos/tosse.mp4")
        val matcher = ExpressionMatcher(
            isVideoFileAvailable = { path -> path in existingFiles }
        )
        val catalog = listOf(activeDor, inactiveTosse, missingFileAlergia)

        // Negacao clinica NUNCA pode casar por substring com "Estou com dor"
        assertNull(matcher.match("Não estou com dor", catalog))

        // Frase parcial com palavras em comum NUNCA casa parcialmente
        assertNull(matcher.match("Estou com dor nas costas desde ontem", catalog))

        // Expressao desconhecida
        assertNull(matcher.match("Preciso de receita médica", catalog))

        // Sinal desativado nao deve retornar
        assertNull(matcher.match("Estou tossindo", catalog))

        // Sinal sem nenhuma gravacao com arquivo fisico valido nao deve retornar
        assertNull(matcher.match("Tenho alergia", catalog))
    }

    private fun sampleSign(
        id: Long,
        title: String,
        videoPath: String = "catalog/videos/sinal_$id.mp4",
        isActive: Boolean,
        aliases: List<String>,
        videos: List<LibrasVideo>? = null
    ): LibrasSign = LibrasSign(
        id = id,
        title = title,
        normalizedTitle = ExpressionNormalizer.normalize(title),
        description = null,
        categoryId = 1L,
        isActive = isActive,
        aliases = aliases.mapIndexed { idx, expr ->
            LibrasSignAlias(
                id = idx + 1L,
                signId = id,
                expression = expr,
                normalizedExpression = ExpressionNormalizer.normalize(expr)
            )
        },
        videos = videos ?: listOf(
            LibrasVideo(
                id = id * 10L,
                signId = id,
                variantLabel = "Articulador 1",
                videoPath = videoPath,
                thumbnailPath = null,
                isPrimary = true,
                displayOrder = 1,
                isActive = true,
                createdAt = 1000L,
                updatedAt = 1000L
            )
        ),
        createdAt = 1000L,
        updatedAt = 1000L
    )
}
