package com.lucasdpm.cognilink.data.service

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.google.firebase.auth.FirebaseAuth
import com.lucasdpm.cognilink.data.datebase.dao.*
import com.lucasdpm.cognilink.data.datebase.entities.*
import com.lucasdpm.cognilink.data.mappers.toDomain
import com.lucasdpm.cognilink.data.mappers.toEntity
import com.lucasdpm.cognilink.data.remote.CogniLinkRemoteDataSource
import com.lucasdpm.cognilink.domain.repository.NetworkMonitor
import kotlinx.coroutines.flow.first
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

class SyncWorker(
    context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams), KoinComponent {

    private val remoteDataSource: CogniLinkRemoteDataSource by inject()
    private val deckDao: DeckDao by inject()
    private val flashcardDao: FlashcardDao by inject()
    private val flashcardStatsDao: FlashcardStatsDao by inject()
    private val studyContextDao: StudyContextDao by inject()
    private val userStatsDao: UserStatsDao by inject()
    private val auth: FirebaseAuth by inject()
    private val networkMonitor: NetworkMonitor by inject()

    override suspend fun doWork(): Result {
        if (!networkMonitor.isOnline()) return Result.retry()
        val userId = auth.currentUser?.uid ?: return Result.failure()

        return try {
            // 1. Upload mudanças locais para a nuvem
            uploadLocalChanges(userId)
            
            // 2. Download mudanças da nuvem para o local
            downloadRemoteChanges(userId)
            
            Result.success()
        } catch (e: Exception) {
            Log.e("SyncWorker", "Error during sync", e)
            Result.retry()
        }
    }

    private suspend fun uploadLocalChanges(userId: String) {
        syncFlashcardStatsUpload()
        syncFlashcardsUpload()
        syncDecksUpload()
        syncUserStatsUpload()
        syncStudyContextsUpload()
    }

    private suspend fun downloadRemoteChanges(userId: String) {
        Log.d("SyncWorker", "Iniciando downloadRemoteChanges para userId: $userId")
        // Obter o timestamp da última atualização local para buscar apenas o que mudou
        val localDecks = deckDao.getAllDecks().first()
        val lastDeckUpdate = if (localDecks.isEmpty()) 0L else localDecks.maxOf { it.lastUpdated }
        
        val remoteDecks = remoteDataSource.getDecksUpdatedSince(userId, lastDeckUpdate)
        Log.d("SyncWorker", "Encontrados ${remoteDecks.size} decks remotos atualizados")

        remoteDecks.forEach { deck ->
            if (deck.isDeleted) {
                deckDao.deleteDeckById(deck.id)
            } else {
                deckDao.upsertDeck(deck.toEntity().copy(isSynced = true))
                
                // Buscar flashcards para este deck
                val localFlashcards = flashcardDao.getFlashcardForDeckById(deck.id).first()
                val lastFlashcardUpdate = if (localFlashcards.isEmpty()) 0L else localFlashcards.maxOf { it.flashcard.lastUpdated }
                
                val remoteFlashcards = remoteDataSource.getFlashcardsUpdatedSince(userId, deck.id, lastFlashcardUpdate)

                remoteFlashcards.forEach { flashcard ->
                    if (flashcard.isDeleted) {
                        flashcardDao.deleteFlashcardById(flashcard.id)
                    } else {
                        flashcardDao.upsertFlashcard(flashcard.toEntity().copy(isSynced = true))
                        
                        // Buscar estatísticas do flashcard
                        val localStats = flashcardStatsDao.getFlashcardStatsById(flashcard.id).first()
                        val remoteStats = remoteDataSource.getFlashcardStatsUpdatedSince(
                            userId, deck.id, flashcard.id, localStats?.lastUpdated ?: 0L
                        )
                        remoteStats?.let {
                            flashcardStatsDao.insertFlashcardStats(it.toEntity().copy(isSynced = true))
                        }
                    }
                }
            }
        }
        
        // Sincronizar Contextos de Estudo (Download)
        val localContexts = studyContextDao.getAllContexts().first()
        val lastContextUpdate = if (localContexts.isEmpty()) 0L else localContexts.maxOf { it.lastUpdated }

        val remoteContexts = remoteDataSource.getContextsUpdatedSince(userId, lastContextUpdate)
        Log.d("SyncWorker", "Encontrados ${remoteContexts.size} contextos remotos atualizados")

        remoteContexts.forEach { context ->
            if (context.isDeleted) {
                studyContextDao.deleteContextById(context.id)
            } else {
                studyContextDao.upsertContext(context.toEntity().copy(isSynced = true))
                // Reconstrói os vínculos muitos-para-muitos a partir da lista vinda da nuvem
                // Como agora usamos NO_ACTION, podemos inserir sem medo de duplicidade ou perda por cascade
                context.linkedDeckIds.forEach { deckId ->
                    studyContextDao.insertDeckContextJoin(DeckContextJoinEntity(deckId, context.id))
                }
            }
        }
    }

    private suspend fun syncDecksUpload() {
        val unsyncedDecks = deckDao.getUnsyncedDecks()
        unsyncedDecks.forEach { deckEntity ->
            if (deckEntity.isDeleted) {
                remoteDataSource.markDeckAsDeleted(deckEntity.id, deckEntity.userId)
                deckDao.deleteDeckById(deckEntity.id)
            } else {
                remoteDataSource.uploadDeck(deckEntity.toDomain())
                deckDao.markDecksAsSynced(listOf(deckEntity.id))
            }
        }
    }

    private suspend fun syncFlashcardsUpload() {
        val unsyncedFlashcards = flashcardDao.getUnsyncedFlashcards()
        unsyncedFlashcards.forEach { flashcardEntity ->
            val deck = deckDao.getDeckById(flashcardEntity.deckId).first()
            if (deck != null) {
                if (flashcardEntity.isDeleted) {
                    remoteDataSource.markFlashcardAsDeleted(flashcardEntity.id, flashcardEntity.deckId, deck.userId)
                    flashcardDao.deleteFlashcardById(flashcardEntity.id)
                } else {
                    remoteDataSource.uploadFlashcard(flashcardEntity.toDomain(), deck.userId)
                    flashcardDao.markFlashcardsAsSynced(listOf(flashcardEntity.id))
                }
            }
        }
    }

    private suspend fun syncFlashcardStatsUpload() {
        val unsyncedStats = flashcardStatsDao.getUnsyncedFlashcardStats()
        unsyncedStats.forEach { statsEntity ->
            val flashcard = flashcardDao.getFlashcardById(statsEntity.flashcardId)
            val deck = flashcard?.flashcard?.deckId?.let { deckDao.getDeckById(it).first() }
            if (deck != null) {
                // Se o flashcard ou o deck estiverem marcados para exclusão, as stats serão removidas por cascata ou ignoradas
                if (flashcard.flashcard.isDeleted || deck.isDeleted) return@forEach

                remoteDataSource.uploadFlashcardStats(statsEntity.toDomain(), deck.id, deck.userId)
                flashcardStatsDao.markFlashcardStatsAsSynced(listOf(statsEntity.flashcardId))
            }
        }
    }

    private suspend fun syncUserStatsUpload() {
        val unsyncedUserStats = userStatsDao.getUnsyncedUserStats()
        unsyncedUserStats.forEach { statsEntity ->
            remoteDataSource.uploadUserStats(statsEntity.toDomain())
            userStatsDao.markUserStatsAsSynced(listOf(statsEntity.userId))
        }
    }

    private suspend fun syncStudyContextsUpload() {
        val unsyncedContexts = studyContextDao.getUnsyncedContexts()
        unsyncedContexts.forEach { contextEntity ->
            if (contextEntity.isDeleted) {
                remoteDataSource.markStudyContextAsDeleted(contextEntity.id, contextEntity.userId)
                studyContextDao.deleteContext(contextEntity)
            } else {
                // Busca os decks vinculados para enviar a lista completa ao Firestore
                val linkedDecks = studyContextDao.getDecksForContext(contextEntity.id).first()
                val contextDomain = contextEntity.toDomain(linkedDeckIds = linkedDecks.map { it.id })
                
                remoteDataSource.uploadStudyContext(contextDomain)
                studyContextDao.markContextsAsSynced(listOf(contextEntity.id))
            }
        }
    }
}
