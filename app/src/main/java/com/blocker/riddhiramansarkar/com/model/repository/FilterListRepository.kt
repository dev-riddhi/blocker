package com.blocker.riddhiramansarkar.com.model.repository

import com.blocker.riddhiramansarkar.com.model.dao.FilterListDao
import com.blocker.riddhiramansarkar.com.model.entity.CustomRuleEntity
import com.blocker.riddhiramansarkar.com.model.entity.FilterListEntity
import kotlinx.coroutines.flow.Flow

class FilterListRepository(private val filterListDao: FilterListDao) {

    val allFilterLists: Flow<List<FilterListEntity>> = filterListDao.getAllFilterLists()
    val allCustomRules: Flow<List<CustomRuleEntity>> = filterListDao.getAllCustomRules()

    suspend fun setFilterListEnabled(id: String, isEnabled: Boolean) {
        filterListDao.setFilterListEnabled(id, isEnabled)
    }

    suspend fun addCustomRule(ruleText: String) {
        val rule = CustomRuleEntity(ruleText = ruleText.trim(), isEnabled = true)
        filterListDao.insertCustomRule(rule)
    }

    suspend fun deleteCustomRule(rule: CustomRuleEntity) {
        filterListDao.deleteCustomRule(rule)
    }

    suspend fun setCustomRuleEnabled(id: Long, isEnabled: Boolean) {
        filterListDao.setCustomRuleEnabled(id, isEnabled)
    }
}
