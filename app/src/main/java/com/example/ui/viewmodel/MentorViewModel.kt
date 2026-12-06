package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.NeuralMentorRepository
import com.example.data.model.ChatMessage
import com.example.data.model.MissionStep
import com.example.data.model.MissionUnit
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

sealed interface MentorUiState {
    data object Idle : MentorUiState
    data object Loading : MentorUiState
    data object Streaming : MentorUiState
    data class Error(val message: String) : MentorUiState
}

class MentorViewModel(
    private val aiRepository: NeuralMentorRepository = NeuralMentorRepository()
) : ViewModel() {

    private val _messages = MutableStateFlow(
        listOf(
            ChatMessage(
                id = "welcome",
                isUser = false,
                text = "Neural Mentor online. Ask me about nmap, curl, sqlmap, defensive fixes, or your active mission step (English or فارسی)."
            )
        )
    )
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _uiState = MutableStateFlow<MentorUiState>(MentorUiState.Idle)
    val uiState: StateFlow<MentorUiState> = _uiState.asStateFlow()

    private val _quickHintState = MutableStateFlow<MentorUiState>(MentorUiState.Idle)
    val quickHintState: StateFlow<MentorUiState> = _quickHintState.asStateFlow()

    private val _quickHintText = MutableStateFlow("")
    val quickHintText: StateFlow<String> = _quickHintText.asStateFlow()

    private val chatHistory = mutableListOf<Content>()

    fun sendMessage(userText: String) {
        val trimmed = userText.trim()
        if (trimmed.isEmpty() || _uiState.value == MentorUiState.Loading || _uiState.value == MentorUiState.Streaming) {
            return
        }

        val userMsgId = UUID.randomUUID().toString()
        val aiMsgId = UUID.randomUUID().toString()

        _messages.update {
            it + ChatMessage(id = userMsgId, isUser = true, text = trimmed) +
                ChatMessage(id = aiMsgId, isUser = false, text = "", isStreaming = true)
        }
        _uiState.value = MentorUiState.Loading

        viewModelScope.launch {
            try {
                val reply = aiRepository.sendChatTurnStreaming(
                    history = chatHistory.toList(),
                    userMessage = trimmed
                ) { partial ->
                    _uiState.value = MentorUiState.Streaming
                    _messages.update { list ->
                        list.map { msg ->
                            if (msg.id == aiMsgId) msg.copy(text = partial, isStreaming = true) else msg
                        }
                    }
                }

                if (reply.isNotBlank()) {
                    chatHistory.add(content("user") { text(trimmed) })
                    chatHistory.add(content("model") { text(reply) })
                    _messages.update { list ->
                        list.map { msg ->
                            if (msg.id == aiMsgId) msg.copy(text = reply, isStreaming = false) else msg
                        }
                    }
                    _uiState.value = MentorUiState.Idle
                } else {
                    _messages.update { list -> list.filterNot { it.id == aiMsgId } }
                    _uiState.value = MentorUiState.Error("Neural Mentor returned an empty response.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Mentor streaming timed out", e)
                _messages.update { list -> list.filterNot { it.id == aiMsgId && it.text.isBlank() } }
                _uiState.value = MentorUiState.Error("Connection timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Mentor generation failed", e)
                _messages.update { list -> list.filterNot { it.id == aiMsgId && it.text.isBlank() } }
                _uiState.value = MentorUiState.Error(
                    e.localizedMessage ?: "Failed to reach Neural Mentor."
                )
            }
        }
    }

    fun explainMissionStep(mission: MissionUnit, step: MissionStep) {
        _quickHintState.value = MentorUiState.Loading
        _quickHintText.value = ""
        val prompt = """
            In our simulated training lab (${mission.codeName} targeting fictional host ${mission.targetDomain}),
            the student is in phase ${step.phase.label} (Step ${step.index + 1} of ${mission.steps.size}).
            Objective: ${step.objective}
            Recommended lab command: ${step.solutionCommand}
            Briefly explain in 3 concise bullet points:
            1) What this phase achieves ethically in security testing.
            2) How each flag in '${step.solutionCommand}' works.
            3) The key defensive lesson.
        """.trimIndent()

        viewModelScope.launch {
            try {
                val result = aiRepository.runWithFallback { model ->
                    val buffer = StringBuilder()
                    model.generateContentStream(prompt).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            buffer.append(delta)
                            _quickHintState.value = MentorUiState.Streaming
                            _quickHintText.value = buffer.toString()
                        }
                    }
                    buffer.toString()
                }
                if (result.isNotBlank()) {
                    _quickHintText.value = result
                    _quickHintState.value = MentorUiState.Idle
                } else {
                    _quickHintState.value = MentorUiState.Error("Model returned an empty hint.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Mission hint timed out", e)
                _quickHintState.value = MentorUiState.Error("Hint request timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Mission hint failed", e)
                _quickHintState.value = MentorUiState.Error(
                    e.localizedMessage ?: "Unable to fetch AI explanation."
                )
            }
        }
    }

    fun clearError() {
        if (_uiState.value is MentorUiState.Error) {
            _uiState.value = MentorUiState.Idle
        }
    }

    private companion object {
        const val TAG = "MentorVM"
    }
}
