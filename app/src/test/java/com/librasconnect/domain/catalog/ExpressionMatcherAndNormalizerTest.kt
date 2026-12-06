package com.librasconnect.domain.catalog

import com.librasconnect.domain.model.LibrasVideo
import com.librasconnect.domain.model.LibrasVideoAlias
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
    fun `correspondencia exata encontra video ativo por alias ou titulo normalizado`() {
        val dorVideo = sampleVideo(
            id = 10L,
            title = "Dor",
            videoPath = "catalog/videos/dor.mp4",
            isActive = true,
            aliases = listOf(
                "Estou com dor.",
                "Está doendo",
                "Sinto dor"
            )
        )
        val febreVideo = sampleVideo(
            id = 20L,
            title = "Febre alta",
            videoPath = "catalog/videos/febre.mp4",
            isActive = true,
            aliases = listOf("Estou com febre")
        )

        val matcher = ExpressionMatcher()

        val matchAlias = matcher.match("  ESTÁ   DOENDO!! ", listOf(dorVideo, febreVideo))
        assertNotNull(matchAlias)
        assertEquals(10L, matchAlias?.video?.id)
        assertEquals("esta doendo", matchAlias?.normalizedExpression)

        val matchTitle = matcher.match("febre alta", listOf(dorVideo, febreVideo))
        assertNotNull(matchTitle)
        assertEquals(20L, matchTitle?.video?.id)
    }

    @Test
    fun `rejeita expressoes desconhecidas, frases negativas, videos inativos e arquivos ausentes`() {
        val activeDor = sampleVideo(
            id = 1L,
            title = "Dor",
            videoPath = "catalog/videos/dor.mp4",
            isActive = true,
            aliases = listOf("Estou com dor", "Sinto dor")
        )
        val inactiveTosse = sampleVideo(
            id = 2L,
            title = "Tosse",
            videoPath = "catalog/videos/tosse.mp4",
            isActive = false,
            aliases = listOf("Estou tossindo")
        )
        val missingFileAlergia = sampleVideo(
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

        // Expressao desconhecida
        assertNull(matcher.match("Preciso de receita médica", catalog))

        // Video desativado nao deve retornar
        assertNull(matcher.match("Estou tossindo", catalog))

        // Video com arquivo fisico ausente nao deve retornar
        assertNull(matcher.match("Tenho alergia", catalog))
    }

    private fun sampleVideo(
        id: Long,
        title: String,
        videoPath: String,
        isActive: Boolean,
        aliases: List<String>
    ): LibrasVideo = LibrasVideo(
        id = id,
        title = title,
        description = null,
        categoryId = 1L,
        videoPath = videoPath,
        thumbnailPath = null,
        isActive = isActive,
        aliases = aliases.mapIndexed { idx, expr ->
            LibrasVideoAlias(
                id = idx + 1L,
                videoId = id,
                expression = expr,
                normalizedExpression = ExpressionNormalizer.normalize(expr)
            )
        },
        createdAt = 1000L,
        updatedAt = 1000L
    )
}
