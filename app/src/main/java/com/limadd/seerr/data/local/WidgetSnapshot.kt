package com.limadd.seerr.data.local

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class WidgetRequestItem(
    val id: Int,
    val title: String,
    val statusLabel: String,
    val isPending: Boolean
)

@JsonClass(generateAdapter = true)
data class WidgetSnapshot(
    val isConfigured: Boolean = false,
    val canManage: Boolean = false,
    val pendingCount: Int = 0,
    val items: List<WidgetRequestItem> = emptyList(),
    val updatedAtMillis: Long = 0L
)
