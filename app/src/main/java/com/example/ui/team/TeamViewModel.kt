package com.example.ui.team

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.cloud.SharedFarmInfo
import com.example.cloud.SharedFarmRepository
import com.example.cloud.SharedInvite
import com.example.cloud.SharedMember
import com.example.data.model.FarmEntity
import com.example.security.FarmRole
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TeamUiState(
    val loading: Boolean = false,
    val shared: Boolean = false,
    val members: List<SharedMember> = emptyList(),
    val invites: List<SharedInvite> = emptyList(),
    val myInvitations: List<SharedInvite> = emptyList(),
    val message: String? = null,
    val error: String? = null
)

class TeamViewModel(app: Application) : AndroidViewModel(app) {
    private val _state = MutableStateFlow(TeamUiState())
    val state: StateFlow<TeamUiState> = _state.asStateFlow()
    private val repo by lazy { SharedFarmRepository(app) }

    private fun run(okMessage: String? = null, block: suspend () -> Unit) {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null, message = null) }
            try {
                block()
                _state.update { it.copy(loading = false, message = okMessage) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(loading = false, error = friendly(e)) }
            }
        }
    }

    private fun friendly(e: Exception): String = when {
        e is IllegalArgumentException || e is IllegalStateException -> e.message ?: "Something went wrong."
        e.message?.contains("PERMISSION_DENIED") == true -> "You don't have permission to do that."
        e.message?.contains("UNAVAILABLE", true) == true || e.message?.contains("offline", true) == true -> "No connection. Try again when you are online."
        else -> "Could not complete that. Please try again."
    }

    fun refresh(farm: FarmEntity?) = run {
        val mine = runCatching { repo.myInvitations() }.getOrDefault(emptyList())
        val info: SharedFarmInfo? = farm?.let { runCatching { repo.getFarm(it.id) }.getOrNull() }
        if (farm != null && info != null) {
            val members = repo.listMembers(farm.id)
            val invites = runCatching { repo.listInvites(farm.id) }.getOrDefault(emptyList())
            _state.update { it.copy(shared = true, members = members, invites = invites, myInvitations = mine) }
        } else {
            _state.update { it.copy(shared = false, members = emptyList(), invites = emptyList(), myInvitations = mine) }
        }
    }

    fun share(farm: FarmEntity) = run("Farm is now shared. You can invite people.") { repo.shareFarm(farm); refreshInline(farm) }
    fun invite(farm: FarmEntity, email: String, role: FarmRole) = run("Invitation saved. They accept it by signing in with that email.") { repo.invite(farm.id, email, role); refreshInline(farm) }
    fun withdraw(farm: FarmEntity, email: String) = run("Invitation withdrawn.") { repo.withdrawInvite(farm.id, email); refreshInline(farm) }
    fun changeRole(farm: FarmEntity, m: SharedMember, role: FarmRole) = run("Role updated.") { repo.changeRole(farm.id, m, role); refreshInline(farm) }
    fun remove(farm: FarmEntity, m: SharedMember) = run("${m.email.ifBlank { "Member" }} removed.") { repo.remove(farm.id, m); refreshInline(farm) }
    fun accept(inv: SharedInvite) = run("You joined the farm.") {
        repo.accept(inv)
        _state.update { it.copy(myInvitations = it.myInvitations - inv) }
    }

    private suspend fun refreshInline(farm: FarmEntity) {
        val members = repo.listMembers(farm.id)
        val invites = runCatching { repo.listInvites(farm.id) }.getOrDefault(emptyList())
        _state.update { it.copy(shared = true, members = members, invites = invites) }
    }
}
