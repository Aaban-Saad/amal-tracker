package app.amaltracker.data.remote

import app.amaltracker.BuildConfig

/** Values baked in at build time from local.properties or CI env vars. */
object SupabaseConfig {
    val url: String = BuildConfig.SUPABASE_URL
    val key: String = BuildConfig.SUPABASE_KEY
    val googleWebClientId: String = BuildConfig.GOOGLE_WEB_CLIENT_ID

    val isConfigured: Boolean get() = url.isNotBlank() && key.isNotBlank()
    val canSignIn: Boolean get() = isConfigured && googleWebClientId.isNotBlank()
}
