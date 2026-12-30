package com.limadd.seerr.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

/** A published version of this app on GitHub. */
@JsonClass(generateAdapter = true)
data class AppRelease(
    @param:Json(name = "tag_name") val tagName: String,
    val body: String? = null,
    val assets: List<Asset> = emptyList()
) {
    @JsonClass(generateAdapter = true)
    data class Asset(
        val name: String,
        @param:Json(name = "browser_download_url") val downloadUrl: String
    )

    val version: String get() = tagName.trimStart('v', 'V')

    val apk: Asset? get() = assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }

    /** What changed, without the part below the line, which is for people who read it on GitHub. */
    val notes: String
        get() = body.orEmpty().lineSequence().takeWhile { it.trim() != "---" }.joinToString("\n").trim()

    fun isNewerThan(installedVersion: String): Boolean {
        val released = version.toVersionParts()
        val installed = installedVersion.toVersionParts()
        for (i in 0 until maxOf(released.size, installed.size)) {
            val difference = released.getOrElse(i) { 0 } - installed.getOrElse(i) { 0 }
            if (difference != 0) return difference > 0
        }
        return false
    }

    private fun String.toVersionParts(): List<Int> =
        substringBefore("-").split(".").map { it.toIntOrNull() ?: 0 }
}
