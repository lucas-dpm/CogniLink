package com.lucasdpm.cognilink.data.remote

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.lucasdpm.cognilink.data.model.*
import kotlinx.coroutines.tasks.await
import java.util.Date

class CogniLinkRemoteDataSource(
    private val firestore: FirebaseFirestore
) {
    private fun calculateTtl(): Timestamp {
        // Define expiração para 30 dias a partir de agora
        val thirtyDaysInMillis = 30L * 24 * 60 * 60 * 1000
        return Timestamp(Date(System.currentTimeMillis() + thirtyDaysInMillis))
    }

    suspend fun uploadDeck(deck: Deck) {
        firestore.collection("users")
            .document(deck.userId)
            .collection("decks")
            .document(deck.id)
            .set(deck)
            .await()
    }

    suspend fun uploadFlashcard(flashcard: Flashcard, userId: String) {
        firestore.collection("users")
            .document(userId)
            .collection("decks")
            .document(flashcard.deckId)
            .collection("flashcards")
            .document(flashcard.id)
            .set(flashcard)
            .await()
    }

    suspend fun uploadFlashcardStats(stats: FlashcardStats, deckId: String, userId: String) {
        firestore.collection("users")
            .document(userId)
            .collection("decks")
            .document(deckId)
            .collection("flashcards")
            .document(stats.flashcardId)
            .collection("stats")
            .document("current")
            .set(stats)
            .await()
    }

    suspend fun uploadUserStats(stats: UserStats) {
        firestore.collection("users")
            .document(stats.userId)
            .collection("stats")
            .document("global")
            .set(stats)
            .await()
    }

    suspend fun uploadStudyContext(context: StudyContext) {
        firestore.collection("users")
            .document(context.userId)
            .collection("contexts")
            .document(context.id)
            .set(context)
            .await()
    }

    // Deleções (Estratégia Tombstone para sincronização multi-dispositivo)
    suspend fun markDeckAsDeleted(deckId: String, userId: String) {
        val now = System.currentTimeMillis()
        val ttl = calculateTtl()
        firestore.collection("users")
            .document(userId)
            .collection("decks")
            .document(deckId)
            .update("isDeleted", true, "lastUpdated", now, "deletedAt", now, "ttl", ttl)
            .await()
    }

    suspend fun markFlashcardAsDeleted(flashcardId: String, deckId: String, userId: String) {
        val now = System.currentTimeMillis()
        val ttl = calculateTtl()
        firestore.collection("users")
            .document(userId)
            .collection("decks")
            .document(deckId)
            .collection("flashcards")
            .document(flashcardId)
            .update("isDeleted", true, "lastUpdated", now, "deletedAt", now, "ttl", ttl)
            .await()
    }

    suspend fun markStudyContextAsDeleted(contextId: String, userId: String) {
        val now = System.currentTimeMillis()
        val ttl = calculateTtl()
        firestore.collection("users")
            .document(userId)
            .collection("contexts")
            .document(contextId)
            .update("isDeleted", true, "lastUpdated", now, "deletedAt", now, "ttl", ttl)
            .await()
    }

    // Consultas para Download
    suspend fun getDecksUpdatedSince(userId: String, since: Long): List<Deck> {
        return firestore.collection("users")
            .document(userId)
            .collection("decks")
            .whereGreaterThan("lastUpdated", since)
            .get()
            .await()
            .toObjects(Deck::class.java)
    }

    suspend fun getFlashcardsUpdatedSince(userId: String, deckId: String, since: Long): List<Flashcard> {
        return firestore.collection("users")
            .document(userId)
            .collection("decks")
            .document(deckId)
            .collection("flashcards")
            .whereGreaterThan("lastUpdated", since)
            .get()
            .await()
            .toObjects(Flashcard::class.java)
    }

    suspend fun getFlashcardStatsUpdatedSince(userId: String, deckId: String, flashcardId: String, since: Long): FlashcardStats? {
        return firestore.collection("users")
            .document(userId)
            .collection("decks")
            .document(deckId)
            .collection("flashcards")
            .document(flashcardId)
            .collection("stats")
            .document("current")
            .get()
            .await()
            .toObject(FlashcardStats::class.java)
            ?.takeIf { it.lastUpdated > since }
    }

    suspend fun getContextsUpdatedSince(userId: String, since: Long): List<StudyContext> {
        return firestore.collection("users")
            .document(userId)
            .collection("contexts")
            .whereGreaterThan("lastUpdated", since)
            .get()
            .await()
            .toObjects(StudyContext::class.java)
    }
}
