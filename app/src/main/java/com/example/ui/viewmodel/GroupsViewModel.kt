package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.repository.FocusGroupRepository
import com.example.domain.FirestoreLeaderboardEntry
import com.example.domain.FirestoreRoomMember
import com.example.domain.FirestoreStudyGroup
import com.example.domain.GroupUiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class GroupsViewModel(
    private val repository: FocusGroupRepository,
    private val currentUserId: String?,
    private val isPreviewMode: Boolean
) : ViewModel() {

    private val _selectedGroup = MutableStateFlow<FirestoreStudyGroup?>(null)
    val selectedGroup: StateFlow<FirestoreStudyGroup?> = _selectedGroup.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    val publicGroups: StateFlow<GroupUiState<List<FirestoreStudyGroup>>> =
        repository.observePublicGroups()
            .map<List<FirestoreStudyGroup>, GroupUiState<List<FirestoreStudyGroup>>> {
                GroupUiState.Success(it)
            }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                val root = fsError ?: error
                Log.w(TAG, "Failed observing public groups", root)
                emit(GroupUiState.Error(root.message ?: "Failed to load study groups"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), GroupUiState.Loading)

    val myGroups: StateFlow<GroupUiState<List<FirestoreStudyGroup>>> =
        (if (currentUserId != null) repository.observeMyGroups(currentUserId)
        else repository.observeMyGroups("local_krishna"))
            .map<List<FirestoreStudyGroup>, GroupUiState<List<FirestoreStudyGroup>>> {
                GroupUiState.Success(it)
            }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                val root = fsError ?: error
                Log.w(TAG, "Failed observing joined groups", root)
                emit(GroupUiState.Error(root.message ?: "Failed to load joined groups"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), GroupUiState.Loading)

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeRoomMembers: StateFlow<GroupUiState<List<FirestoreRoomMember>>> =
        _selectedGroup
            .flatMapLatest { group ->
                if (group == null) {
                    flowOf<GroupUiState<List<FirestoreRoomMember>>>(GroupUiState.Success(emptyList()))
                } else {
                    repository.observeRoomMembers(group)
                        .map<List<FirestoreRoomMember>, GroupUiState<List<FirestoreRoomMember>>> {
                            GroupUiState.Success(it)
                        }
                        .catch { error ->
                            val fsError = generateSequence(error) { it.cause }
                                .filterIsInstance<FirebaseFirestoreException>()
                                .firstOrNull()
                            if (fsError == null && error is CancellationException) throw error
                            val root = fsError ?: error
                            Log.w(TAG, "Failed observing room members", root)
                            emit(GroupUiState.Error(root.message ?: "Failed to load room members"))
                        }
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), GroupUiState.Success(emptyList()))

    val leaderboard: StateFlow<GroupUiState<List<FirestoreLeaderboardEntry>>> =
        repository.observeLeaderboard()
            .map<List<FirestoreLeaderboardEntry>, GroupUiState<List<FirestoreLeaderboardEntry>>> {
                GroupUiState.Success(it)
            }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                val root = fsError ?: error
                Log.w(TAG, "Failed observing leaderboard", root)
                emit(GroupUiState.Error(root.message ?: "Failed to load leaderboard"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), GroupUiState.Loading)

    fun selectGroup(group: FirestoreStudyGroup?) {
        _selectedGroup.value = group
    }

    fun clearMessage() {
        _actionMessage.value = null
    }

    fun createGroup(name: String, examTag: String, isPrivate: Boolean) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.createGroup(name, examTag, isPrivate)
            _isBusy.value = false
            res.onSuccess {
                _selectedGroup.value = it
                _actionMessage.value = "Created '${it.name}' • Code: ${it.joinCode}"
            }.onFailure {
                _actionMessage.value = it.message ?: "Could not create group."
            }
        }
    }

    fun joinByCode(code: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.joinGroupByCode(code)
            _isBusy.value = false
            res.onSuccess {
                _selectedGroup.value = it
                _actionMessage.value = "Joined '${it.name}'"
            }.onFailure {
                _actionMessage.value = it.message ?: "Invalid or expired join code."
            }
        }
    }

    fun joinPublicGroup(group: FirestoreStudyGroup) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.joinPublicGroup(group)
            _isBusy.value = false
            res.onSuccess {
                _selectedGroup.value = group
                _actionMessage.value = "Joined '${group.name}'"
            }.onFailure {
                _actionMessage.value = it.message ?: "Could not join room."
            }
        }
    }

    fun leaveGroup(group: FirestoreStudyGroup) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.leaveGroup(group)
            _isBusy.value = false
            res.onSuccess {
                if (_selectedGroup.value?.id == group.id) _selectedGroup.value = null
                _actionMessage.value = "Left '${group.name}'"
            }.onFailure {
                _actionMessage.value = it.message ?: "Could not leave room."
            }
        }
    }

    fun syncPresenceAndLeaderboard(
        displayName: String,
        examTag: String,
        subjectTag: String,
        isFocusing: Boolean,
        targetMinutes: Int,
        dailyMinutes: Int,
        weeklyMinutes: Int,
        monthlyMinutes: Int,
        streakDays: Int
    ) {
        if (isPreviewMode || currentUserId == null) return
        viewModelScope.launch {
            repository.syncLeaderboardEntry(
                displayName = displayName,
                examTag = examTag,
                dailyMinutes = dailyMinutes,
                weeklyMinutes = weeklyMinutes,
                monthlyMinutes = monthlyMinutes,
                streakDays = streakDays
            )
            _selectedGroup.value?.let { grp ->
                repository.updateLivePresence(
                    group = grp,
                    displayName = displayName,
                    subjectTag = subjectTag,
                    focusing = isFocusing,
                    targetMinutes = targetMinutes,
                    streakDays = streakDays
                )
            }
        }
    }

    private companion object {
        const val TAG = "GroupsViewModel"
    }
}
