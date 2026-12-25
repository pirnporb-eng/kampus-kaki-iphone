package com.joe.week14.json

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

// Android has JSONObject and JSONArray built in, and the iPhone does not. These two small classes
// work the same way, so both apps save exactly the same kind of text and can sync with each other.

class JSONObject private constructor(private val values: MutableMap<String, JsonElement>) {

    constructor() : this(mutableMapOf())
    constructor(text: String) : this(Json.parseToJsonElement(text).jsonObject)
    internal constructor(json: JsonObject) : this(json.toMutableMap())

    /** A null value is left out, like on Android. */
    fun put(name: String, value: Any?): JSONObject {
        if (value == null) values.remove(name) else values[name] = toJson(value)
        return this
    }

    fun has(name: String): Boolean = name in values
    fun getString(name: String): String = values.getValue(name).jsonPrimitive.content
    fun getInt(name: String): Int = values.getValue(name).jsonPrimitive.int
    fun getDouble(name: String): Double = values.getValue(name).jsonPrimitive.double
    fun getBoolean(name: String): Boolean = values.getValue(name).jsonPrimitive.boolean
    fun getJSONArray(name: String): JSONArray = JSONArray(values.getValue(name).jsonArray)
    fun getJSONObject(name: String): JSONObject = JSONObject(values.getValue(name).jsonObject)

    // These give a normal value instead of an error when the name is missing
    fun optString(name: String, normal: String = ""): String = (values[name] as? JsonPrimitive)?.contentOrNull ?: normal
    fun optBoolean(name: String, normal: Boolean = false): Boolean = (values[name] as? JsonPrimitive)?.booleanOrNull ?: normal
    fun optJSONObject(name: String): JSONObject? = (values[name] as? JsonObject)?.let { JSONObject(it) }
    fun optJSONArray(name: String): JSONArray? = (values[name] as? JsonArray)?.let { JSONArray(it) }

    internal fun toElement(): JsonElement = JsonObject(values)
    override fun toString(): String = toElement().toString()
}

class JSONArray private constructor(private val values: MutableList<JsonElement>) {

    constructor() : this(mutableListOf<JsonElement>())
    constructor(items: Collection<Any>) : this(items.map(::toJson).toMutableList())
    internal constructor(json: JsonArray) : this(json.toList().toMutableList())

    fun put(value: Any): JSONArray {
        values += toJson(value)
        return this
    }

    fun length(): Int = values.size
    fun getString(index: Int): String = values[index].jsonPrimitive.content
    fun getJSONObject(index: Int): JSONObject = JSONObject(values[index].jsonObject)

    internal fun toElement(): JsonElement = JsonArray(values)
    override fun toString(): String = toElement().toString()
}

private fun toJson(value: Any?): JsonElement = when (value) {
    null -> JsonNull
    is JSONObject -> value.toElement()
    is JSONArray -> value.toElement()
    is String -> JsonPrimitive(value)
    is Boolean -> JsonPrimitive(value)
    is Number -> JsonPrimitive(value)
    else -> error("Cannot save this: $value")
}
