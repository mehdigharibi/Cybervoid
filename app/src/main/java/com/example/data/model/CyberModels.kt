package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class AgentProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val callsign: String = "agent",
    val xp: Long = 0L,
    val streak: Long = 1L,
    val rankTitle: String = "SCRIPT KIDDIE",
    val completedMissions: List<String> = emptyList(),
    val completedModules: List<String> = emptyList(),
    val unlockedBadges: List<String> = emptyList(),
    val commandsExecuted: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MissionProgress(
    @DocumentId val id: String = "",
    val userId: String = "",
    val missionId: String = "",
    val currentStepIndex: Long = 0L,
    val solvedSteps: Long = 0L,
    val completed: Boolean = false,
    val discoveredNodes: Long = 1L,
    val lastCommand: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class MissionPhase(val label: String) {
    SCAN("SCAN"),
    ANALYZE("ANALYZE"),
    EXPLOIT("EXPLOIT")
}

data class CyberRank(
    val level: Int,
    val title: String,
    val minXp: Int,
    val nextXp: Int?,
    val subtitle: String
)

object CyberRanks {
    val all = listOf(
        CyberRank(1, "SCRIPT KIDDIE", 0, 150, "Learning core recon and terminal tools"),
        CyberRank(2, "PACKET SNIFFER", 150, 350, "Inspecting protocols, headers, and forms"),
        CyberRank(3, "SECURITY ANALYST", 350, 650, "Auditing endpoints and access boundaries"),
        CyberRank(4, "RED TEAMER", 650, 1000, "Executing full multi-phase assessments"),
        CyberRank(5, "CYBER PHANTOM", 1000, null, "Elite simulated range mastery")
    )

    fun forXp(xp: Int): CyberRank =
        all.lastOrNull { xp >= it.minXp } ?: all.first()
}

data class CyberBadge(
    val id: String,
    val title: String,
    val description: String,
    val category: String
)

data class NetworkNode(
    val id: String,
    val label: String,
    val role: String,
    val relX: Float,
    val relY: Float,
    val isPrimary: Boolean = false,
    val isVulnerable: Boolean = false
)

data class MissionStep(
    val index: Int,
    val phase: MissionPhase,
    val objective: String,
    val hint: String,
    val solutionCommand: String,
    val xpReward: Int,
    val expectedKeywords: List<String>,
    val targetHost: String,
    val simulatedOutput: List<String>
)

data class MissionUnit(
    val id: String,
    val codeName: String,
    val title: String,
    val targetDomain: String,
    val difficulty: String,
    val category: String,
    val summary: String,
    val totalXp: Int,
    val nodes: List<NetworkNode>,
    val steps: List<MissionStep>
)

data class LearnModule(
    val id: String,
    val title: String,
    val tag: String,
    val durationMinutes: Int,
    val xpReward: Int,
    val summary: String,
    val keyCommand: String,
    val explanation: String,
    val defensiveNote: String,
    val quizQuestion: String,
    val quizOptions: List<String>,
    val correctOptionIndex: Int
)

enum class TerminalLineType {
    PROMPT,
    OUTPUT,
    HIGHLIGHT,
    SUCCESS,
    WARNING,
    ERROR
}

data class TerminalLine(
    val text: String,
    val type: TerminalLineType = TerminalLineType.OUTPUT
)

data class ChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val isStreaming: Boolean = false
)
