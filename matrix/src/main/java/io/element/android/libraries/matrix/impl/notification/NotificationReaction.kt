package io.element.android.libraries.matrix.impl.notification

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

private const val MAX_REACTION_LENGTH = 64

/**
 * The reaction of a raw m.reaction event as displayable text: the emoji itself, or the :shortcode:
 * for custom image reactions, whose key is only an mxc:// link.
 */
fun reactionFromRawEvent(rawEvent: String): String? = runCatching {
    val content = Json.parseToJsonElement(rawEvent).jsonObject["content"]?.jsonObject
    val key = content?.get("m.relates_to")?.jsonObject?.string("key")
    val text = if (key?.startsWith("mxc://") == true) {
        (content.string("com.beeper.reaction.shortcode") ?: content.string("shortcode"))
            ?.trim(':', ' ')
            ?.takeIf(String::isNotBlank)
            ?.let { ":$it:" }
    } else {
        key
    }
    text?.trim()?.takeIf { it.isNotEmpty() && it.length <= MAX_REACTION_LENGTH && '\n' !in it }
}.getOrNull()

private fun JsonObject.string(name: String): String? = get(name)?.jsonPrimitive?.contentOrNull
