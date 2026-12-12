package com.blocker.riddhiramansarkar.com.model.repository

import com.blocker.riddhiramansarkar.com.model.dao.UserSettingsDao
import com.blocker.riddhiramansarkar.com.model.entity.UserSettingsEntity
import kotlinx.coroutines.flow.Flow

class SettingsRepository(private val userSettingsDao: UserSettingsDao) {

    val settings: Flow<UserSettingsEntity?> = userSettingsDao.getSettings()

    suspend fun getSettingsDirect(): UserSettingsEntity {
        return userSettingsDao.getSettingsDirect() ?: UserSettingsEntity().also {
            userSettingsDao.insertOrUpdate(it)
        }
    }

    suspend fun updateVpnEnabled(isEnabled: Boolean) {
        userSettingsDao.updateVpnEnabled(isEnabled)
    }

    suspend fun updateThemeMode(themeMode: String) {
        userSettingsDao.updateThemeMode(themeMode)
    }

    suspend fun updateUseDynamicColor(useDynamicColor: Boolean) {
        userSettingsDao.updateUseDynamicColor(useDynamicColor)
    }

    suspend fun updateCustomDns(customDns: String) {
        userSettingsDao.updateCustomDns(customDns)
    }

    suspend fun saveSettings(settings: UserSettingsEntity) {
        userSettingsDao.insertOrUpdate(settings)
    }
}
