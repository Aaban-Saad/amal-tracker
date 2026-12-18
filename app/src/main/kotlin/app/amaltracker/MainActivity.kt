package app.amaltracker

import android.content.Intent
import android.os.Bundle
import androidx.activity.viewModels
import app.amaltracker.data.repo.GroupRepository
import app.amaltracker.ui.MainViewModel
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import app.amaltracker.ui.AppRoot
import app.amaltracker.ui.theme.AmalTheme
import app.amaltracker.ui.theme.ThemeState
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        ThemeState.load(this)
        if (savedInstanceState == null) handleJoinLink(intent)
        setContent {
            AmalTheme {
                AppRoot()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleJoinLink(intent)
    }

    /** amaltracker://join/CODE, opened from the invite page. */
    private fun handleJoinLink(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme == "amaltracker" && data.host == "join") {
            GroupRepository.parseCode(data.toString())?.let { vm.pendingJoin.value = it }
        }
    }
}
