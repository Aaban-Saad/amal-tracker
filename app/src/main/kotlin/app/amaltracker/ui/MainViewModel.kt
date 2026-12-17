package app.amaltracker.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.amaltracker.data.repo.AmalRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * One view model for the whole app: screens read the repository's state and
 * send changes through [act]. Scores are pure functions of that state, so
 * screens compute what they show from it.
 */
@HiltViewModel
class MainViewModel @Inject constructor(val repo: AmalRepository) : ViewModel() {
    val state = repo.state
    val dayScores = repo.dayScores

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages = _messages.asSharedFlow()

    fun act(message: String? = null, block: suspend AmalRepository.() -> Unit) {
        viewModelScope.launch {
            repo.block()
            message?.let { _messages.emit(it) }
        }
    }

    fun toast(message: String) {
        _messages.tryEmit(message)
    }
}
