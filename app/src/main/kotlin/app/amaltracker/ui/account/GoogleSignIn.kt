package app.amaltracker.ui.account

import app.amaltracker.i18n.tr
import androidx.compose.runtime.Composable
import app.amaltracker.data.remote.SupabaseConfig
import app.amaltracker.ui.MainViewModel
import io.github.jan.supabase.compose.auth.composable.NativeSignInResult
import io.github.jan.supabase.compose.auth.composable.rememberSignInWithGoogle
import io.github.jan.supabase.compose.auth.composeAuth

/**
 * Returns the action for a "Sign in with Google" button. Credential Manager
 * gets an ID token from Google and supabase-kt exchanges it for a session.
 */
@Composable
fun rememberGoogleSignIn(vm: MainViewModel, onSignedIn: () -> Unit): () -> Unit {
    // The build decides this, so the composable call below is always or never made.
    if (!SupabaseConfig.canSignIn) {
        return { vm.toast(tr("Google sign-in isn't set up in this build yet (no Google web client ID).")) }
    }
    val state = vm.supabase.get().composeAuth.rememberSignInWithGoogle(onResult = { r ->
        android.util.Log.i("AmalSignIn", "result: $r", (r as? NativeSignInResult.Error)?.exception)
        when (r) {
            is NativeSignInResult.Success -> onSignedIn()
            NativeSignInResult.ClosedByUser -> {}
            is NativeSignInResult.Error -> vm.toast(tr("Sign-in failed: {0}", r.message))
            is NativeSignInResult.NetworkError -> vm.toast(tr("No connection. Try again when you're online."))
        }
    })
    return { state.startFlow() }
}
