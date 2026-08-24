package com.lucasdpm.cognilink.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.PropertyName

data class StudyContext(
    val id: String = "",
    val userId: String = "",
    val name: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val radius: Float = 0f,
    val dwellTimeMillis: Long = 0L,
    val linkedDeckIds: List<String> = emptyList(),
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
