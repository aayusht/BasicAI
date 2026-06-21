package com.aayush.simpleai

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aayush.simpleai.MainViewState.MessageViewState
import com.aayush.simpleai.llm.Llm
import com.aayush.simpleai.llm.Role
import com.aayush.simpleai.util.DownloadProvider
import com.aayush.simpleai.util.DownloadState
import com.aayush.simpleai.util.Model
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okio.FileSystem
import okio.Path.Companion.toPath
import okio.SYSTEM

class MainViewModel(
    downloadProvider: DownloadProvider,
) : ViewModel() {

    // adb push the .litertlm model here, e.g.:
    //   adb push gemma-4-E4B-it.litertlm <this path>
    private val activeModel = Model.GEMMA_4_E4B_IT
//    private val activeModel = Model.GEMMA_12B_IT
    private val modelPath: String =
        "${downloadProvider.getDownloadFolder()}/${activeModel.urlSlug}"

    private val llm = Llm(modelPath)

    private val _viewState = MutableStateFlow(
        MainViewState(
            downloadState = DownloadState.LoadingFile,
            messages = emptyList(),
            isGenerating = false,
            remainingStorage = null,
            notEnoughStorage = null,
            notEnoughMemory = null,
        )
    )
    val viewState: StateFlow<MainViewState> = _viewState.asStateFlow()

    // We keep our own single, global chat instead of relying on Room or the engine.
    private val messages = mutableListOf<MessageViewState>()
    private var nextId = 0L
    private var engineReady = false

    init {
        checkModel()
    }

    /** Stub "download": just checks whether the model file has been pushed to the device. */
    fun downloadModel() {
        checkModel(reportMissingAsError = true)
    }

    private fun checkModel(reportMissingAsError: Boolean = false) {
        viewModelScope.launch(Dispatchers.IO) {
            if (FileSystem.SYSTEM.exists(modelPath.toPath())) {
                _viewState.update { it.copy(downloadState = DownloadState.Completed) }
                initializeEngine()
            } else {
                val state = if (reportMissingAsError) {
                    DownloadState.Error("Model not found. adb push it to:\n$modelPath")
                } else {
                    DownloadState.NotStarted
                }
                _viewState.update { it.copy(downloadState = state) }
            }
        }
    }

    private suspend fun initializeEngine() {
        if (engineReady) return
        try {
            llm.initialize()
            engineReady = true
        } catch (e: Exception) {
            _viewState.update {
                it.copy(downloadState = DownloadState.Error(e.message ?: "Failed to load model"))
            }
        }
    }

    fun sendMessage(prompt: String) {
        if (prompt.isBlank() || !engineReady || _viewState.value.isGenerating) return

        addMessage(MessageViewState(id = nextId++, role = Role.USER, content = prompt, isLoading = false))
        val assistantId = nextId++
        addMessage(MessageViewState(id = assistantId, role = Role.MODEL, content = "", isLoading = true))
        _viewState.update { it.copy(isGenerating = true) }

        viewModelScope.launch(Dispatchers.IO) {
            val response = StringBuilder()
            try {
                llm.generate(prompt) { token ->
                    response.append(token)
                    updateLastMessage(content = response.toString(), isLoading = false)
                }
            } catch (e: Exception) {
                updateLastMessage(content = "Error: ${e.message}", isLoading = false)
            } finally {
                _viewState.update { it.copy(isGenerating = false) }
            }
        }
    }

    /** Stub: a single global chat, so "new chat" just clears the message list. */
    fun startNewChat() {
        messages.clear()
        publishMessages()
    }

    /** Stub: chat history is not persisted in this proof of concept. */
    fun restoreChat(chatId: Long) = Unit

    /** Stub: chat history is not persisted in this proof of concept. */
    fun deleteChat(chatId: Long) = Unit

    private fun addMessage(message: MessageViewState) {
        messages.add(message)
        publishMessages()
    }

    private fun updateLastMessage(content: String, isLoading: Boolean) {
        if (messages.isEmpty()) return
        messages[messages.lastIndex] =
            messages.last().copy(markdownContent = content.trimEnd(), isLoading = isLoading)
        publishMessages()
    }

    private fun publishMessages() {
        _viewState.update { it.copy(messages = messages.toList()) }
    }

    override fun onCleared() {
        super.onCleared()
        runCatching { llm.close() }
    }
}
