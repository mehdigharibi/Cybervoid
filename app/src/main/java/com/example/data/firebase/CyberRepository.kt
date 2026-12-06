package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.AgentProfile
import com.example.data.model.CyberRanks
import com.example.data.model.MissionProgress
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CyberRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeProfile(userId: String): Flow<AgentProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Mismatched userId in observeProfile" }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            AgentProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeAllMissionProgress(userId: String): Flow<List<MissionProgress>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Mismatched userId in observeAllMissionProgress" }
        val path = "users/$uid/missionProgress"
        emitAll(
            db.collection("users").document(uid).collection("missionProgress")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        MissionProgress::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureProfileExists(displayName: String?): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val safeCallsign = (displayName?.trim()?.take(24) ?: "agent")
                    .ifBlank { "agent" }
                    .let { if (it.length < 2) "agent" else it }
                val payload = mapOf(
                    "userId" to uid,
                    "callsign" to safeCallsign,
                    "xp" to 25L,
                    "streak" to 1L,
                    "rankTitle" to CyberRanks.forXp(25).title,
                    "completedMissions" to emptyList<String>(),
                    "completedModules" to emptyList<String>(),
                    "unlockedBadges" to emptyList<String>(),
                    "commandsExecuted" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateMissionAndProfileProgress(
        missionId: String,
        newStepIndex: Int,
        solvedSteps: Int,
        completed: Boolean,
        discoveredNodes: Int,
        lastCommand: String,
        xpEarned: Int,
        newBadges: List<String>,
        currentProfile: AgentProfile?
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val progressPath = "users/$uid/missionProgress/$missionId"
        return try {
            require(missionId.isNotBlank() && missionId.length <= 128) { "Invalid missionId" }
            val safeCommand = lastCommand.take(280)
            val progressRef = db.collection("users").document(uid)
                .collection("missionProgress").document(missionId)

            val existingProgress = progressRef.get().await()
            if (!existingProgress.exists()) {
                val createMap = mapOf(
                    "userId" to uid,
                    "missionId" to missionId,
                    "currentStepIndex" to newStepIndex.coerceIn(0, 10).toLong(),
                    "solvedSteps" to solvedSteps.coerceIn(0, 10).toLong(),
                    "completed" to completed,
                    "discoveredNodes" to discoveredNodes.coerceIn(1, 10).toLong(),
                    "lastCommand" to safeCommand,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                progressRef.set(createMap).await()
            } else {
                val updateMap = mapOf(
                    "currentStepIndex" to newStepIndex.coerceIn(0, 10).toLong(),
                    "solvedSteps" to solvedSteps.coerceIn(0, 10).toLong(),
                    "completed" to completed,
                    "discoveredNodes" to discoveredNodes.coerceIn(1, 10).toLong(),
                    "lastCommand" to safeCommand,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                progressRef.update(updateMap).await()
            }

            // Update AgentProfile with XP, completedMissions, badges, and command count
            val profileRef = db.collection("users").document(uid)
            val baseXp = (currentProfile?.xp ?: 25L).toInt()
            val updatedXp = (baseXp + xpEarned).coerceIn(0, 1_000_000)
            val updatedRank = CyberRanks.forXp(updatedXp).title
            val updatedMissions = if (completed) {
                ((currentProfile?.completedMissions ?: emptyList()) + missionId).distinct().take(50)
            } else {
                (currentProfile?.completedMissions ?: emptyList()).take(50)
            }
            val updatedBadges = ((currentProfile?.unlockedBadges ?: emptyList()) + newBadges)
                .distinct()
                .take(50)
            val updatedCommands = ((currentProfile?.commandsExecuted ?: 0L) + 1L).coerceAtMost(1_000_000L)

            profileRef.update(
                mapOf(
                    "xp" to updatedXp.toLong(),
                    "rankTitle" to updatedRank,
                    "completedMissions" to updatedMissions,
                    "unlockedBadges" to updatedBadges,
                    "commandsExecuted" to updatedCommands,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, progressPath)
            Result.failure(e)
        }
    }

    suspend fun recordCommandExecution(currentProfile: AgentProfile?): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val profilePath = "users/$uid"
        return try {
            val nextCommands = ((currentProfile?.commandsExecuted ?: 0L) + 1L).coerceAtMost(1_000_000L)
            val badges = if (nextCommands >= 10L) {
                ((currentProfile?.unlockedBadges ?: emptyList()) + "terminal_ace").distinct().take(50)
            } else {
                (currentProfile?.unlockedBadges ?: emptyList()).take(50)
            }
            db.collection("users").document(uid).update(
                mapOf(
                    "commandsExecuted" to nextCommands,
                    "unlockedBadges" to badges,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, profilePath)
            Result.failure(e)
        }
    }

    suspend fun completeLearnModule(
        moduleId: String,
        xpReward: Int,
        currentProfile: AgentProfile?
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val profilePath = "users/$uid"
        return try {
            val alreadyDone = currentProfile?.completedModules?.contains(moduleId) == true
            val baseXp = (currentProfile?.xp ?: 25L).toInt()
            val updatedXp = if (alreadyDone) baseXp else (baseXp + xpReward).coerceIn(0, 1_000_000)
            val updatedRank = CyberRanks.forXp(updatedXp).title
            val updatedModules = ((currentProfile?.completedModules ?: emptyList()) + moduleId)
                .distinct()
                .take(50)
            val updatedBadges = ((currentProfile?.unlockedBadges ?: emptyList()) + "lab_scholar" +
                if (updatedXp >= 300) listOf("veteran_agent") else emptyList())
                .distinct()
                .take(50)

            db.collection("users").document(uid).update(
                mapOf(
                    "xp" to updatedXp.toLong(),
                    "rankTitle" to updatedRank,
                    "completedModules" to updatedModules,
                    "unlockedBadges" to updatedBadges,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, profilePath)
            Result.failure(e)
        }
    }
}
