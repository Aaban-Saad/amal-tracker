# Amal Tracker

A free Android app to log daily ibadah, build habits and compete kindly in small groups. Your qalb is a glowing tree on a floating island that thrives with consistency.

- Kotlin, Jetpack Compose, Material 3, Hilt
- Offline first on Room, synced to Supabase (free plan) with supabase-kt
- Google sign-in
- APKs ship through GitHub Releases

## Modules

| Module | What it holds |
| --- | --- |
| `domain/` | Pure Kotlin rules: categories, salah tiers, qalb tree moods, and later recurrence and scoring. No Android imports, so it tests on any JVM. |
| `app/` | The Android app: Compose UI and theme, Room, Supabase client, Hilt wiring. |
| `supabase/` | Supabase CLI config and SQL migrations. |

## Build

```sh
./gradlew :domain:test :app:testDebugUnitTest   # unit tests
./gradlew :app:assembleDebug                    # app/build/outputs/apk/debug/
```

Every push and pull request runs the same steps in GitHub Actions and uploads the debug APK as a build artifact.

To talk to Supabase, put the keys in `local.properties` (see [docs/SETUP.md](docs/SETUP.md)). Without them the app still builds and runs offline.

## Design

The UI follows the dark, glassy prototype: night gradients, frosted glass cards, soft glows, a floating pill nav, and the Outfit font. Tokens live in `app/src/main/kotlin/app/amaltracker/ui/theme/`.
