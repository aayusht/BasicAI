/*
 * Copyright 2025 Google LLC
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.aayush.simpleai.llm

import com.aayush.simpleai.util.EnginePtr
import com.aayush.simpleai.util.PlatformLock
import com.aayush.simpleai.util.nativeCreateConversation
import com.aayush.simpleai.util.nativeCreateEngine
import com.aayush.simpleai.util.nativeEngineDelete
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray

/**
 * Manages the lifecycle of a LiteRT-LM engine, providing an interface for interacting with the
 * underlying native library.
 *
 * Example usage:
 * ```
 * val config = EngineConfig(modelPath = "...")
 * val engine = Engine(config)
 * engine.initialize()
 * ...
 * engine.close()
 * ```
 *
 * @param engineConfig The configuration for the engine.
 */
class Engine(val engineConfig: EngineConfig) : AutoCloseable {
    // A lock to protect access to the engine's state and native handle.
    private val lock = PlatformLock()


    /**
     * The native handle to the LiteRT-LM engine. A non-null value indicates an initialized engine.
     */
    private val handle: EnginePtr

    private var isClosed: Boolean = true

    /**
     * Initializes the native LiteRT-LM engine.
     *
     * **Note:** This operation can take a significant amount of time (e.g., 10 seconds) depending on
     * the model size and device hardware. It is strongly recommended to call this method on a
     * background thread to avoid blocking the main thread.
     *
     * @throws IllegalStateException if the engine has already been initialized.
     */
    init {
        check(isClosed) { "Engine is already initialized." }

        val mainBackendNumThreads =
            (engineConfig.backend as? Backend.CPU)
                ?.let { it.threadCount }
                ?.let { if (it > 0) it else -1 } ?: -1
        val audioBackendNumThreads =
            (engineConfig.audioBackend as? Backend.CPU)
                ?.let { it.threadCount }
                ?.let { if (it > 0) it else -1 } ?: -1

        handle = nativeCreateEngine(
            modelPath = engineConfig.modelPath,
            backend = engineConfig.backend.name,
            // convert the null value to "" to avoid passing nullable object in JNI.
            visionBackend = engineConfig.visionBackend?.name ?: "",
            audioBackend = engineConfig.audioBackend?.name ?: "",
            // convert the null value to -1 to avoid passing nullable object in JNI.
            maxNumTokens = engineConfig.maxNumTokens ?: -1,
            maxNumImages = engineConfig.maxNumImages ?: -1,
            cacheDir = engineConfig.cacheDir ?: "",
            enableBenchmark = false,
            enableSpeculativeDecoding = true,
            mainNpuNativeLibraryDir = (engineConfig.backend as? Backend.NPU)?.nativeLibraryDir ?: "",
            visionNpuNativeLibraryDir = (engineConfig.visionBackend as? Backend.NPU)?.nativeLibraryDir ?: "",
            audioNpuNativeLibraryDir = (engineConfig.audioBackend as? Backend.NPU)?.nativeLibraryDir ?: "",
            mainBackendNumThreads = mainBackendNumThreads,
            audioBackendNumThreads = audioBackendNumThreads,
        )
        isClosed = false
    }

    /**
     * Closes the engine and releases the native LiteRT-LM engine's resources.
     *
     * @throws IllegalStateException if the engine is not initialized.
     */
    override fun close() {
        lock.withLock {
            checkInitialized()

            // Using !! is okay. Checked initialization already.
            nativeEngineDelete(handle)
            isClosed = true
        }
    }

    /**
     * Creates a new [Conversation] from the initialized engine.
     *
     * @param conversationConfig The configuration for the conversation.
     * @return A new [Conversation] instance.
     * @throws IllegalStateException
     */
    fun createConversation(
        conversationConfig: ConversationConfig = ConversationConfig()
    ): Conversation {
        lock.withLock {
            checkInitialized()

            val toolManager = ToolManager(conversationConfig.tools)
            val messagesJson = buildJsonArray {
                conversationConfig.systemInstruction?.let { add(Message(Role.SYSTEM, it).toJson()) }

                for (message in conversationConfig.initialMessages) {
                    add(message.toJson())
                }
            }

            // Convert the channels to a JSON array, if provided.
            // If `channels` is null, the `Conversation` uses the default from the
            // `LlmMetadata` or the model type.
            // If channels is empty, channels will be disabled.
            val channelsJson = conversationConfig.channels?.let { channels ->
                buildJsonArray {
                    for (channel in channels) {
                        add(channel.toJson())
                    }
                }
            }

            return Conversation(
                handle = nativeCreateConversation(
                    enginePointer = handle,
                    samplerConfig = conversationConfig.samplerConfig,
                    messageJsonString = messagesJson.toString(),
                    toolsDescriptionJsonString = toolManager.getToolsDescription().toString(),
                    channelsJsonString = channelsJson?.toString(),
                    extraContextJsonString = JsonObject(conversationConfig.extraContext).toString(),
                    enableConversationConstrainedDecoding = true,
                    filterChannelContentFromKvCache = true, // whether to filter reasoning from kv cache
                    overwritePromptTemplate = null,
                    loraPath = conversationConfig.loraConfig?.loraPath,
                    audioLoraPath = conversationConfig.loraConfig?.audioLoraPath,
                ),
                toolManager = toolManager,
                automaticToolCalling = conversationConfig.automaticToolCalling,
            )
        }
    }

    /** Throws [IllegalStateException] if the engine is not initialized. */
    private fun checkInitialized() {
        check(!isClosed) { "Engine is not initialized." }
    }
}
