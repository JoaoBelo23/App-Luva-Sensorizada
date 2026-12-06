package com.librasconnect.data.catalog

import com.librasconnect.data.local.dao.LibrasCategoryDao
import com.librasconnect.data.local.dao.LibrasSignDao
import com.librasconnect.data.local.entity.LibrasSignAliasEntity
import com.librasconnect.data.local.entity.LibrasSignEntity
import com.librasconnect.data.local.entity.LibrasVideoEntity
import com.librasconnect.domain.catalog.ExpressionNormalizer
import com.librasconnect.domain.storage.LibrasMediaStorage
import com.librasconnect.domain.storage.MediaCategory
import com.librasconnect.domain.storage.MediaImportSource
import java.io.InputStream

data class DemoSignSeedSpec(
    val title: String,
    val categoryName: String,
    val assetPath: String,
    val variantLabel: String,
    val description: String,
    val expressions: List<String>
)

/**
 * Carga inicial offline e idempotente dos 25 sinais medicos aprovados na curadoria visual.
 *
 * - Copia cada MP4 empacotado em assets para o armazenamento privado (<filesDir>/libras_media/)
 *   apenas quando o sinal ainda nao existe no banco local (ou se seu arquivo gerenciado estiver ausente).
 * - Nunca duplica registros nem arquivos em reaberturas subsequentes do aplicativo.
 */
object DemoMedicalSignsCatalogSeeder {

    val APPROVED_DEMO_SIGNS: List<DemoSignSeedSpec> = listOf(
        DemoSignSeedSpec(
            title = "Oi",
            categoryName = "Comunicação clínica",
            assetPath = "demo_signs/01_oi_articulador2.mp4",
            variantLabel = "Articulador 2",
            description = "Saudação inicial em Libras",
            expressions = listOf("oi", "olá", "oi tudo bem")
        ),
        DemoSignSeedSpec(
            title = "Obrigado",
            categoryName = "Comunicação clínica",
            assetPath = "demo_signs/02_obrigado_articulador1.mp4",
            variantLabel = "Articulador 1",
            description = "Agradecimento no atendimento",
            expressions = listOf("obrigado", "obrigada", "muito obrigado", "muito obrigada")
        ),
        DemoSignSeedSpec(
            title = "Sim",
            categoryName = "Comunicação clínica",
            assetPath = "demo_signs/03_sim_articulador2.mp4",
            variantLabel = "Articulador 2",
            description = "Confirmação afirmativa",
            expressions = listOf("sim", "isso mesmo", "confirmo")
        ),
        DemoSignSeedSpec(
            title = "Não",
            categoryName = "Comunicação clínica",
            assetPath = "demo_signs/04_nao_articulador3.mp4",
            variantLabel = "Articulador 3",
            description = "Resposta negativa",
            expressions = listOf("não", "de jeito nenhum", "negativo")
        ),
        DemoSignSeedSpec(
            title = "Ajudar",
            categoryName = "Comunicação clínica",
            assetPath = "demo_signs/05_ajudar_articulador1.mp4",
            variantLabel = "Articulador 1",
            description = "Acolhimento e oferta de ajuda",
            expressions = listOf("posso ajudar", "ajudar", "precisa de ajuda", "vou te ajudar")
        ),
        DemoSignSeedSpec(
            title = "Sentar",
            categoryName = "Comunicação clínica",
            assetPath = "demo_signs/06_sentar_articulador2.mp4",
            variantLabel = "Articulador 2",
            description = "Orientação para sentar-se no atendimento",
            expressions = listOf("pode sentar", "sentar", "sente se", "sente aqui")
        ),
        DemoSignSeedSpec(
            title = "Calmo",
            categoryName = "Comunicação clínica",
            assetPath = "demo_signs/07_calmo_articulador2.mp4",
            variantLabel = "Articulador 2",
            description = "Tranquilização do paciente",
            expressions = listOf("fique calmo", "calma", "calmo", "fique tranquilo")
        ),
        DemoSignSeedSpec(
            title = "Água",
            categoryName = "Comunicação clínica",
            assetPath = "demo_signs/08_agua_articulador1.mp4",
            variantLabel = "Articulador 1",
            description = "Hidratação e ingestão de medicamentos",
            expressions = listOf("água", "quer água", "beber água", "tomar água")
        ),
        DemoSignSeedSpec(
            title = "Dor de cabeça",
            categoryName = "Sintomas",
            assetPath = "demo_signs/09_dor_de_cabeca_articulador2.mp4",
            variantLabel = "Articulador 2",
            description = "Queixa clínica de cefaleia",
            expressions = listOf("dor de cabeça", "está com dor de cabeça", "sente dor de cabeça", "cefaleia")
        ),
        DemoSignSeedSpec(
            title = "Dor de garganta",
            categoryName = "Sintomas",
            assetPath = "demo_signs/10_dor_de_garganta_articulador2.mp4",
            variantLabel = "Articulador 2",
            description = "Queixa clínica de odinofagia",
            expressions = listOf("dor de garganta", "está com dor de garganta", "garganta doendo", "sente dor de garganta")
        ),
        DemoSignSeedSpec(
            title = "Dor de ouvido",
            categoryName = "Sintomas",
            assetPath = "demo_signs/11_dor_de_ouvido_articulador2.mp4",
            variantLabel = "Articulador 2",
            description = "Queixa clínica de otalgia",
            expressions = listOf("dor de ouvido", "está com dor de ouvido", "ouvido doendo", "sente dor no ouvido")
        ),
        DemoSignSeedSpec(
            title = "Tosse",
            categoryName = "Sintomas",
            assetPath = "demo_signs/12_tosse_articulador3.mp4",
            variantLabel = "Articulador 3",
            description = "Sintoma respiratório de tosse",
            expressions = listOf("tosse", "está com tosse", "você está tossindo", "tem tosse")
        ),
        DemoSignSeedSpec(
            title = "Vomitar",
            categoryName = "Sintomas",
            assetPath = "demo_signs/13_vomitar_articulador1.mp4",
            variantLabel = "Articulador 1",
            description = "Sintoma gastrointestinal de vômito/êmese",
            expressions = listOf("vomitar", "vômito", "você vomitou", "está vomitando")
        ),
        DemoSignSeedSpec(
            title = "Doente",
            categoryName = "Sintomas",
            assetPath = "demo_signs/14_doente_articulador2.mp4",
            variantLabel = "Articulador 2",
            description = "Relato geral de adoecimento ou mal-estar",
            expressions = listOf("doente", "está doente", "passando mal", "se sentindo mal")
        ),
        DemoSignSeedSpec(
            title = "Cansado",
            categoryName = "Sintomas",
            assetPath = "demo_signs/15_cansado_articulador2.mp4",
            variantLabel = "Articulador 2",
            description = "Queixa de fadiga ou cansaço",
            expressions = listOf("cansado", "está cansado", "cansaço", "sente cansaço")
        ),
        DemoSignSeedSpec(
            title = "Cabeça",
            categoryName = "Partes do corpo",
            assetPath = "demo_signs/16_cabeca_articulador2.mp4",
            variantLabel = "Articulador 2",
            description = "Localização anatômica da cabeça",
            expressions = listOf("cabeça", "na cabeça", "região da cabeça")
        ),
        DemoSignSeedSpec(
            title = "Garganta",
            categoryName = "Partes do corpo",
            assetPath = "demo_signs/17_garganta_articulador2.mp4",
            variantLabel = "Articulador 2",
            description = "Localização anatômica da garganta",
            expressions = listOf("garganta", "na garganta", "examinar a garganta")
        ),
        DemoSignSeedSpec(
            title = "Coração",
            categoryName = "Partes do corpo",
            assetPath = "demo_signs/18_coracao_articulador3.mp4",
            variantLabel = "Articulador 3",
            description = "Órgão cardíaco / região precordial",
            expressions = listOf("coração", "no coração", "batimento do coração")
        ),
        DemoSignSeedSpec(
            title = "Sangue",
            categoryName = "Partes do corpo",
            assetPath = "demo_signs/19_sangue_articulador3.mp4",
            variantLabel = "Articulador 3",
            description = "Referência a sangue, coleta sanguínea ou sangramento",
            expressions = listOf("sangue", "coleta de sangue", "sangramento")
        ),
        DemoSignSeedSpec(
            title = "Medicamento",
            categoryName = "Medicamentos",
            assetPath = "demo_signs/20_medicamento_articulador2.mp4",
            variantLabel = "Articulador 2",
            description = "Uso e prescrição de medicamentos/remédios",
            expressions = listOf("remédio", "medicamento", "tomar remédio", "você toma remédio")
        ),
        DemoSignSeedSpec(
            title = "Pressão arterial",
            categoryName = "Tratamentos",
            assetPath = "demo_signs/21_pressao_articulador3.mp4",
            variantLabel = "Articulador 3",
            description = "Aferição de pressão arterial com manguito",
            expressions = listOf("pressão arterial", "medir a pressão", "aferir a pressão", "pressão")
        ),
        DemoSignSeedSpec(
            title = "Termômetro",
            categoryName = "Tratamentos",
            assetPath = "demo_signs/22_termometro_articulador1.mp4",
            variantLabel = "Articulador 1",
            description = "Instrumento para aferição de temperatura corporal",
            expressions = listOf("termômetro", "medir a temperatura", "ver a temperatura")
        ),
        DemoSignSeedSpec(
            title = "Cirurgia",
            categoryName = "Tratamentos",
            assetPath = "demo_signs/23_cirurgia_articulador2.mp4",
            variantLabel = "Articulador 2",
            description = "Procedimento ou histórico cirúrgico",
            expressions = listOf("cirurgia", "operação", "fez cirurgia", "já fez cirurgia")
        ),
        DemoSignSeedSpec(
            title = "Médico",
            categoryName = "Profissionais de saúde",
            assetPath = "demo_signs/24_medico_doutor_articulador2.mp4",
            variantLabel = "Articulador 2",
            description = "Profissional médico responsável pelo atendimento",
            expressions = listOf("médico", "doutor", "médica", "chamar o médico")
        ),
        DemoSignSeedSpec(
            title = "Hospital",
            categoryName = "Profissionais de saúde",
            assetPath = "demo_signs/25_hospital_articulador3.mp4",
            variantLabel = "Articulador 3",
            description = "Unidade hospitalar de atendimento",
            expressions = listOf("hospital", "no hospital", "ir para o hospital")
        )
    )

    suspend fun seedApprovedSignsIfNeeded(
        categoryDao: LibrasCategoryDao,
        signDao: LibrasSignDao,
        mediaStorage: LibrasMediaStorage,
        openAssetStream: (String) -> InputStream?,
        normalizer: ExpressionNormalizer = ExpressionNormalizer,
        clock: () -> Long = System::currentTimeMillis
    ) {
        for (spec in APPROVED_DEMO_SIGNS) {
            val normalizedTitle = normalizer.normalize(spec.title)
            if (normalizedTitle.isEmpty()) continue

            val existingSignId = signDao.findSignIdByNormalizedTitle(normalizedTitle)
            if (existingSignId != null) {
                // Se o sinal ja existe e possui ao menos um arquivo fisico valido, nao duplica nada
                val existingVideos = signDao.getVideosForSign(existingSignId)
                val hasValidFile = existingVideos.any { mediaStorage.exists(it.videoPath) }
                if (hasValidFile) {
                    continue
                }
                // Recuperacao segura caso apenas o arquivo fisico tenha sido removido externamente
                val restoredPath = importBundledAsset(spec, mediaStorage, openAssetStream) ?: continue
                val primaryTarget = existingVideos.firstOrNull { it.isPrimary } ?: existingVideos.firstOrNull()
                if (primaryTarget != null) {
                    signDao.updateVideo(
                        primaryTarget.copy(
                            videoPath = restoredPath,
                            updatedAt = clock()
                        )
                    )
                } else {
                    val now = clock()
                    signDao.insertVideo(
                        LibrasVideoEntity(
                            signId = existingSignId,
                            variantLabel = spec.variantLabel,
                            videoPath = restoredPath,
                            thumbnailPath = null,
                            isPrimary = true,
                            displayOrder = 1,
                            isActive = true,
                            createdAt = now,
                            updatedAt = now
                        )
                    )
                }
                continue
            }

            // Evita colisao caso o usuario ja tenha cadastrado manualmente alguma expressao deste item em outro sinal
            if (signDao.findSignIdByAliasNormalized(normalizedTitle) != null) {
                continue
            }

            val category = categoryDao.getByNameIgnoreCase(spec.categoryName) ?: continue

            val aliasEntities = LinkedHashMap<String, LibrasSignAliasEntity>()
            for (rawExpr in spec.expressions) {
                val cleaned = rawExpr.trim()
                val normExpr = normalizer.normalize(cleaned)
                if (normExpr.isEmpty()) continue
                if (signDao.findSignIdByNormalizedTitle(normExpr) != null) continue
                if (signDao.findSignIdByAliasNormalized(normExpr) != null) continue
                aliasEntities.putIfAbsent(
                    normExpr,
                    LibrasSignAliasEntity(
                        signId = 0L,
                        expression = cleaned,
                        normalizedExpression = normExpr
                    )
                )
            }

            val importedVideoPath = importBundledAsset(spec, mediaStorage, openAssetStream) ?: continue
            val now = clock()

            try {
                signDao.insertSignWithPrimaryVideoAndAliases(
                    sign = LibrasSignEntity(
                        title = spec.title,
                        normalizedTitle = normalizedTitle,
                        description = spec.description,
                        categoryId = category.id,
                        isActive = true,
                        createdAt = now,
                        updatedAt = now
                    ),
                    primaryVideo = LibrasVideoEntity(
                        signId = 0L,
                        variantLabel = spec.variantLabel,
                        videoPath = importedVideoPath,
                        thumbnailPath = null,
                        isPrimary = true,
                        displayOrder = 1,
                        isActive = true,
                        createdAt = now,
                        updatedAt = now
                    ),
                    aliases = aliasEntities.values.toList()
                )
            } catch (_: Throwable) {
                mediaStorage.deleteManagedFile(importedVideoPath)
            }
        }
    }

    private suspend fun importBundledAsset(
        spec: DemoSignSeedSpec,
        mediaStorage: LibrasMediaStorage,
        openAssetStream: (String) -> InputStream?
    ): String? {
        val assetFileName = spec.assetPath.substringAfterLast('/')
        val source = MediaImportSource(
            mimeType = "video/mp4",
            fileNameHint = assetFileName,
            openStream = { openAssetStream(spec.assetPath) }
        )
        return mediaStorage.importMedia(
            category = MediaCategory.CATALOG_VIDEO,
            source = source,
            nameHint = spec.title
        ).getOrNull()
    }
}
