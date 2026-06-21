@file:Suppress("EXPECT_ACTUAL_CLASSIFIERS_ARE_IN_BETA_WARNING")
package com.aayush.simpleai.util

import com.aayush.simpleai.llm.SamplerConfig
import com.google.ai.edge.litertlm.BenchmarkInfo
import com.google.ai.edge.litertlm.LiteRtLmJni


actual class EnginePtr(val value: Long)

actual class ConversationPtr(val value: Long)

actual class BenchmarkInfoPtr(val info: BenchmarkInfo)

actual class PlatformLock {
    val lock = Any()

    actual inline fun <T> withLock(block: () -> T): T {
        return synchronized(lock) { block() }
    }
}

actual fun nativeCreateEngine(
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
): EnginePtr = EnginePtr(
    value = LiteRtLmJni.nativeCreateEngine(
        modelPath = modelPath,
        backend = backend,
        visionBackend = visionBackend,
        audioBackend = audioBackend,
        maxNumTokens = maxNumTokens,
        maxNumImages = maxNumImages,
        cacheDir = cacheDir,
        enableBenchmark = enableBenchmark,
        enableSpeculativeDecoding = enableSpeculativeDecoding,
        mainNpuNativeLibraryDir = mainNpuNativeLibraryDir,
        visionNpuNativeLibraryDir = visionNpuNativeLibraryDir,
        audioNpuNativeLibraryDir = audioNpuNativeLibraryDir,
        mainBackendNumThreads = mainBackendNumThreads,
        audioBackendNumThreads = audioBackendNumThreads
    )
)

actual fun nativeEngineDelete(engine: EnginePtr) {
    LiteRtLmJni.nativeDeleteEngine(enginePointer = engine.value)
}

actual fun nativeCreateConversation(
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
): ConversationPtr = ConversationPtr(
    value = LiteRtLmJni.nativeCreateConversation(
        enginePointer = enginePointer.value,
        samplerConfig = samplerConfig?.let {
            com.google.ai.edge.litertlm.SamplerConfig(
                topK = it.topK,
                topP = it.topP,
                temperature = it.temperature,
                seed = it.seed,
            )
        },
        messageJsonString = messageJsonString,
        toolsDescriptionJsonString = toolsDescriptionJsonString,
        channelsJsonString = channelsJsonString,
        extraContextJsonString = extraContextJsonString,
        enableConversationConstrainedDecoding = enableConversationConstrainedDecoding,
        filterChannelContentFromKvCache = filterChannelContentFromKvCache,
        overwritePromptTemplate = overwritePromptTemplate,
        loraPath = loraPath,
        audioLoraPath = audioLoraPath
    )
)

actual fun nativeConversationDelete(conversation: ConversationPtr) {
    LiteRtLmJni.nativeDeleteConversation(conversation.value)
}

actual fun nativeConversationSendMessageAsync(
    conversation: ConversationPtr,
    messageJson: String,
    extraContextJson: String,
    visualTokenBudget: Int?,
    callback: NativeMessageCallback
) {
    LiteRtLmJni.nativeSendMessageAsync(
        conversationPointer = conversation.value,
        messageJsonString = messageJson,
        extraContextJsonString = extraContextJson,
        callback = object : LiteRtLmJni.JniMessageCallback {
            override fun onDone() {
                callback.onDone()
            }

            override fun onError(statusCode: Int, message: String) {
                callback.onError(statusCode, message)
            }

            override fun onMessage(messageJsonString: String) {
                callback.onMessage(messageJsonString)
            }
        },
        visualTokenBudget = visualTokenBudget,
    )
}

actual fun nativeConversationCancelProcess(conversation: ConversationPtr) {
    LiteRtLmJni.nativeCancelProcess(conversation.value)
}

actual fun nativeConversationGetTokenCount(conversation: ConversationPtr): Int =
    LiteRtLmJni.nativeConversationGetTokenCount(conversation.value)

actual fun nativeConversationGetHistory(conversation: ConversationPtr): String =
    LiteRtLmJni.nativeConversationGetHistory(conversation.value)

actual fun nativeConversationGetPreface(conversation: ConversationPtr): String =
    LiteRtLmJni.nativeConversationGetPreface(conversation.value)


actual fun nativeConversationPrefillHistory(
    conversation: ConversationPtr,
    messagesJson: String
) {
    LiteRtLmJni.nativeConversationPrefillHistory(
        conversationPointer = conversation.value,
        messagesJsonString = messagesJson
    )
}

actual fun nativeConversationRenderMessageIntoString(
    conversation: ConversationPtr,
    messageJson: String,
    extraContextJson: String
): String = LiteRtLmJni.nativeConversationRenderMessageIntoString(
    conversationPointer = conversation.value,
    messageJsonString = messageJson,
    extraContextJsonString = extraContextJson
)


actual fun nativeConversationGetBenchmarkInfo(conversation: ConversationPtr): BenchmarkInfoPtr =
    BenchmarkInfoPtr(
        LiteRtLmJni.nativeConversationGetBenchmarkInfo(conversation.value)
    )

actual fun nativeBenchmarkInfoGetInitTimeInSecond(info: BenchmarkInfoPtr): Double =
    info.info.initTimeInSecond

actual fun nativeBenchmarkInfoGetTimeToFirstTokenInSecond(info: BenchmarkInfoPtr): Double =
    info.info.timeToFirstTokenInSecond

actual fun nativeBenchmarkInfoGetLastPrefillTokenCount(info: BenchmarkInfoPtr): Int =
    info.info.lastPrefillTokenCount

actual fun nativeBenchmarkInfoGetLastDecodeTokenCount(info: BenchmarkInfoPtr): Int =
    info.info.lastDecodeTokenCount

actual fun nativeBenchmarkInfoGetLastPrefillTokensPerSecond(info: BenchmarkInfoPtr): Double =
    info.info.lastPrefillTokensPerSecond

actual fun nativeBenchmarkInfoGetLastDecodeTokensPerSecond(info: BenchmarkInfoPtr): Double =
    info.info.lastDecodeTokensPerSecond

actual fun nativeBenchmarkInfoDelete(info: BenchmarkInfoPtr) {}