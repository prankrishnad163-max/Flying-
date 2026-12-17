package com.example.domain

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class FirestoreStudyGroup(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val name: String = "",
    val examTag: String = "",
    val joinCode: String = "",
    val privateGroup: Boolean = false,
    val memberCount: Long = 1L,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "ownerUid" to ownerUid,
        "name" to name,
        "examTag" to examTag,
        "joinCode" to joinCode,
        "privateGroup" to privateGroup,
        "memberCount" to memberCount,
        "memberUids" to memberUids,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class FirestoreRoomMember(
    @DocumentId val id: String = "",
    val userId: String = "",
    val groupId: String = "",
    val displayName: String = "",
    val subjectTag: String = "",
    val focusing: Boolean = false,
    val focusStartedAtMs: Long = 0L,
    val targetMinutes: Long = 25L,
    val streakDays: Long = 0L,
    val publicGroup: Boolean = true,
    val groupMemberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "groupId" to groupId,
        "displayName" to displayName,
        "subjectTag" to subjectTag,
        "focusing" to focusing,
        "focusStartedAtMs" to focusStartedAtMs,
        "targetMinutes" to targetMinutes,
        "streakDays" to streakDays,
        "publicGroup" to publicGroup,
        "groupMemberUids" to groupMemberUids,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class FirestoreLeaderboardEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val examTag: String = "",
    val dailyMinutes: Long = 0L,
    val weeklyMinutes: Long = 0L,
    val monthlyMinutes: Long = 0L,
    val streakDays: Long = 0L,
    val optedInPublic: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "displayName" to displayName,
        "examTag" to examTag,
        "dailyMinutes" to dailyMinutes,
        "weeklyMinutes" to weeklyMinutes,
        "monthlyMinutes" to monthlyMinutes,
        "streakDays" to streakDays,
        "optedInPublic" to optedInPublic,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

sealed interface GroupUiState<out T> {
    data object Loading : GroupUiState<Nothing>
    data class Success<T>(val data: T) : GroupUiState<T>
    data class Error(val message: String) : GroupUiState<Nothing>
}
