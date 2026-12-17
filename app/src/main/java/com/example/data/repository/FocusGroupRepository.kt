package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.domain.FirestoreLeaderboardEntry
import com.example.domain.FirestoreRoomMember
import com.example.domain.FirestoreStudyGroup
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

interface FocusGroupRepository {
    fun observePublicGroups(): Flow<List<FirestoreStudyGroup>>
    fun observeMyGroups(uid: String): Flow<List<FirestoreStudyGroup>>
    fun observeRoomMembers(group: FirestoreStudyGroup): Flow<List<FirestoreRoomMember>>
    fun observeLeaderboard(): Flow<List<FirestoreLeaderboardEntry>>
    suspend fun createGroup(name: String, examTag: String, isPrivate: Boolean): Result<FirestoreStudyGroup>
    suspend fun joinGroupByCode(joinCode: String): Result<FirestoreStudyGroup>
    suspend fun joinPublicGroup(group: FirestoreStudyGroup): Result<Unit>
    suspend fun leaveGroup(group: FirestoreStudyGroup): Result<Unit>
    suspend fun updateLivePresence(
        group: FirestoreStudyGroup,
        displayName: String,
        subjectTag: String,
        focusing: Boolean,
        targetMinutes: Int,
        streakDays: Int
    ): Result<Unit>
    suspend fun syncLeaderboardEntry(
        displayName: String,
        examTag: String,
        dailyMinutes: Int,
        weeklyMinutes: Int,
        monthlyMinutes: Int,
        streakDays: Int
    ): Result<Unit>
}

class FirestoreFocusGroupRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : FocusGroupRepository {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must sign in with Google to access live Focus Groups.")
    }

    override fun observePublicGroups(): Flow<List<FirestoreStudyGroup>> = flow {
        val uid = requireUserId()
        val path = "studyGroups"
        emitAll(
            db.collection(path)
                .whereEqualTo("privateGroup", false)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        FirestoreStudyGroup::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override fun observeMyGroups(uid: String): Flow<List<FirestoreStudyGroup>> = flow {
        val activeUid = requireUserId()
        check(activeUid == uid)
        val path = "studyGroups"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        FirestoreStudyGroup::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == activeUid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override fun observeRoomMembers(group: FirestoreStudyGroup): Flow<List<FirestoreRoomMember>> = flow {
        val uid = requireUserId()
        val path = "studyGroups/${group.id}/members"
        val query = if (!group.privateGroup) {
            db.collection("studyGroups").document(group.id).collection("members")
                .whereEqualTo("publicGroup", true)
        } else {
            db.collection("studyGroups").document(group.id).collection("members")
                .whereArrayContains("groupMemberUids", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(
                        FirestoreRoomMember::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override fun observeLeaderboard(): Flow<List<FirestoreLeaderboardEntry>> = flow {
        val uid = requireUserId()
        val path = "leaderboardEntries"
        emitAll(
            db.collection(path)
                .whereEqualTo("optedInPublic", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        FirestoreLeaderboardEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun createGroup(name: String, examTag: String, isPrivate: Boolean): Result<FirestoreStudyGroup> {
        var docPath = "studyGroups"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(60)
            require(cleanName.length >= 2) { "Group name must be at least 2 characters." }
            val cleanExam = examTag.trim().ifBlank { "General" }.take(30)
            val joinCode = generateJoinCode()
            val docRef = db.collection("studyGroups").document()
            docPath = docRef.path

            val model = FirestoreStudyGroup(
                id = docRef.id,
                ownerUid = uid,
                name = cleanName,
                examTag = cleanExam,
                joinCode = joinCode,
                privateGroup = isPrivate,
                memberCount = 1L,
                memberUids = listOf(uid)
            )
            docRef.set(model.toCreateMap()).await()

            val invitePayload = mapOf(
                "groupId" to docRef.id,
                "ownerUid" to uid,
                "name" to cleanName,
                "examTag" to cleanExam,
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("groupInvites").document(joinCode).set(invitePayload).await()
            Result.success(model)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun joinGroupByCode(joinCode: String): Result<FirestoreStudyGroup> {
        val normalized = joinCode.trim().uppercase().filter { it.isLetterOrDigit() }
        var path = "groupInvites/$normalized"
        return try {
            val uid = requireUserId()
            require(normalized.length in 4..12) { "Enter a valid 4–12 character join code." }
            val inviteSnap = db.collection("groupInvites").document(normalized).get().await()
            val groupId = inviteSnap.getString("groupId")
                ?: throw IllegalStateException("No study group found for code $normalized.")
            path = "studyGroups/$groupId"
            val groupRef = db.collection("studyGroups").document(groupId)
            val existingSnap = groupRef.get().await()
            if (existingSnap.exists()) {
                val group = existingSnap.toObject(
                    FirestoreStudyGroup::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )!!
                if (!group.memberUids.contains(uid)) {
                    val updatedUids = group.memberUids + uid
                    groupRef.update(
                        mapOf(
                            "memberUids" to updatedUids,
                            "memberCount" to updatedUids.size.toLong(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    return Result.success(group.copy(memberUids = updatedUids, memberCount = updatedUids.size.toLong()))
                }
                return Result.success(group)
            } else {
                // Private group before joining: read invite metadata and append uid to memberUids
                groupRef.update(
                    mapOf(
                        "memberUids" to FieldValue.arrayUnion(uid),
                        "memberCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                val joinedSnap = groupRef.get().await()
                val joined = joinedSnap.toObject(
                    FirestoreStudyGroup::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: throw IllegalStateException("Joined group could not be loaded.")
                Result.success(joined)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun joinPublicGroup(group: FirestoreStudyGroup): Result<Unit> {
        val path = "studyGroups/${group.id}"
        return try {
            val uid = requireUserId()
            if (group.memberUids.contains(uid)) return Result.success(Unit)
            val updatedUids = group.memberUids + uid
            db.collection("studyGroups").document(group.id).update(
                mapOf(
                    "memberUids" to updatedUids,
                    "memberCount" to updatedUids.size.toLong(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun leaveGroup(group: FirestoreStudyGroup): Result<Unit> {
        val path = "studyGroups/${group.id}"
        return try {
            val uid = requireUserId()
            if (!group.memberUids.contains(uid)) return Result.success(Unit)
            val updatedUids = group.memberUids.filterNot { it == uid }
            db.collection("studyGroups").document(group.id).update(
                mapOf(
                    "memberUids" to updatedUids,
                    "memberCount" to updatedUids.size.toLong(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            db.collection("studyGroups").document(group.id)
                .collection("members").document(uid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateLivePresence(
        group: FirestoreStudyGroup,
        displayName: String,
        subjectTag: String,
        focusing: Boolean,
        targetMinutes: Int,
        streakDays: Int
    ): Result<Unit> {
        var path = "studyGroups/${group.id}/members"
        return try {
            val uid = requireUserId()
            val memberRef = db.collection("studyGroups").document(group.id)
                .collection("members").document(uid)
            path = memberRef.path
            val existing = memberRef.get().await()
            val safeName = displayName.trim().ifBlank { "Krishna" }.take(40)
            val safeTag = subjectTag.trim().ifBlank { "Focus" }.take(30)
            val safeTarget = targetMinutes.coerceIn(1, 720).toLong()
            val safeStreak = streakDays.coerceIn(0, 3650).toLong()
            val startedMs = if (focusing) System.currentTimeMillis() else 0L

            if (!existing.exists()) {
                val member = FirestoreRoomMember(
                    id = uid,
                    userId = uid,
                    groupId = group.id,
                    displayName = safeName,
                    subjectTag = safeTag,
                    focusing = focusing,
                    focusStartedAtMs = startedMs,
                    targetMinutes = safeTarget,
                    streakDays = safeStreak,
                    publicGroup = !group.privateGroup,
                    groupMemberUids = group.memberUids
                )
                memberRef.set(member.toCreateMap()).await()
            } else {
                memberRef.update(
                    mapOf(
                        "displayName" to safeName,
                        "subjectTag" to safeTag,
                        "focusing" to focusing,
                        "focusStartedAtMs" to startedMs,
                        "targetMinutes" to safeTarget,
                        "streakDays" to safeStreak,
                        "publicGroup" to !group.privateGroup,
                        "groupMemberUids" to group.memberUids,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun syncLeaderboardEntry(
        displayName: String,
        examTag: String,
        dailyMinutes: Int,
        weeklyMinutes: Int,
        monthlyMinutes: Int,
        streakDays: Int
    ): Result<Unit> {
        var path = "leaderboardEntries"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("leaderboardEntries").document(uid)
            path = docRef.path
            val existing = docRef.get().await()
            val safeName = displayName.trim().ifBlank { "Krishna" }.take(40)
            val safeExam = examTag.trim().ifBlank { "JEE Main" }.take(30)
            val safeDaily = dailyMinutes.coerceIn(0, 1440).toLong()
            val safeWeekly = weeklyMinutes.coerceIn(0, 10080).toLong()
            val safeMonthly = monthlyMinutes.coerceIn(0, 45000).toLong()
            val safeStreak = streakDays.coerceIn(0, 3650).toLong()

            if (!existing.exists()) {
                val entry = FirestoreLeaderboardEntry(
                    id = uid,
                    userId = uid,
                    displayName = safeName,
                    examTag = safeExam,
                    dailyMinutes = safeDaily,
                    weeklyMinutes = safeWeekly,
                    monthlyMinutes = safeMonthly,
                    streakDays = safeStreak,
                    optedInPublic = true
                )
                docRef.set(entry.toCreateMap()).await()
            } else {
                docRef.update(
                    mapOf(
                        "displayName" to safeName,
                        "examTag" to safeExam,
                        "dailyMinutes" to safeDaily,
                        "weeklyMinutes" to safeWeekly,
                        "monthlyMinutes" to safeMonthly,
                        "streakDays" to safeStreak,
                        "optedInPublic" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private fun generateJoinCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return (1..6).map { chars.random() }.joinToString("")
    }
}

/**
 * Local offline preview repository used in the Groups tab before signing in with Google.
 * Zero network calls; provides realistic simulated live rooms & rankings for preview/offline use.
 */
class LocalPreviewFocusGroupRepository : FocusGroupRepository {
    private val previewGroups = MutableStateFlow(
        listOf(
            FirestoreStudyGroup(
                id = "preview_jee",
                ownerUid = "preview_host",
                name = "JEE Main 2027 Sprint Hall",
                examTag = "JEE Main",
                joinCode = "JEE2027",
                privateGroup = false,
                memberCount = 14L,
                memberUids = listOf("preview_host", "local_krishna")
            ),
            FirestoreStudyGroup(
                id = "preview_neet",
                ownerUid = "preview_host2",
                name = "NEET NCERT Night Owls",
                examTag = "NEET UG",
                joinCode = "NCERT99",
                privateGroup = false,
                memberCount = 9L,
                memberUids = listOf("preview_host2")
            ),
            FirestoreStudyGroup(
                id = "preview_boards",
                ownerUid = "preview_host3",
                name = "Board & Deep Revision Desk",
                examTag = "CBSE / ICSE / State Boards",
                joinCode = "BOARD26",
                privateGroup = false,
                memberCount = 11L,
                memberUids = listOf("preview_host3")
            )
        )
    )

    private val previewMembers = MutableStateFlow(
        listOf(
            FirestoreRoomMember("m1", "m1", "preview_jee", "Aarav S.", "Physics", true, System.currentTimeMillis() - 19 * 60_000L, 50, 14),
            FirestoreRoomMember("m2", "m2", "preview_jee", "Ananya R.", "Chemistry", true, System.currentTimeMillis() - 42 * 60_000L, 60, 21),
            FirestoreRoomMember("m3", "m3", "preview_jee", "Rohan K.", "Maths", true, System.currentTimeMillis() - 8 * 60_000L, 45, 9),
            FirestoreRoomMember("m4", "m4", "preview_jee", "Diya M.", "Revision", false, 0L, 25, 6)
        )
    )

    private val previewLeaderboard = MutableStateFlow(
        listOf(
            FirestoreLeaderboardEntry("u1", "u1", "Ananya R.", "JEE Main", 310, 1980, 7420, 21, true),
            FirestoreLeaderboardEntry("u2", "u2", "Aarav S.", "JEE Advanced", 275, 1740, 6810, 14, true),
            FirestoreLeaderboardEntry("u3", "u3", "Meera V.", "NEET UG", 240, 1620, 6250, 18, true),
            FirestoreLeaderboardEntry("u4", "u4", "Rohan K.", "JEE Main", 190, 1340, 5120, 9, true)
        )
    )

    override fun observePublicGroups(): Flow<List<FirestoreStudyGroup>> = previewGroups
    override fun observeMyGroups(uid: String): Flow<List<FirestoreStudyGroup>> =
        previewGroups.map { list -> list.filter { it.memberUids.contains(uid) } }

    override fun observeRoomMembers(group: FirestoreStudyGroup): Flow<List<FirestoreRoomMember>> = previewMembers
    override fun observeLeaderboard(): Flow<List<FirestoreLeaderboardEntry>> = previewLeaderboard

    override suspend fun createGroup(name: String, examTag: String, isPrivate: Boolean): Result<FirestoreStudyGroup> =
        Result.failure(IllegalStateException("Sign in with Google on the Groups tab to create live cloud rooms."))

    override suspend fun joinGroupByCode(joinCode: String): Result<FirestoreStudyGroup> =
        Result.failure(IllegalStateException("Sign in with Google on the Groups tab to join cloud rooms by code."))

    override suspend fun joinPublicGroup(group: FirestoreStudyGroup): Result<Unit> =
        Result.failure(IllegalStateException("Sign in with Google to join live cloud rooms."))

    override suspend fun leaveGroup(group: FirestoreStudyGroup): Result<Unit> = Result.success(Unit)
    override suspend fun updateLivePresence(
        group: FirestoreStudyGroup,
        displayName: String,
        subjectTag: String,
        focusing: Boolean,
        targetMinutes: Int,
        streakDays: Int
    ): Result<Unit> = Result.success(Unit)

    override suspend fun syncLeaderboardEntry(
        displayName: String,
        examTag: String,
        dailyMinutes: Int,
        weeklyMinutes: Int,
        monthlyMinutes: Int,
        streakDays: Int
    ): Result<Unit> = Result.success(Unit)
}
