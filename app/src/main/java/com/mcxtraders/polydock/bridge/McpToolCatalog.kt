package com.mcxtraders.polydock.bridge

import org.json.JSONArray
import org.json.JSONObject

/** MCP tools/list payload. Schemas intentionally expose only safe, typed scene operations. */
object McpToolCatalog {
    fun asJsonArray(): JSONArray = JSONArray().apply {
        put(tool(
            "scene.inspect",
            "Inspect the active Blender scene and list object names and types.",
            objectSchema()
        ))
        put(tool(
            "object.create_primitive",
            "Create a cube, UV sphere, cylinder, or plane in the active Blender scene.",
            objectSchema(
                properties = JSONObject()
                    .put("primitive", JSONObject().put("type", "string").put("enum", JSONArray(listOf("CUBE", "UV_SPHERE", "CYLINDER", "PLANE"))))
                    .put("name", JSONObject().put("type", "string").put("maxLength", 64))
                    .put("location", vectorSchema(-10000, 10000)),
                required = listOf("primitive")
            )
        ))
        put(tool(
            "object.set_transform",
            "Set an existing object's location, Euler rotation in radians, and/or positive scale.",
            objectSchema(
                properties = JSONObject()
                    .put("object_name", JSONObject().put("type", "string").put("maxLength", 128))
                    .put("location", vectorSchema(-10000, 10000))
                    .put("rotation", vectorSchema(-6283.2, 6283.2))
                    .put("scale", vectorSchema(0.000001, 1000)),
                required = listOf("object_name")
            )
        ))
        put(tool(
            "object.duplicate",
            "Duplicate an existing object and offset the copy by one Blender unit on X.",
            objectSchema(
                properties = JSONObject().put("object_name", JSONObject().put("type", "string").put("maxLength", 128)),
                required = listOf("object_name")
            )
        ))
        put(tool(
            "object.delete",
            "Delete an object. This destructive operation requires confirm=true.",
            objectSchema(
                properties = JSONObject()
                    .put("object_name", JSONObject().put("type", "string").put("maxLength", 128))
                    .put("confirm", JSONObject().put("type", "boolean").put("const", true)),
                required = listOf("object_name", "confirm")
            )
        ))
    }

    private fun tool(name: String, description: String, inputSchema: JSONObject): JSONObject =
        JSONObject()
            .put("name", name)
            .put("description", description)
            .put("inputSchema", inputSchema)

    private fun objectSchema(
        properties: JSONObject = JSONObject(),
        required: List<String> = emptyList()
    ): JSONObject = JSONObject()
        .put("type", "object")
        .put("properties", properties)
        .put("required", JSONArray(required))
        .put("additionalProperties", false)

    private fun vectorSchema(min: Number, max: Number): JSONObject =
        JSONObject()
            .put("type", "array")
            .put("items", JSONObject().put("type", "number").put("minimum", min).put("maximum", max))
            .put("minItems", 3)
            .put("maxItems", 3)
}
