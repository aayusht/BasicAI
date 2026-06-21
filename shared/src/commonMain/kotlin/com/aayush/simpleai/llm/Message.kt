package com.aayush.simpleai.llm


import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.collections.iterator
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlin.time.Clock

/** The role of the message in a conversation. */
enum class Role(val value: String) {
    SYSTEM("system"), // represent the system
    USER("user"), // represent the user
    MODEL("model"), // represent the model
    TOOL("tool"), // represent a tool response
}

/**
 * Represents a message in the conversation. A message contains a [Role], a [Content] list, and an
 * optional list of [ToolCall].
 */
@Serializable
data class Message(
    val role: Role,
    val contents: Contents = Contents.empty(),
    val toolCalls: List<ToolCall> = emptyList(),
    val channels: Map<String, String> = emptyMap(),
    val isLoading: Boolean = false,
    val timestamp: Long = Clock.System.now().toEpochMilliseconds(),
) {

    /** Convert to [JsonObject]. Used internally. */
    fun toJson() = buildJsonObject {
        put("role", role.value)
        if (contents.contents.isNotEmpty()) {
            put("content", contents.toJson())
        }
        if (toolCalls.isNotEmpty()) {
            val toolCallsJson = buildJsonArray {
                for (toolCall in toolCalls) {
                    add(toolCall.toJson())
                }
            }
            put("tool_calls", toolCallsJson)
        }
        if (channels.isNotEmpty()) {
            val channelsJson = buildJsonObject {
                for ((key, value) in channels) {
                    put(key, value)
                }
            }
            put("channels", channelsJson)
        }
    }

    /** Convert the message to a string. */
    override fun toString() = contents.toString()

    companion object {

        /** Creates a system [Message] from the given text. */
        fun system(text: String) = system(Contents.of(text))

        /** Creates a system [Message] from the given contents. */
        fun system(contents: Contents) = Message(Role.SYSTEM, contents)

        /** Creates a user [Message] from the given text. */
        fun user(text: String) = user(Contents.of(text))

        /** Creates a user [Message] from the given contents. */
        fun user(contents: Contents) = Message(Role.USER, contents)

        /** Creates a model [Message] from the given text. */
        fun model(text: String) = model(Contents.of(text))

        /** Creates a model [Message] from the given contents, tool calls, and channels. */
        fun model(
            contents: Contents = Contents.empty(),
            toolCalls: List<ToolCall> = emptyList(),
            channels: Map<String, String> = emptyMap(),
        ) = Message(Role.MODEL, contents, toolCalls, channels)

        /** Creates a tool [Message] from the given contents. */
        fun tool(contents: Contents) = Message(Role.TOOL, contents)

        /** Creates a user [Message] from a text string. */
        @Deprecated("Use factory methods like user(), model() or Contents.of().")
        fun of(text: String) = user(text)

        /** Creates a user [Message] from the array of [Content]. */
        @Deprecated("Use factory methods like user(), model() or Contents.of().")
        fun of(vararg contents: Content) = user(Contents.of(contents.toList()))

        /** Creates a user [Message] from a list of [Content]. */
        @Deprecated("Use factory methods like user(), model() or Contents.of().")
        fun of(contents: List<Content>) = user(Contents.of(contents))
    }
}

@Serializable

data class Contents(val contents: List<Content>) {
    /** Convert to [JsonObject]. Used internally. */
    internal fun toJson() = buildJsonArray {
        for (content in contents) {
            add(content.toJson())
        }
    }

    /** Convert the Contents to a string. */
    override fun toString() = contents.joinToString("")

    companion object {

        /** Creates an empty [Contents] list. */
        internal fun empty() = Contents(emptyList())

        /** Creates a [Contents] from a text string. */
        fun of(text: String) = Contents.of(Content.Text(text))

        /** Creates a [Contents] from the array of [Content]. */
        fun of(vararg contents: Content) = Contents.of(contents.toList())

        /** Creates a [Contents] from a list of [Content]. */
        fun of(contents: List<Content>) = Contents(contents)
    }
}

/** Tool call returned by the model. ToolCalls are stored in [Message.toolCalls]. */
@Serializable
data class ToolCall(val name: String, val arguments: Map<String, JsonElement>) {
    fun toJson() = buildJsonObject {
        put("type", "function")
        val functionObj = buildJsonObject {
            put("name", name)
            put("arguments", JsonObject(arguments))
        }
        put("function", functionObj)
    }
}

/** Represents a content in the [Message] of the conversation. */
@Serializable
sealed class Content {
    /** Convert to [JsonObject]. Used internally. */
    internal abstract fun toJson(): JsonObject

    /** Text. */
    @Serializable
    data class Text(val text: String) : Content() {
        override fun toJson() = buildJsonObject {
            put("type", "text")
            put("text", text)
        }

        override fun toString() = text
    }

    /** Image provided as raw bytes. */
    @OptIn(ExperimentalEncodingApi::class)
    @Serializable
    data class ImageBytes(val bytes: ByteArray) : Content() {
        override fun toJson() = buildJsonObject {
            put("type", "image")
            put("blob", Base64.encode(bytes))
        }
    }

    /** Image provided by a file. */
    @Serializable
    data class ImageFile(val absolutePath: String) : Content() {
        override fun toJson() = buildJsonObject {
            put("type", "image")
            put("path", absolutePath)
        }
    }

    /** Audio provided as raw bytes. */
    @OptIn(ExperimentalEncodingApi::class)
    @Serializable
    data class AudioBytes(val bytes: ByteArray) : Content() {
        override fun toJson() = buildJsonObject {
            put("type", "audio")
            put("blob", Base64.encode(bytes))
        }
    }

    /** Audio provided by a file. */
    @Serializable
    data class AudioFile(val absolutePath: String) : Content() {
        override fun toJson() = buildJsonObject {
            put("type", "audio")
            put("path", absolutePath)
        }
    }

    /** Tool response provided by the user when automatic tool calling is disabled. */
    @Serializable
    data class ToolResponse(val name: String, val response: JsonElement) : Content() {
        override fun toJson() = buildJsonObject {
            put("type", "tool_response")
            put("name", name)
            put("response", response)
        }
    }
}
