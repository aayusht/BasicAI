package com.aayush.simpleai.llm

import basicai.shared.generated.resources.Res
import com.aayush.simpleai.llm.Message
import kotlinx.coroutines.flow.collect
import kotlin.toString

/**
 * Minimal cross-platform wrapper around the LiteRT-LM engine.
 *
 * Only the Android actual is functional for now; iOS is a stub.
 */
class Llm(private val modelPath: String) {

    private var engine: Engine? = null
    private var conversation: Conversation? = null

    suspend fun initialize() {
        val createdEngine = Engine(
            EngineConfig(modelPath = modelPath, backend = Backend.GPU(), maxNumTokens = 4192)
        )
        engine = createdEngine
        conversation = createdEngine.createConversation(
            conversationConfig = ConversationConfig(
                systemInstruction = Contents(
                    listOf(
                        Content.Text(Res.readBytes("files/system_prompt.md").decodeToString())
                    )
                ),
                tools = listOf(WebSearchTool())
            )
        )
    }

    suspend fun generate(prompt: String, onToken: (String) -> Unit) {
        val conv = conversation ?: error("LLM is not initialized")
        conv.sendMessageAsync(Message.user(prompt)).collect { chunk ->
            onToken(chunk.toString())
        }
    }

    fun close() {
        runCatching { conversation?.close() }
        runCatching { engine?.close() }
        conversation = null
        engine = null
    }
}
