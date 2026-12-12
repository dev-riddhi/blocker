package com.blocker.riddhiramansarkar.com.services.vpn

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class VpnStatus {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    STOPPING,
    ERROR
}

data class VpnState(
    val status: VpnStatus = VpnStatus.DISCONNECTED,
    val blockedCount: Int = 0,
    val activeTimeMillis: Long = 0L,
    val errorMessage: String? = null
)

object VpnStateHolder {
    private val _state = MutableStateFlow(VpnState())
    val state: StateFlow<VpnState> = _state.asStateFlow()

    fun updateStatus(status: VpnStatus, errorMessage: String? = null) {
        _state.value = _state.value.copy(
            status = status,
            errorMessage = errorMessage
        )
    }

    fun incrementBlockedCount() {
        _state.value = _state.value.copy(
            blockedCount = _state.value.blockedCount + 1
        )
    }

    fun setBlockedCount(count: Int) {
        _state.value = _state.value.copy(blockedCount = count)
    }
}
