package com.blocker.riddhiramansarkar.com.model.repository

import com.blocker.riddhiramansarkar.com.model.dao.BlockedRequestDao
import com.blocker.riddhiramansarkar.com.model.entity.BlockedRequestEntity
import com.blocker.riddhiramansarkar.com.model.entity.DomainBlockCount
import kotlinx.coroutines.flow.Flow

class BlockedRequestRepository(private val blockedRequestDao: BlockedRequestDao) {

    val recentRequests: Flow<List<BlockedRequestEntity>> = blockedRequestDao.getRecentRequests(100)
    val totalBlockedCount: Flow<Int> = blockedRequestDao.getTotalBlockedCount()

    fun getBlockedCountSince(since: Long): Flow<Int> =
        blockedRequestDao.getBlockedCountSince(since)

    fun getTopBlockedDomains(limit: Int = 10): Flow<List<DomainBlockCount>> =
        blockedRequestDao.getTopBlockedDomains(limit)

    suspend fun logBlockedRequest(
        domain: String,
        url: String,
        requestType: String = "xmlhttprequest",
        filterListName: String = "EasyList",
        category: String = "Ads"
    ) {
        val entity = BlockedRequestEntity(
            domain = domain,
            url = url,
            requestType = requestType,
            filterListName = filterListName,
            category = category
        )
        blockedRequestDao.insert(entity)
    }

    suspend fun clearHistory() {
        blockedRequestDao.clearAll()
    }
}
