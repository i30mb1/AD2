package n7.ad2.tournaments.domain.internal

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

// The site is not strict about its data: a number may come as a text, an empty object as an empty list, anything may be null or missing.

internal fun JsonObject.obj(key: String): JsonObject? = get(key) as? JsonObject

/** The objects of a list, what is not an object is left out. */
internal fun JsonObject.list(key: String): List<JsonObject> = (get(key) as? JsonArray)?.filterIsInstance<JsonObject>().orEmpty()

internal fun JsonObject.str(key: String): String? = value(key)?.takeIf { it.isNotBlank() }

/** 0 when there is no number. */
internal fun JsonObject.long(key: String): Long = value(key)?.let { it.toLongOrNull() ?: it.toDoubleOrNull()?.toLong() } ?: 0

internal fun JsonObject.int(key: String): Int = long(key).toInt()

internal fun JsonObject.intOrNull(key: String): Int? = if (value(key) == null) null else int(key)

internal fun JsonObject.double(key: String): Double? = value(key)?.toDoubleOrNull()?.takeIf { it.isFinite() }

internal fun JsonObject.isTrue(key: String): Boolean = value(key).toBoolean()

private fun JsonObject.value(key: String): String? = (get(key) as? JsonPrimitive)?.takeIf { it !is JsonNull }?.content
