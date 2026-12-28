package com.mcxtraders.polydock.bridge

/**
 * The app exposes a deliberately small set of scene-editing tools.
 * Arbitrary Python/eval is never accepted through the bridge.
 */
data class BlenderToolCall(
    val name: String,
    val arguments: Map<String, Any?> = emptyMap()
)

object BlenderToolPolicy {
    private val allowedNames = setOf(
        "scene.inspect",
        "object.create_primitive",
        "object.set_transform",
        "object.duplicate",
        "object.delete"
    )

    fun toolNames(): Set<String> = allowedNames

    /** Returns null when valid, otherwise a human-readable rejection reason. */
    fun validate(call: BlenderToolCall): String? {
        if (call.name !in allowedNames) return "Tool is not allowlisted."
        return when (call.name) {
            "scene.inspect" -> {
                if (call.arguments.isNotEmpty()) "scene.inspect accepts no arguments." else null
            }
            "object.create_primitive" -> {
                val unknown = call.arguments.keys - setOf("primitive", "name", "location")
                if (unknown.isNotEmpty()) return "Unsupported argument: ${unknown.first()}"
                val primitive = call.arguments["primitive"] as? String
                    ?: return "primitive is required."
                if (primitive !in setOf("CUBE", "UV_SPHERE", "CYLINDER", "PLANE")) {
                    return "Unsupported primitive."
                }
                val name = call.arguments["name"]
                if (name != null && (name !is String || name.length !in 1..64)) {
                    return "name must contain 1–64 characters."
                }
                validateVector(call.arguments["location"], "location", -10_000.0, 10_000.0)
            }
            "object.set_transform" -> {
                val unknown = call.arguments.keys - setOf("object_name", "location", "rotation", "scale")
                if (unknown.isNotEmpty()) return "Unsupported argument: ${unknown.first()}"
                val name = call.arguments["object_name"] as? String
                    ?: return "object_name is required."
                if (name.isBlank() || name.length > 128) return "Invalid object_name."
                if (listOf("location", "rotation", "scale").none { call.arguments.containsKey(it) }) {
                    return "At least one transform field is required."
                }
                validateVector(call.arguments["location"], "location", -10_000.0, 10_000.0)
                    ?: validateVector(call.arguments["rotation"], "rotation", -6_283.2, 6_283.2)
                    ?: validateScale(call.arguments["scale"])
            }
            "object.duplicate" -> {
                val unknown = call.arguments.keys - setOf("object_name")
                if (unknown.isNotEmpty()) return "Unsupported argument: ${unknown.first()}"
                val name = call.arguments["object_name"] as? String
                    ?: return "object_name is required."
                if (name.isBlank() || name.length > 128) "Invalid object_name." else null
            }
            "object.delete" -> {
                val unknown = call.arguments.keys - setOf("object_name", "confirm")
                if (unknown.isNotEmpty()) return "Unsupported argument: ${unknown.first()}"
                val name = call.arguments["object_name"] as? String
                    ?: return "object_name is required."
                if (name.isBlank() || name.length > 128) return "Invalid object_name."
                if (call.arguments["confirm"] != true) "Deletion requires explicit confirmation." else null
            }
            else -> "Tool is not allowlisted."
        }
    }

    private fun validateVector(value: Any?, label: String, min: Double, max: Double): String? {
        if (value == null) return null
        val values = value as? List<*> ?: return "$label must be a three-number array."
        if (values.size != 3) return "$label must contain exactly three numbers."
        val numbers = values.map {
            (it as? Number)?.toDouble() ?: return "$label must contain only numbers."
        }
        if (numbers.any { !it.isFinite() || it < min || it > max }) {
            return "$label contains an out-of-range value."
        }
        return null
    }

    private fun validateScale(value: Any?): String? {
        if (value == null) return null
        val values = value as? List<*> ?: return "scale must be a three-number array."
        if (values.size != 3) return "scale must contain exactly three numbers."
        val numbers = values.map {
            (it as? Number)?.toDouble() ?: return "scale must contain only numbers."
        }
        if (numbers.any { !it.isFinite() || it <= 0.0 || it > 1_000.0 }) {
            return "scale values must be greater than zero and at most 1000."
        }
        return null
    }
}
