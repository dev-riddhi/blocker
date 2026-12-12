package com.blocker.riddhiramansarkar.com.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.blocker.riddhiramansarkar.com.model.database.AppDatabase
import com.blocker.riddhiramansarkar.com.model.entity.UserSettingsEntity
import com.blocker.riddhiramansarkar.com.model.repository.SettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getInstance(application)
    private val settingsRepository = SettingsRepository(db.userSettingsDao())

    val userSettings: StateFlow<UserSettingsEntity> = settingsRepository.settings
        .filterNotNull()
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            UserSettingsEntity()
        )

    fun setThemeMode(themeMode: String) {
        viewModelScope.launch {
            settingsRepository.updateThemeMode(themeMode)
        }
    }

    fun setUseDynamicColor(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.updateUseDynamicColor(enabled)
        }
    }

    fun setCustomDns(ip: String) {
        viewModelScope.launch {
            settingsRepository.updateCustomDns(ip.trim())
        }
    }

    fun setWidgetOpacity(opacity: Float) {
        viewModelScope.launch {
            val current = settingsRepository.getSettingsDirect()
            db.userSettingsDao().insertOrUpdate(current.copy(widgetOpacity = opacity.coerceIn(0.2f, 1.0f)))
            com.blocker.riddhiramansarkar.com.widget.BlockerWidgetProvider.updateAllWidgets(getApplication())
        }
    }

    fun toggleAppFilter(packageName: String, isFiltered: Boolean) {
        viewModelScope.launch {
            val current = settingsRepository.getSettingsDirect()
            val excluded = current.excludedApps
                .split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toMutableSet()
            if (isFiltered) {
                excluded.remove(packageName)
            } else {
                excluded.add(packageName)
            }
            db.userSettingsDao().insertOrUpdate(
                current.copy(excludedApps = excluded.joinToString(","))
            )
        }
    }
}
