package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.curriculum.CyberCurriculum
import com.example.data.firebase.CyberRepository
import com.example.data.model.AgentProfile
import com.example.data.model.MissionPhase
import com.example.data.model.MissionProgress
import com.example.data.model.MissionUnit
import com.example.data.model.TerminalLine
import com.example.data.model.TerminalLineType
import com.example.domain.TerminalEngine
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface DataUiState<out T> {
    data object Loading : DataUiState<Nothing>
    data class Success<T>(val data: T) : DataUiState<T>
    data class Error(val message: String) : DataUiState<Nothing>
}

data class MissionWorkspaceState(
    val activeMissionId: String = "SIM_UNIT_01",
    val terminalInput: String = "",
    val terminalLines: List<TerminalLine> = defaultBanner("SIM_UNIT_01"),
    val isNetworkMapExpanded: Boolean = true,
    val stepJustSolved: Boolean = false,
    val showSolutionSheet: Boolean = false,
    val statusBanner: String? = null
) {
    companion object {
        fun defaultBanner(missionId: String): List<TerminalLine> {
            val mission = CyberCurriculum.findMission(missionId)
            return listOf(
                TerminalLine("[ ${mission.codeName} ] > target: ${mission.targetDomain}", TerminalLineType.HIGHLIGHT),
                TerminalLine("Type a command below or tap a tool chip (e.g. nmap, curl). Type 'help' for commands.", TerminalLineType.OUTPUT)
            )
        }
    }
}

class CyberLabViewModel(
    private val repository: CyberRepository,
    private val currentUserId: String,
    private val displayName: String?
) : ViewModel() {

    val profileState: StateFlow<DataUiState<AgentProfile>> = repository.observeProfile(currentUserId)
        .map<AgentProfile?, DataUiState<AgentProfile>> { profile ->
            DataUiState.Success(
                profile ?: AgentProfile(
                    userId = currentUserId,
                    callsign = displayName?.take(24) ?: "agent",
                    xp = 25L,
                    streak = 1L,
                    rankTitle = "SCRIPT KIDDIE"
                )
            )
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing profile", rootError)
            emit(DataUiState.Error(rootError.message ?: "Failed to load agent profile"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = DataUiState.Loading
        )

    val missionProgressState: StateFlow<DataUiState<Map<String, MissionProgress>>> =
        repository.observeAllMissionProgress(currentUserId)
            .map<List<MissionProgress>, DataUiState<Map<String, MissionProgress>>> { list ->
                DataUiState.Success(list.associateBy { it.missionId })
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing mission progress", rootError)
                emit(DataUiState.Error(rootError.message ?: "Failed to load mission progress"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = DataUiState.Loading
            )

    private val _workspace = MutableStateFlow(MissionWorkspaceState())
    val workspace: StateFlow<MissionWorkspaceState> = _workspace.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureProfileExists(displayName)
        }
    }

    fun selectMission(missionId: String) {
        val currentProgress = (missionProgressState.value as? DataUiState.Success)?.data?.get(missionId)
        val mission = CyberCurriculum.findMission(missionId)
        val banner = MissionWorkspaceState.defaultBanner(missionId).toMutableList()
        if (currentProgress != null && currentProgress.completed) {
            banner.add(TerminalLine("[STATUS] Mission already completed. Replay mode active.", TerminalLineType.SUCCESS))
        } else if (currentProgress != null && currentProgress.solvedSteps > 0) {
            val idx = currentProgress.currentStepIndex.toInt().coerceIn(0, mission.steps.lastIndex)
            banner.add(
                TerminalLine(
                    "[RESUME] Step ${idx + 1} of ${mission.steps.size}: ${mission.steps[idx].objective}",
                    TerminalLineType.HIGHLIGHT
                )
            )
        }
        _workspace.value = MissionWorkspaceState(
            activeMissionId = missionId,
            terminalLines = banner,
            stepJustSolved = false
        )
    }

    fun updateTerminalInput(value: String) {
        _workspace.update { it.copy(terminalInput = value) }
    }

    fun insertToolSnippet(tool: String) {
        val currentMission = CyberCurriculum.findMission(_workspace.value.activeMissionId)
        val snippet = when (tool) {
            "clear" -> {
                _workspace.update { it.copy(terminalLines = emptyList(), terminalInput = "") }
                return
            }
            "help" -> {
                executeCommand("help")
                return
            }
            "ls" -> {
                executeCommand("ls")
                return
            }
            "nmap" -> "nmap -sV ${currentMission.targetDomain}"
            "curl" -> "curl ${currentMission.targetDomain}"
            "sqlmap" -> "sqlmap -u http://${currentMission.targetDomain}/auth.php --batch"
            "gobuster" -> "gobuster dir -u http://${currentMission.targetDomain}"
            "nc" -> "nc -vz ${currentMission.targetDomain} 22"
            "hydra" -> "hydra -l lab_user -P demo_list ${currentMission.targetDomain} ssh"
            "python" -> "python audit_probe.py ${currentMission.targetDomain}"
            "ssh" -> "ssh lab_user@${currentMission.targetDomain}"
            "cat" -> "cat notes.md"
            else -> "$tool "
        }
        _workspace.update { it.copy(terminalInput = snippet) }
    }

    fun toggleNetworkMap() {
        _workspace.update { it.copy(isNetworkMapExpanded = !it.isNetworkMapExpanded) }
    }

    fun setSolutionSheetVisible(visible: Boolean) {
        _workspace.update { it.copy(showSolutionSheet = visible) }
    }

    fun dismissBanner() {
        _workspace.update { it.copy(statusBanner = null) }
    }

    fun executeCommand(overrideCommand: String? = null) {
        val raw = (overrideCommand ?: _workspace.value.terminalInput).trim()
        if (raw.isEmpty()) return

        val mission = CyberCurriculum.findMission(_workspace.value.activeMissionId)
        val progressMap = (missionProgressState.value as? DataUiState.Success)?.data ?: emptyMap()
        val progress = progressMap[mission.id]
        val stepIndex = (progress?.currentStepIndex?.toInt() ?: 0).coerceIn(0, mission.steps.lastIndex)
        val activeStep = mission.steps[stepIndex]
        val alreadySolved = (progress?.completed == true) ||
            ((progress?.solvedSteps?.toInt() ?: 0) > stepIndex)

        val eval = TerminalEngine.evaluateCommand(
            rawInput = raw,
            mission = mission,
            activeStep = activeStep,
            alreadySolved = alreadySolved
        )

        _workspace.update { state ->
            val updatedLines = if (eval.clearTerminal) {
                emptyList()
            } else {
                (state.terminalLines + eval.lines).takeLast(80)
            }
            state.copy(
                terminalInput = if (overrideCommand == null) "" else state.terminalInput,
                terminalLines = updatedLines,
                stepJustSolved = state.stepJustSolved || eval.stepSolved
            )
        }

        val currentProfile = (profileState.value as? DataUiState.Success)?.data
        if (eval.stepSolved) {
            val nextSolvedCount = (stepIndex + 1).coerceAtMost(mission.steps.size)
            val isMissionComplete = nextSolvedCount >= mission.steps.size
            val nextNodes = (nextSolvedCount + 1).coerceAtMost(mission.nodes.size)
            val earnedBadges = buildList {
                if (activeStep.phase == MissionPhase.SCAN) add("first_recon")
                if (activeStep.phase == MissionPhase.ANALYZE) add("form_inspector")
                if (isMissionComplete) add("unit_cleared")
                val projectedXp = (currentProfile?.xp?.toInt() ?: 25) + activeStep.xpReward
                if (projectedXp >= 300) add("veteran_agent")
                if ((currentProfile?.commandsExecuted ?: 0L) + 1L >= 10L) add("terminal_ace")
            }

            viewModelScope.launch {
                val res = repository.updateMissionAndProfileProgress(
                    missionId = mission.id,
                    newStepIndex = stepIndex,
                    solvedSteps = nextSolvedCount,
                    completed = isMissionComplete,
                    discoveredNodes = nextNodes,
                    lastCommand = raw,
                    xpEarned = activeStep.xpReward,
                    newBadges = earnedBadges,
                    currentProfile = currentProfile
                )
                if (res.isFailure) {
                    _workspace.update {
                        it.copy(statusBanner = "Cloud sync warning: ${res.exceptionOrNull()?.localizedMessage ?: "retry later"}")
                    }
                }
            }
        } else {
            viewModelScope.launch {
                repository.recordCommandExecution(currentProfile)
            }
        }
    }

    fun advanceToNextStep(onMissionFinished: () -> Unit) {
        val mission = CyberCurriculum.findMission(_workspace.value.activeMissionId)
        val progressMap = (missionProgressState.value as? DataUiState.Success)?.data ?: emptyMap()
        val progress = progressMap[mission.id]
        val currentStepIndex = (progress?.currentStepIndex?.toInt() ?: 0).coerceIn(0, mission.steps.lastIndex)

        if (currentStepIndex >= mission.steps.lastIndex) {
            _workspace.update { it.copy(stepJustSolved = false) }
            onMissionFinished()
            return
        }

        val nextIdx = currentStepIndex + 1
        val currentProfile = (profileState.value as? DataUiState.Success)?.data

        _workspace.update {
            it.copy(
                stepJustSolved = false,
                terminalLines = it.terminalLines + TerminalLine(
                    "[NEXT] Step ${nextIdx + 1}/${mission.steps.size} (${mission.steps[nextIdx].phase.label}): ${mission.steps[nextIdx].objective}",
                    TerminalLineType.HIGHLIGHT
                )
            )
        }

        viewModelScope.launch {
            repository.updateMissionAndProfileProgress(
                missionId = mission.id,
                newStepIndex = nextIdx,
                solvedSteps = (progress?.solvedSteps?.toInt() ?: nextIdx),
                completed = progress?.completed ?: false,
                discoveredNodes = (progress?.discoveredNodes?.toInt() ?: (nextIdx + 1)).coerceAtMost(mission.nodes.size),
                lastCommand = progress?.lastCommand ?: "",
                xpEarned = 0,
                newBadges = emptyList(),
                currentProfile = currentProfile
            )
        }
    }

    fun completeLearnModule(moduleId: String, xpReward: Int) {
        val currentProfile = (profileState.value as? DataUiState.Success)?.data
        viewModelScope.launch {
            val res = repository.completeLearnModule(moduleId, xpReward, currentProfile)
            if (res.isFailure) {
                _workspace.update {
                    it.copy(statusBanner = "Could not save module progress: ${res.exceptionOrNull()?.localizedMessage}")
                }
            }
        }
    }

    fun currentMission(): MissionUnit = CyberCurriculum.findMission(_workspace.value.activeMissionId)

    private companion object {
        const val TAG = "CyberLabVM"
    }
}
