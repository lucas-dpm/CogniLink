package com.lucasdpm.cognilink.domain.service

interface SyncManager {
    fun scheduleSync()
    fun scheduleQuickSync()
    suspend fun syncData()
}
