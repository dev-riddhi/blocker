package com.blocker.riddhiramansarkar.com.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.blocker.riddhiramansarkar.com.services.adblock.AdBlockEngineWrapper
import com.blocker.riddhiramansarkar.com.model.database.AppDatabase
import com.blocker.riddhiramansarkar.com.model.entity.CustomRuleEntity
import com.blocker.riddhiramansarkar.com.model.entity.FilterListEntity
import com.blocker.riddhiramansarkar.com.model.repository.FilterListRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class FilterListViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getInstance(application)
    private val filterListRepository = FilterListRepository(db.filterListDao())
    private val adBlockEngine = AdBlockEngineWrapper.getInstance()

    val filterLists: StateFlow<List<FilterListEntity>> = filterListRepository.allFilterLists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customRules: StateFlow<List<CustomRuleEntity>> = filterListRepository.allCustomRules
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun toggleFilterList(id: String, isEnabled: Boolean) {
        viewModelScope.launch {
            filterListRepository.setFilterListEnabled(id, isEnabled)
        }
    }

    fun addCustomRule(ruleText: String) {
        if (ruleText.isBlank()) return
        viewModelScope.launch {
            filterListRepository.addCustomRule(ruleText)
            adBlockEngine.addCustomRule(ruleText)
        }
    }

    fun deleteCustomRule(rule: CustomRuleEntity) {
        viewModelScope.launch {
            filterListRepository.deleteCustomRule(rule)
            adBlockEngine.removeCustomRule(rule.ruleText)
        }
    }

    fun toggleCustomRule(id: Long, ruleText: String, isEnabled: Boolean) {
        viewModelScope.launch {
            filterListRepository.setCustomRuleEnabled(id, isEnabled)
            if (isEnabled) {
                adBlockEngine.addCustomRule(ruleText)
            } else {
                adBlockEngine.removeCustomRule(ruleText)
            }
        }
    }
}
