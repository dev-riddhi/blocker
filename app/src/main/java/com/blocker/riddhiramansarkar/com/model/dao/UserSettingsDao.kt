package com.blocker.riddhiramansarkar.com.model.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.blocker.riddhiramansarkar.com.model.entity.UserSettingsEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface UserSettingsDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(settings: UserSettingsEntity)

    @Query("SELECT * FROM user_settings WHERE id = 1")
    fun getSettings(): Flow<UserSettingsEntity?>

    @Query("SELECT * FROM user_settings WHERE id = 1")
    suspend fun getSettingsDirect(): UserSettingsEntity?

    @Query("UPDATE user_settings SET isVpnEnabled = :isEnabled WHERE id = 1")
    suspend fun updateVpnEnabled(isEnabled: Boolean)

    @Query("UPDATE user_settings SET themeMode = :themeMode WHERE id = 1")
    suspend fun updateThemeMode(themeMode: String)

    @Query("UPDATE user_settings SET useDynamicColor = :useDynamicColor WHERE id = 1")
    suspend fun updateUseDynamicColor(useDynamicColor: Boolean)

    @Query("UPDATE user_settings SET customDns = :customDns WHERE id = 1")
    suspend fun updateCustomDns(customDns: String)
}
