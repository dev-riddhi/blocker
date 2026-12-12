package com.blocker.riddhiramansarkar.com.model.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.blocker.riddhiramansarkar.com.model.entity.BlockedRequestEntity
import com.blocker.riddhiramansarkar.com.model.entity.DomainBlockCount
import kotlinx.coroutines.flow.Flow

@Dao
interface BlockedRequestDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(request: BlockedRequestEntity)

    @Query("SELECT * FROM blocked_requests ORDER BY timestamp DESC LIMIT :limit")
    fun getRecentRequests(limit: Int = 100): Flow<List<BlockedRequestEntity>>

    @Query("SELECT COUNT(*) FROM blocked_requests")
    fun getTotalBlockedCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM blocked_requests WHERE timestamp >= :since")
    fun getBlockedCountSince(since: Long): Flow<Int>

    @Query("SELECT domain, COUNT(*) as count FROM blocked_requests GROUP BY domain ORDER BY count DESC LIMIT :limit")
    fun getTopBlockedDomains(limit: Int = 10): Flow<List<DomainBlockCount>>

    @Query("DELETE FROM blocked_requests")
    suspend fun clearAll()
}
