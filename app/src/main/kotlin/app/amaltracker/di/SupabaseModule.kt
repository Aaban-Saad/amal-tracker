package app.amaltracker.di

import app.amaltracker.data.remote.SupabaseConfig
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.realtime.Realtime
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object SupabaseModule {
    /**
     * One client for the whole app. Only built when something asks for it,
     * so a build without Supabase keys still runs offline.
     */
    @Provides
    @Singleton
    fun supabase(): SupabaseClient {
        check(SupabaseConfig.isConfigured) {
            "Set SUPABASE_URL and SUPABASE_KEY in local.properties (see docs/SETUP.md)"
        }
        return createSupabaseClient(
            supabaseUrl = SupabaseConfig.url,
            supabaseKey = SupabaseConfig.key,
        ) {
            install(Auth)
            install(Postgrest)
            install(Realtime)
        }
    }
}
