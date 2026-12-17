package app.amaltracker.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.amaltracker.data.repo.AmalRepository
import app.amaltracker.data.sync.Syncer
import app.amaltracker.update.Update
import app.amaltracker.update.UpdateChecker
import dagger.Lazy
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.jan.supabase.SupabaseClient
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * One view model for the whole app: screens read the repository's state and
 * send changes through [act]. Scores are pure functions of that state, so
 * screens compute what they show from it.
 */
@HiltViewModel
class MainViewModel @Inject constructor(
    val repo: AmalRepository,
    val syncer: Syncer,
    val supabase: Lazy<SupabaseClient>,
) : ViewModel() {
    val state = repo.state
    val dayScores = repo.dayScores
    val sync = syncer.status

    private val _update = MutableStateFlow<Update?>(null)
    val update = _update.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages = _messages.asSharedFlow()

    init {
        viewModelScope.launch { _update.value = UpdateChecker.check() }
    }

    fun act(message: String? = null, block: suspend AmalRepository.() -> Unit) {
        viewModelScope.launch {
            repo.block()
            message?.let { _messages.emit(it) }
        }
    }

    fun toast(message: String) {
        _messages.tryEmit(message)
    }

    /** After Google sign-in: moves guest data to the account, or restores it. [then] gets whether a profile exists now. */
    fun signedIn(then: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            runCatching { syncer.onSignedIn() }
                .onSuccess { restored -> then(restored) }
                .onFailure { _messages.emit(it.message ?: "Sign-in failed") }
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            runCatching { syncer.syncNow() }
                .onSuccess { _messages.emit("Synced") }
                .onFailure { _messages.emit("Sync failed: ${it.message}") }
        }
    }

    /** [onUnsynced] runs instead when changes couldn't be uploaded and [force] is off. */
    fun signOut(force: Boolean, onUnsynced: () -> Unit) {
        viewModelScope.launch {
            if (!syncer.signOut(force)) onUnsynced()
        }
    }
}
