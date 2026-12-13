package com.stickerhub.core.backup

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ArchiveManifestV1(
    @SerialName("schema_version") val schemaVersion: Int = 1,
    @SerialName("app_version") val appVersion: String,
    val platform: String = "android",
    @SerialName("created_at") val createdAt: String,
    val counts: ManifestCounts
)

@Serializable
data class ManifestCounts(
    val assets: Int,
    val packs: Int,
    val stickers: Int,
    val collections: Int,
    val tags: Int
)

@Serializable
data class BackupTag(
    @SerialName("sticker_id") val stickerId: String,
    val tag: String
)
