package com.lucasdpm.cognilink.data.datebase.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "users")
data class UserEntity(
    @PrimaryKey
    val id: String,
    val name: String,
    val email: String,
    val lastUpdated: Long = System.currentTimeMillis(),
    val isSynced: Boolean = false
)
