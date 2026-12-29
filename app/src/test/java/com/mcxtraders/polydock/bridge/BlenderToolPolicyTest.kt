package com.mcxtraders.polydock.bridge

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class BlenderToolPolicyTest {
    @Test
    fun rejectsArbitraryPythonExecution() {
        assertNotNull(BlenderToolPolicy.validate(BlenderToolCall("python.exec", mapOf("code" to "import os"))))
    }

    @Test
    fun acceptsSupportedPrimitiveCreation() {
        assertNull(BlenderToolPolicy.validate(
            BlenderToolCall("object.create_primitive", mapOf(
                "primitive" to "CUBE",
                "name" to "Test Cube",
                "location" to listOf(0.0, 1.0, 2.0)
            ))
        ))
    }

    @Test
    fun requiresExplicitDeleteConfirmation() {
        assertEquals(
            "Deletion requires explicit confirmation.",
            BlenderToolPolicy.validate(BlenderToolCall("object.delete", mapOf("object_name" to "Cube")))
        )
    }

    @Test
    fun rejectsOutOfRangeTransform() {
        assertNotNull(BlenderToolPolicy.validate(
            BlenderToolCall("object.set_transform", mapOf(
                "object_name" to "Cube",
                "location" to listOf(0.0, Double.NaN, 0.0)
            ))
        ))
    }
}
