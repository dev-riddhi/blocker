package com.blocker.riddhiramansarkar.com.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.blocker.riddhiramansarkar.com.model.database.AppDatabase
import com.blocker.riddhiramansarkar.com.model.entity.BlockedRequestEntity
import com.blocker.riddhiramansarkar.com.model.repository.BlockedRequestRepository
import com.blocker.riddhiramansarkar.com.model.repository.SettingsRepository
import com.blocker.riddhiramansarkar.com.services.vpn.VpnController
import com.blocker.riddhiramansarkar.com.services.vpn.VpnState
import com.blocker.riddhiramansarkar.com.services.vpn.VpnStateHolder
import com.blocker.riddhiramansarkar.com.services.vpn.VpnStatus
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getInstance(application)
    private val blockedRepository = BlockedRequestRepository(db.blockedRequestDao())
    private val settingsRepository = SettingsRepository(db.userSettingsDao())

    val vpnState: StateFlow<VpnState> = VpnStateHolder.state

    val totalBlockedCount: StateFlow<Int> = blockedRepository.totalBlockedCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val recentRequests: StateFlow<List<BlockedRequestEntity>> = blockedRepository.recentRequests
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun toggleVpn(context: Context) {
        val currentStatus = vpnState.value.status
        viewModelScope.launch {
            if (currentStatus == VpnStatus.CONNECTED || currentStatus == VpnStatus.CONNECTING) {
                VpnController.stopVpn(context)
                settingsRepository.updateVpnEnabled(false)
            } else {
                VpnController.startVpn(context)
                settingsRepository.updateVpnEnabled(true)
            }
        }
    }

    fun isVpnPrepared(context: Context): Boolean {
        return VpnController.isPrepared(context)
    }

    fun clearHistory() {
        viewModelScope.launch {
            blockedRepository.clearHistory()
        }
    }
}
