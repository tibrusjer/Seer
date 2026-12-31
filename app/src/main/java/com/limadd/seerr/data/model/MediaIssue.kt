package com.limadd.seerr.data.model

import com.squareup.moshi.JsonClass

enum class IssueType(val code: Int, val label: String) {
    VIDEO(1, "Video"),
    AUDIO(2, "Audio"),
    SUBTITLES(3, "Subtitles"),
    OTHER(4, "Other")
}

@JsonClass(generateAdapter = true)
data class MediaIssueCreateRequest(
    val issueType: Int,
    val message: String,
    val mediaId: Int
)
