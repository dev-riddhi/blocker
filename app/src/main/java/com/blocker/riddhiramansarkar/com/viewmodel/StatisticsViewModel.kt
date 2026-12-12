package com.blocker.riddhiramansarkar.com.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.blocker.riddhiramansarkar.com.model.database.AppDatabase
import com.blocker.riddhiramansarkar.com.model.entity.BlockedRequestEntity
import com.blocker.riddhiramansarkar.com.model.entity.DomainBlockCount
import com.blocker.riddhiramansarkar.com.model.repository.BlockedRequestRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

class StatisticsViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getInstance(application)
    private val blockedRepository = BlockedRequestRepository(db.blockedRequestDao())

    val totalBlockedCount: StateFlow<Int> = blockedRepository.totalBlockedCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private val startOfDayMillis: Long
        get() {
            val cal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            return cal.timeInMillis
        }

    val todayBlockedCount: StateFlow<Int> = blockedRepository.getBlockedCountSince(startOfDayMillis)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val topBlockedDomains: StateFlow<List<DomainBlockCount>> = blockedRepository.getTopBlockedDomains(10)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentActivity: StateFlow<List<BlockedRequestEntity>> = blockedRepository.recentRequests
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun clearHistory() {
        viewModelScope.launch {
            blockedRepository.clearHistory()
        }
    }
}
