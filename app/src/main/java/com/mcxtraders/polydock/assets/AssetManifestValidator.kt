package com.mcxtraders.polydock.assets

/**
 * Validates manifest metadata before PolyDock copies or hands an asset to an engine.
 * Payload parsing and engine import are separate stages.
 */
object AssetManifestValidator {
    const val MAX_ASSET_BYTES: Long = 512L * 1024L * 1024L
    private val idPattern = Regex("^[A-Za-z0-9_-]{1,64}$")
    private val sha256Pattern = Regex("^[a-fA-F0-9]{64}$")
    private val axisPattern = Regex("^-?[XYZ]$")

    fun validate(manifest: AssetManifest): List<String> {
        val errors = mutableListOf<String>()

        if (manifest.schemaVersion != 1) errors += "Unsupported manifest schema version."
        if (!idPattern.matches(manifest.assetId)) errors += "Asset ID must contain 1-64 letters, numbers, '_' or '-'."
        if (manifest.displayName.isBlank() || manifest.displayName.length > 128) {
            errors += "Display name must contain 1-128 characters."
        }
        if (!isSafeFileName(manifest.fileName)) errors += "Asset file name must be a plain file name."
        if (!manifest.fileName.substringAfterLast('.', "").equals(manifest.format.extension, ignoreCase = true)) {
            errors += "File extension does not match the declared asset format."
        }
        if (manifest.fileSizeBytes !in 1..MAX_ASSET_BYTES) errors += "Asset size must be between 1 byte and 512 MiB."
        if (!sha256Pattern.matches(manifest.sha256)) errors += "SHA-256 must be exactly 64 hexadecimal characters."
        if (manifest.createdAtEpochMillis <= 0L) errors += "Creation timestamp must be positive."
        if (!manifest.unitScaleToMeters.isFinite() || manifest.unitScaleToMeters !in 0.000001..1_000_000.0) {
            errors += "Unit scale must be finite and within the supported range."
        }

        val forward = manifest.forwardAxis.uppercase()
        val up = manifest.upAxis.uppercase()
        if (!axisPattern.matches(forward)) errors += "Forward axis must be X, Y, Z, -X, -Y or -Z."
        if (!axisPattern.matches(up)) errors += "Up axis must be X, Y, Z, -X, -Y or -Z."
        if (axisPattern.matches(forward) && axisPattern.matches(up) && forward.last() == up.last()) {
            errors += "Forward and up axes must use different dimensions."
        }

        if (manifest.textureFiles.size > 256) errors += "A manifest may reference at most 256 texture files."
        val seenTextures = mutableSetOf<String>()
        manifest.textureFiles.forEach { texture ->
            if (!isSafeFileName(texture)) errors += "Texture references must be plain file names."
            if (!seenTextures.add(texture.lowercase())) errors += "Texture references must be unique."
        }
        if (manifest.fileName in manifest.textureFiles) errors += "The asset payload cannot also be listed as a texture."

        return errors.distinct()
    }

    fun isValid(manifest: AssetManifest): Boolean = validate(manifest).isEmpty()

    private fun isSafeFileName(value: String): Boolean =
        value.isNotBlank() &&
            value.length <= 255 &&
            value != "." &&
            value != ".." &&
            '/' !in value &&
            '\\' !in value &&
            value.none { it.isISOControl() }
}
