package com.blocker.riddhiramansarkar.com.model.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "blocked_requests")
data class BlockedRequestEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val domain: String,
    val url: String,
    val requestType: String = "xmlhttprequest",
    val timestamp: Long = System.currentTimeMillis(),
    val filterListName: String = "EasyList",
    val category: String = "Ads"
)
