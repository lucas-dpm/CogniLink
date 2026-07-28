package com.lucasdpm.cognilink.domain.model

data class UserRankingResult(
    val currentRank: UserRank = UserRank.BEGINNER_NEURON,
    val finalScore: Float = 0f, // De 0.0 a 100.0
    val dynamicInsight: String = "",
    val efficiencyInsight: String = "",
    val retentionInsight: String = ""
)