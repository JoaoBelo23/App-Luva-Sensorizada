package com.librasconnect.domain.model

data class LibrasCategory(
    val id: Long,
    val name: String,
    val description: String?,
    val displayOrder: Int
) {
    companion object {
        val INITIAL_MEDICAL_CATEGORIES: List<Pair<String, String>> = listOf(
            "Sintomas" to "Sinais relacionados a dor, febre, tontura e queixas clínicas.",
            "Partes do corpo" to "Regiões anatômicas e órgãos do corpo humano.",
            "Doenças" to "Condições clínicas, enfermidades e diagnósticos comuns.",
            "Medicamentos" to "Tipos de fármacos, posologia e administração.",
            "Tratamentos" to "Procedimentos, exames, terapias e cuidados clínicos.",
            "Profissionais de saúde" to "Médicos, enfermeiros, recepção e equipe multiprofissional.",
            "Comunicação clínica" to "Cumprimentos, perguntas de triagem e orientações gerais."
        )
    }
}
