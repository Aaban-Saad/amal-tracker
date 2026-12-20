package app.amaltracker.ui

import app.amaltracker.i18n.tr
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.amaltracker.data.repo.AmalRepository
import app.amaltracker.data.repo.GroupRepository
import app.amaltracker.data.sync.Syncer
import app.amaltracker.update.Update
import app.amaltracker.update.UpdateChecker
import app.amaltracker.update.UpdatePrompt
import dagger.Lazy
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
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
    val groups: GroupRepository,
    val supabase: Lazy<SupabaseClient>,
    @ApplicationContext private val context: Context,
) : ViewModel() {
    val state = repo.state
    val dayScores = repo.dayScores
    val sync = syncer.status

    private val _update = MutableStateFlow<Update?>(null)
    val update = _update.asStateFlow()

    /** The update while Today should prompt for it; null once put off or downloaded. */
    private val _updatePrompt = MutableStateFlow<Update?>(null)
    val updatePrompt = _updatePrompt.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages = _messages.asSharedFlow()

    init {
        viewModelScope.launch {
            val update = UpdateChecker.check()
            _update.value = update
            if (update != null && UpdatePrompt.due(context, update)) _updatePrompt.value = update
        }
    }

    /** Hides the prompt until a newer version comes out or a few days pass. */
    fun updateLater() {
        _updatePrompt.value?.let { UpdatePrompt.later(context, it) }
        _updatePrompt.value = null
    }

    /** After Download: hidden for now, back next launch if it still isn't installed. */
    fun updateDownloading() {
        _updatePrompt.value = null
    }

    fun act(message: String? = null, block: suspend AmalRepository.() -> Unit) {
        viewModelScope.launch {
            repo.block()
            message?.let { _messages.emit(it) }
        }
    }

    /** An invite code from a join link, waiting for the Groups tab to offer it. */
    val pendingJoin = MutableStateFlow<String?>(null)

    private val _busy = MutableStateFlow(false)
    val busy = _busy.asStateFlow()

    /** Group changes go to the server, so they can fail: the reason is shown instead of [message]. */
    fun <T> group(message: String? = null, onDone: (T) -> Unit = {}, block: suspend GroupRepository.() -> T) {
        viewModelScope.launch {
            _busy.value = true
            runCatching { groups.block() }
                .onSuccess { r -> message?.let { _messages.emit(it) }; onDone(r) }
                .onFailure { _messages.emit(friendly(it)) }
            _busy.value = false
        }
    }

    private fun friendly(e: Throwable): String {
        val m = e.message.orEmpty()
        return when {
            e is java.io.IOException || "resolve host" in m || "HttpRequest" in e.javaClass.simpleName ->
                tr("No connection. Groups need the internet for this.")
            else -> m.lineSequence().firstOrNull()?.take(120)?.replaceFirstChar { it.uppercase() } ?: tr("Something went wrong")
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
                .onFailure { _messages.emit(it.message ?: tr("Sign-in failed")) }
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            runCatching { syncer.syncNow() }
                .onSuccess { _messages.emit(tr("Synced")) }
                .onFailure { _messages.emit(tr("Sync failed: {0}", it.message)) }
        }
    }

    /** [onUnsynced] runs instead when changes couldn't be uploaded and [force] is off. */
    fun signOut(force: Boolean, onUnsynced: () -> Unit) {
        viewModelScope.launch {
            if (!syncer.signOut(force)) onUnsynced()
        }
    }
}
