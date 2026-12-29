package com.mcxtraders.polydock.assets

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AssetManifestValidatorTest {
    private fun validManifest() = AssetManifest(
        schemaVersion = 1,
        assetId = "asset_001",
        displayName = "Test prop",
        format = AssetFormat.GLB,
        fileName = "test-prop.glb",
        fileSizeBytes = 1024,
        sha256 = "a".repeat(64),
        createdAtEpochMillis = 1_767_000_000_000,
        unitScaleToMeters = 1.0,
        forwardAxis = "-Z",
        upAxis = "Y",
        textureFiles = listOf("albedo.png")
    )

    @Test
    fun acceptsValidManifest() {
        assertTrue(AssetManifestValidator.validate(validManifest()).isEmpty())
    }

    @Test
    fun rejectsPathTraversalInPayloadAndTextureNames() {
        val errors = AssetManifestValidator.validate(
            validManifest().copy(fileName = "../payload.glb", textureFiles = listOf("../secret.png"))
        )
        assertTrue(errors.any { it.contains("plain file name") })
    }

    @Test
    fun rejectsMismatchedExtensionAndHash() {
        val errors = AssetManifestValidator.validate(
            validManifest().copy(fileName = "model.fbx", sha256 = "not-a-hash")
        )
        assertTrue(errors.any { it.contains("extension") })
        assertTrue(errors.any { it.contains("SHA-256") })
    }

    @Test
    fun rejectsOversizedPayloadAndInvalidAxes() {
        val errors = AssetManifestValidator.validate(
            validManifest().copy(
                fileSizeBytes = AssetManifestValidator.MAX_ASSET_BYTES + 1,
                forwardAxis = "Q",
                upAxis = "Y"
            )
        )
        assertTrue(errors.any { it.contains("512 MiB") })
        assertTrue(errors.any { it.contains("Forward axis") })
    }

    @Test
    fun rejectsDuplicateTextureReferences() {
        val errors = AssetManifestValidator.validate(
            validManifest().copy(textureFiles = listOf("albedo.png", "ALBEDO.PNG"))
        )
        assertFalse(errors.isEmpty())
        assertTrue(errors.any { it.contains("unique") })
    }

    @Test
    fun rejectsParallelForwardAndUpDimensions() {
        val errors = AssetManifestValidator.validate(
            validManifest().copy(forwardAxis = "-Y", upAxis = "Y")
        )
        assertTrue(errors.any { it.contains("different dimensions") })
    }
}
