package com.blocker.riddhiramansarkar.com.model.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "filter_lists")
data class FilterListEntity(
    @PrimaryKey
    val id: String,
    val name: String,
    val description: String,
    val ruleCount: Int,
    val isEnabled: Boolean = true,
    val isCustom: Boolean = false,
    val url: String = "",
    val lastUpdated: Long = System.currentTimeMillis()
)
