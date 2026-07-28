package com.lucasdpm.cognilink.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.PropertyName
import com.lucasdpm.cognilink.domain.model.DifficultyLevel
import java.util.UUID

data class Deck(
    val id: String = UUID.randomUUID().toString(),
    val userId: String = "",
    val name:String = "",
    val categories: List<String> = emptyList(),
    val description: String = "",
    val difficulty: DifficultyLevel = DifficultyLevel.EASY,
    val mastery: Float = 0f,
    val totalCards: Int = 0,
    val cardsToReview: Int = 0,
    val lastUpdated: Long = System.currentTimeMillis(),
    @get:PropertyName("isSynced")
    @set:PropertyName("isSynced")
    var isSynced: Boolean = false,
    @get:PropertyName("isDeleted")
    @set:PropertyName("isDeleted")
    var isDeleted: Boolean = false,
    val deletedAt: Long? = null,
    val ttl: Timestamp? = null
)
