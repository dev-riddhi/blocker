package com.blocker.riddhiramansarkar.com.model.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.blocker.riddhiramansarkar.com.model.entity.CustomRuleEntity
import com.blocker.riddhiramansarkar.com.model.entity.FilterListEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FilterListDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateFilterList(filterList: FilterListEntity)

    @Query("SELECT * FROM filter_lists")
    fun getAllFilterLists(): Flow<List<FilterListEntity>>

    @Query("UPDATE filter_lists SET isEnabled = :isEnabled WHERE id = :id")
    suspend fun setFilterListEnabled(id: String, isEnabled: Boolean)

    @Query("SELECT * FROM custom_rules ORDER BY addedTimestamp DESC")
    fun getAllCustomRules(): Flow<List<CustomRuleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomRule(rule: CustomRuleEntity)

    @Delete
    suspend fun deleteCustomRule(rule: CustomRuleEntity)

    @Query("UPDATE custom_rules SET isEnabled = :isEnabled WHERE id = :id")
    suspend fun setCustomRuleEnabled(id: Long, isEnabled: Boolean)
}
