package com.blocker.riddhiramansarkar.com.model.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_settings")
data class UserSettingsEntity(
    @PrimaryKey
    val id: Int = 1,
    val isVpnEnabled: Boolean = false,
    val themeMode: String = "system", // "system", "light", "dark"
    val useDynamicColor: Boolean = true,
    val customDns: String = "1.1.1.1",
    val autoStartOnBoot: Boolean = false,
    val showNotification: Boolean = true,
    val includedApps: String = "",
    val widgetOpacity: Float = 1.0f
)
