package com.mcxtraders.polydock.assets

/**
 * Portable metadata for a single exported 3D asset.
 * Describes the payload; target-engine import support is checked separately.
 */
data class AssetManifest(
    val schemaVersion: Int,
    val assetId: String,
    val displayName: String,
    val format: AssetFormat,
    val fileName: String,
    val fileSizeBytes: Long,
    val sha256: String,
    val createdAtEpochMillis: Long,
    val unitScaleToMeters: Double,
    val forwardAxis: String,
    val upAxis: String,
    val textureFiles: List<String> = emptyList()
)

enum class AssetFormat(val extension: String) {
    GLB("glb"),
    FBX("fbx"),
    OBJ("obj")
}
