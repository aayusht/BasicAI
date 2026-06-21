@file:Suppress("EXPECT_ACTUAL_CLASSIFIERS_ARE_IN_BETA_WARNING")
package com.aayush.simpleai.util

import com.aayush.simpleai.llm.SamplerConfig

/** Pointer to a LiteRT-LM engine */
expect class EnginePtr

/** Pointer to a LiteRT-LM conversation */
expect class ConversationPtr

/** Pointer to conversation benchmark info (iOS: CPointer<LiteRtLmBenchmarkInfo>, Android: internal state) */
expect class BenchmarkInfoPtr

// ============================================================================
// Platform Lock
// ============================================================================

/**
 * Simple non-suspending lock for critical sections across platforms.
 */
expect class PlatformLock() {
    inline fun <T> withLock(block: () -> T): T
}

enum class SamplerType(val value: Int) {
    TYPE_UNSPECIFIED(0),
    GREEDY(1),
    TOP_K(2),
    TOP_P(3)
}

/**
 * Creates a new LiteRT-LM engine.
 *
 * @param modelPath The path to the model file.
 * @param backend The backend to use for the engine. It should be the string of the corresponding
 *   value in `litert::lm::Backend`.
 * @param visionBackend The backend to use for the vision executor. If empty, vision executor will
 *   not be initialized. It should be the string of the corresponding value in
 *   `litert::lm::Backend`.
 * @param audioBackend The backend to use for the audio executor. If empty, audio executor will
 *   not be initialized. It should be the string of the corresponding value in
 *   `litert::lm::Backend`.
 * @param maxNumTokens The maximum number of tokens to be processed by the engine. When
 *   non-positive, use the engine's default.
 * @param maxNumImages The maximum number of images the model can handle. When non-positive, use
 *   the engine's default.
 * @param enableBenchmark Whether to enable benchmark mode or not.
 * @param cacheDir The directory for cache files.
 * @param enableBenchmark Whether to enable benchmark or not.
 * @param enableSpeculativeDecoding Whether to enable speculative decoding.
 * @param mainNpuNativeLibraryDir The directory for the main backend NPU libraries.
 * @param visionNpuNativeLibraryDir The directory for the vision backend NPU libraries.
 * @param audioNpuNativeLibraryDir The directory for the audio backend NPU libraries.
 * @param mainBackendNumThreads The number of threads for the main backend (CPU).
 * @param audioBackendNumThreads The number of threads for the audio backend (CPU).
 * @return A pointer to the native engine instance.
 */
expect fun nativeCreateEngine(
    modelPath: String,
    backend: String,
    visionBackend: String,
    audioBackend: String,
    maxNumTokens: Int,
    maxNumImages: Int,
    cacheDir: String,
    enableBenchmark: Boolean,
    enableSpeculativeDecoding: Boolean?,
    mainNpuNativeLibraryDir: String,
    visionNpuNativeLibraryDir: String,
    audioNpuNativeLibraryDir: String,
    mainBackendNumThreads: Int,
    audioBackendNumThreads: Int,
): EnginePtr

/**
 * Deletes a LiteRT-LM engine.
 */
expect fun nativeEngineDelete(engine: EnginePtr)

/**
 * Creates a new LiteRT-LM conversation.
 *
 * @param enginePointer A pointer to the native engine instance.
 * @param samplerConfig The sampler configuration.
 * @param systemMessageJsonString The system instruction to be used in the conversation.
 * @param toolsDescriptionJsonString A json string of a list of tool definitions (Open API json).
 *   could be used.
 * @param channelsJsonString A json string of a list of channel definitions. If null, use the
 *   default from the model or engine. If empty, channels will be disabled.
 * @param enableConversationConstrainedDecoding Whether to enable conversation constrained
 *   decoding.
 * @param filterChannelContentFromKvCache Whether to filter channel content from the KV cache.
 * @return A pointer to the native conversation instance.
 */
expect fun nativeCreateConversation(
    enginePointer: EnginePtr,
    samplerConfig: SamplerConfig?,
    messageJsonString: String,
    toolsDescriptionJsonString: String,
    channelsJsonString: String?,
    extraContextJsonString: String,
    enableConversationConstrainedDecoding: Boolean,
    filterChannelContentFromKvCache: Boolean,
    overwritePromptTemplate: String?,
    loraPath: String?,
    audioLoraPath: String?,
): ConversationPtr

/** Deletes a conversation and releases its native resources. */
expect fun nativeConversationDelete(conversation: ConversationPtr)

/**
 * Sends a message to the conversation and streams the response via [callback].
 *
 * @param messageJson The message to send, in JSON string format.
 * @param extraContextJson The extra context for template rendering, in JSON string format.
 * @param visualTokenBudget The visual token budget (Gemma4 only). Null for default.
 * @param callback Receives streaming response chunks.
 */
expect fun nativeConversationSendMessageAsync(
    conversation: ConversationPtr,
    messageJson: String,
    extraContextJson: String,
    visualTokenBudget: Int?,
    callback: NativeMessageCallback
)

/** Cancels any ongoing inference for the conversation. No-op if none is running. */
expect fun nativeConversationCancelProcess(conversation: ConversationPtr)

/** Returns the number of tokens in the conversation KV cache (prefill + decode). */
expect fun nativeConversationGetTokenCount(conversation: ConversationPtr): Int

/** Returns the conversation history (excluding the preface) as a JSON array string. */
expect fun nativeConversationGetHistory(conversation: ConversationPtr): String

/** Returns the conversation preface as a JSON object string. */
expect fun nativeConversationGetPreface(conversation: ConversationPtr): String

/** Prefills the conversation with the given message history (JSON array) without decoding. */
expect fun nativeConversationPrefillHistory(
    conversation: ConversationPtr,
    messagesJson: String
)

/**
 * Renders a message into a string according to the prompt template, for testing/logging.
 *
 * iOS ignores [extraContextJson]: the native render API only accepts the message JSON.
 */
expect fun nativeConversationRenderMessageIntoString(
    conversation: ConversationPtr,
    messageJson: String,
    extraContextJson: String
): String

/**
 * Callback for streaming conversation responses.
 *
 * Data is kept as simple strings to avoid constructing complex objects in the native layer.
 */
interface NativeMessageCallback {
    /** Called with each message chunk, in JSON string format. */
    fun onMessage(messageJson: String)

    /** Called when the message stream completes successfully. */
    fun onDone()

    /**
     * Called when an error occurs.
     *
     * @param statusCode The underlying native status code. iOS provides this best-effort, since the
     *   native C stream callback only surfaces an error message (e.g. cancellation cannot be
     *   distinguished by code).
     * @param message The error message.
     */
    fun onError(statusCode: Int, message: String)
}

// ============================================================================
// Conversation Benchmark Info Functions
// ============================================================================

/**
 * Returns the benchmark info for the conversation. Requires benchmark mode enabled on the engine.
 *
 * The caller is responsible for deleting it via nativeBenchmarkInfoDelete.
 */
expect fun nativeConversationGetBenchmarkInfo(conversation: ConversationPtr): BenchmarkInfoPtr

/** Returns the total engine + conversation initialization time in seconds. */
expect fun nativeBenchmarkInfoGetInitTimeInSecond(info: BenchmarkInfoPtr): Double

/** Returns the time to the first token in seconds. */
expect fun nativeBenchmarkInfoGetTimeToFirstTokenInSecond(info: BenchmarkInfoPtr): Double

/** Returns the token count of the last prefill turn (0 if none). iOS reads the final prefill turn. */
expect fun nativeBenchmarkInfoGetLastPrefillTokenCount(info: BenchmarkInfoPtr): Int

/** Returns the token count of the last decode turn (0 if none). iOS reads the final decode turn. */
expect fun nativeBenchmarkInfoGetLastDecodeTokenCount(info: BenchmarkInfoPtr): Int

/** Returns the tokens-per-second of the last prefill turn. iOS reads the final prefill turn. */
expect fun nativeBenchmarkInfoGetLastPrefillTokensPerSecond(info: BenchmarkInfoPtr): Double

/** Returns the tokens-per-second of the last decode turn. iOS reads the final decode turn. */
expect fun nativeBenchmarkInfoGetLastDecodeTokensPerSecond(info: BenchmarkInfoPtr): Double

/** Deletes the benchmark info. */
expect fun nativeBenchmarkInfoDelete(info: BenchmarkInfoPtr)