package com.lucasdpm.cognilink.data.datebase.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "deck_context_join",
    primaryKeys = ["deckId", "contextId"],
    foreignKeys = [
        ForeignKey(
            entity = DeckEntity::class,
            parentColumns = ["id"],
            childColumns = ["deckId"],
            onDelete = ForeignKey.NO_ACTION
        ),
        ForeignKey(
            entity = StudyContextEntity::class,
            parentColumns = ["id"],
            childColumns = ["contextId"],
            onDelete = ForeignKey.NO_ACTION
        )
    ],
    indices = [
        Index(value = ["deckId"]),
        Index(value = ["contextId"])
    ]
)
data class DeckContextJoinEntity(
    val deckId: String,
    val contextId: String
)
