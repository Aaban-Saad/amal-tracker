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
import io.github.jan.supabase.compose.auth.ComposeAuth
import io.github.jan.supabase.compose.auth.googleNativeLogin
import io.github.jan.supabase.serializer.KotlinXSerializer
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNamingStrategy
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object SupabaseModule {
    /**
     * One client for the whole app. Only built when something asks for it,
     * so a build without Supabase keys still runs offline.
     */
    /** Room fields in snake_case are the server's columns; every field is sent so upserts overwrite. */
    @OptIn(ExperimentalSerializationApi::class)
    val json = Json {
        namingStrategy = JsonNamingStrategy.SnakeCase
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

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
            defaultSerializer = KotlinXSerializer(json)
            install(Auth)
            install(Postgrest)
            install(Realtime)
            install(ComposeAuth) {
                if (SupabaseConfig.googleWebClientId.isNotBlank()) googleNativeLogin(serverClientId = SupabaseConfig.googleWebClientId)
            }
        }
    }
}
