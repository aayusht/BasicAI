package com.aayush.simpleai.llm

import com.aayush.simpleai.util.BenchmarkInfoPtr
import com.aayush.simpleai.util.ConversationPtr
import com.aayush.simpleai.util.NativeMessageCallback
import com.aayush.simpleai.util.nativeConversationCancelProcess
import com.aayush.simpleai.util.nativeConversationDelete
import com.aayush.simpleai.util.nativeConversationGetBenchmarkInfo
import com.aayush.simpleai.util.nativeConversationGetHistory
import com.aayush.simpleai.util.nativeConversationGetPreface
import com.aayush.simpleai.util.nativeConversationGetTokenCount
import com.aayush.simpleai.util.nativeConversationPrefillHistory
import com.aayush.simpleai.util.nativeConversationRenderMessageIntoString
import com.aayush.simpleai.util.nativeConversationSendMessageAsync
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.intellij.markdown.ExperimentalApi
import kotlin.coroutines.cancellation.CancellationException

/**
 * Represents a conversation with the LiteRT-LM model.
 *
 * Example usage:
 * ```kotlin
 * // Assuming 'engine' is an instance of LiteRtLm
 * val conversation = engine.createConversation()
 *
 * // Send a message and get the response.
 * val response = conversation.sendMessage("Hello world")
 *
 * // Send a message async with response chunks as Kotlin Flow.
 * conversation.sendMessageAsync("Hello world").collect { print(it) }
 *
 * // Send a message async with response chunks as a callback.
 * conversation.sendMessageAsync(
 *   "Hello world",
 *   object : MessageCallback {
 *     override fun onMessage(message: Message) {
 *       print(message) // Handle the streaming response
 *     }
 *
 *     override fun onDone() {
 *       // Done
 *     }
 *
 *     override fun onError(error: Throwable) {
 *       // Handle any errors
 *     }
 *   },
 * )
 *
 * // Close the conversation at the end to free the underlying native resource.
 * conversation.close()
 * ```
 *
 * This class is AutoCloseable, so you can use `use` block to ensure resources are released.
 *
 * @property handle The native handle to the conversation object.
 * @property toolManager The ToolManager instance to use for this conversation.
 * @property automaticToolCalling Whether to enable automatic tool calling.
 */
class Conversation(
    private val handle: ConversationPtr,
    val toolManager: ToolManager = ToolManager(),
    val automaticToolCalling: Boolean = true,
) : AutoCloseable {
    private val _isAlive = MutableStateFlow(true)

    /** Whether the conversation is alive and ready to be used, */
    val isAlive: Flow<Boolean>
        get() = _isAlive.asStateFlow()

    fun sendMessageAsync(
        message: Message,
        extraContext: Map<String, JsonElement> = emptyMap(),
    ): Flow<Message> = callbackFlow {
        checkIsAlive()

        val extraContextJsonString = JsonObject(extraContext).toString()
        val visualTokenBudget: Int? = null

        val jniCallback = JniMessageCallbackImpl(this)
        nativeConversationSendMessageAsync(
            handle,
            message.toJson().toString(),
            extraContextJsonString,
            visualTokenBudget,
            jniCallback,
        )
        awaitClose {}
    }

    private suspend fun handleToolCalls(toolCallsJsonObject: JsonObject): JsonObject {
        val toolCallsJSONArray = toolCallsJsonObject.getValue("tool_calls").jsonArray
        val toolResponsesJSONArray = buildJsonArray {
            for (toolCallElement in toolCallsJSONArray) {
                val toolCallJSONObject = toolCallElement.jsonObject
                if (!toolCallJSONObject.contains("function")) {
                    continue
                }
                val functionJSONObject = toolCallJSONObject.getValue("function").jsonObject
                val functionName = functionJSONObject.getValue("name").jsonPrimitive.content
                val arguments = functionJSONObject.getValue("arguments").jsonObject

                val result = toolManager.execute(functionName, arguments)
                val toolResponseJSONObject = buildJsonObject {
                    put("type", "tool_response")
                    put("name", functionName)
                    put("response", result)
                }
                add(toolResponseJSONObject)
            }
        }
        return buildJsonObject {
            put("role", "tool")
            put("content", toolResponsesJSONArray)
        }
    }

    private inner class JniMessageCallbackImpl(
        private val scope: ProducerScope<Message>,
    ) : NativeMessageCallback {

        /** The pending tool-call message whose tools must be executed once the turn is done. */
        private var pendingToolCalls: JsonObject? = null
        private var toolCallCount = 0

        override fun onMessage(messageJson: String) {
            val messageJsonObject = Json.parseToJsonElement(messageJson).jsonObject

            if (messageJsonObject.contains("tool_calls")) {
                if (!automaticToolCalling) {
                    scope.trySend(jsonToMessage(messageJsonObject))
                    return
                }
                if (toolCallCount >= RECURRING_TOOL_CALL_LIMIT) {
                    scope.close(
                        IllegalStateException(
                            "Exceeded recurring tool call limit of $RECURRING_TOOL_CALL_LIMIT"
                        )
                    )
                    return
                }
                toolCallCount++
                pendingToolCalls = messageJsonObject
            } else if (messageJsonObject.contains("content") or messageJsonObject.contains("channels")) {
                scope.trySend(jsonToMessage(messageJsonObject))
            }
        }

        override fun onDone() {
            val localToolCalls = pendingToolCalls
            if (localToolCalls != null) {
                pendingToolCalls = null
                // Tool execution is suspending, so run it on the flow's scope and re-send the
                // tool response through the same callback to continue the turn.
                scope.launch {
                    val toolResponse = handleToolCalls(localToolCalls)
                    nativeConversationSendMessageAsync(
                        handle,
                        toolResponse.toString(),
                        "{}",
                        null,
                        this@JniMessageCallbackImpl,
                    )
                }
            } else {
                scope.close()
            }
        }

        override fun onError(statusCode: Int, message: String) {
            if (statusCode == 1) { // StatusCode::kCancelled
                scope.close(CancellationException(message))
            } else {
                scope.close(Exception("Status Code: $statusCode. Message: $message"))
            }
        }
    }

    /**
     * Cancels any ongoing inference process.
     *
     * If there is no ongoing inference process, it is a no-op.
     *
     * @throws IllegalStateException if the session is not alive.
     */
    // b/450903294 is a pending feature request to roll the internal state back.
    fun cancelProcess() {
        checkIsAlive()
        nativeConversationCancelProcess(handle)
    }

    /**
     * Gets the benchmark info for the conversation.
     *
     * @return The benchmark info.
     * @throws IllegalStateException if the conversation is not alive.
     * @throws LiteRtLmJniException if benchmark is not enabled in the engine config.
     */
    @ExperimentalApi
    fun getBenchmarkInfo(): BenchmarkInfoPtr {
        checkIsAlive()
        return nativeConversationGetBenchmarkInfo(handle)
    }

    /**
     * Gets the number of tokens in the conversation KV Cache (prefill + decode).
     *
     * @return The number of tokens.
     * @throws IllegalStateException if the conversation is not alive.
     * @throws LiteRtLmJniException if an error occurs during the native call.
     */
    fun getTokenCount(): Int {
        checkIsAlive()
        return nativeConversationGetTokenCount(handle)
    }

    /** Returns the conversation message history (excluding the preface/system message). */
    fun getHistory(): List<Message> {
        checkIsAlive()
        val historyJsonArray = Json.parseToJsonElement(nativeConversationGetHistory(handle)).jsonArray
        return historyJsonArray.map { jsonToMessage(it.jsonObject) }
    }

    /**
     * Returns the conversation preface as a JSON object with `messages`, `tools`, and
     * `extra_context` keys.
     */
    fun getPrefaceJson(): JsonObject =
        Json.parseToJsonElement(nativeConversationGetPreface(handle)).jsonObject

    /**
     * Prefills the conversation with the given message history without triggering decode.
     *
     * Requires a prompt template that supports single-turn rendering.
     */
    fun prefillHistory(messages: List<Message>) {
        checkIsAlive()
        val messagesJson = buildJsonArray { messages.forEach { add(it.toJson()) } }
        nativeConversationPrefillHistory(handle, messagesJson.toString())
    }

    /**
     * Renders the message into a string for testing and logging.
     *
     * This function does not need to be called for actual message sending, as the `SendMessage` and
     * `SendMessageAsync` functions will handle rendering internally.
     *
     * @param message The message to render.
     * @param extraContext Optional context used for prompt template rendering.
     * @return The rendered message string.
     * @throws IllegalStateException if the conversation is not alive.
     * @throws LiteRtLmJniException if an error occurs during the native call.
     */
    @ExperimentalApi
    fun renderMessageIntoString(
        message: Message,
        extraContext: Map<String, JsonElement> = emptyMap(),
    ): String {
        checkIsAlive()
        val extraContextJsonString = JsonObject(extraContext).toString()
        return nativeConversationRenderMessageIntoString(
            handle,
            message.toJson().toString(),
            extraContextJsonString,
        )
    }

    /**
     * Closes the conversation and releases the native conversation's resources.
     *
     * @throws IllegalStateException if the conversation has already been closed.
     */
    override fun close() {
        if (_isAlive.compareAndSet(expect = true, update = false)) {
            nativeConversationDelete(handle)
        } else {
            throw IllegalStateException("Conversation is closed already.")
        }
    }

    /** Throws [IllegalStateException] if the conversation is not alive. */
    private fun checkIsAlive() {
        check(_isAlive.value) { "Conversation is not alive." }
    }

    companion object {
        /**
         * The maximum number of times the model can call tools in a single turn before an error is
         * thrown.
         */
        private const val RECURRING_TOOL_CALL_LIMIT = 25

        private fun jsonToMessage(messageJsonObject: JsonObject): Message {
            val contents = mutableListOf<Content>()

            if (messageJsonObject.contains("content")) {
                val contentsJsonArray = messageJsonObject.getValue("content").jsonArray

                for (contentElement in contentsJsonArray) {
                    val contentJsonObject = contentElement.jsonObject
                    val type = contentJsonObject.getValue("type").jsonPrimitive.content

                    if (type == "text") {
                        contents.add(Content.Text(contentJsonObject.getValue("text").jsonPrimitive.content))
                    }
                }
            }

            val toolCalls = mutableListOf<ToolCall>()
            if (messageJsonObject.contains("tool_calls")) {
                val toolCallsJsonArray = messageJsonObject.getValue("tool_calls").jsonArray
                for (toolCallElement in toolCallsJsonArray) {
                    val toolCallJsonObject = toolCallElement.jsonObject
                    if (toolCallJsonObject.contains("function")) {
                        val functionJsonObject = toolCallJsonObject.getValue("function").jsonObject
                        val functionName = functionJsonObject.getValue("name").jsonPrimitive.content
                        val arguments = functionJsonObject.getValue("arguments").jsonObject
                        toolCalls.add(ToolCall(functionName, arguments.toMap()))
                    }
                }
            }

            val channels = mutableMapOf<String, String>()
            if (messageJsonObject.contains("channels")) {
                val channelsJsonObject = messageJsonObject.getValue("channels").jsonObject
                for (key in channelsJsonObject.keys) {
                    channels[key] = channelsJsonObject.getValue(key).jsonPrimitive.content
                }
            }

            // Note: consider to parse the "role" from the messageJsonObject.
            // It seems that models can return "assistant" or "model".
            return Message.model(Contents.of(contents), toolCalls, channels)
        }
    }
}
