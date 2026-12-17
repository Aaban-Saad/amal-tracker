# Setup

Steps that need your own accounts. Everything here stays on free plans.

## 1. Supabase (done)

The free project **amal-tracker** exists in the Singapore region.

- URL: `https://tnhsbnwuptymdeyatlix.supabase.co`
- Project ref: `tnhsbnwuptymdeyatlix`
- Publishable key: Supabase dashboard > Project Settings > API Keys (`sb_publishable_...`). It is safe to ship in the APK; row-level security protects the data.

Add these to `local.properties` in the repo root (this file is git-ignored):

```properties
SUPABASE_URL=https://tnhsbnwuptymdeyatlix.supabase.co
SUPABASE_KEY=sb_publishable_...
GOOGLE_WEB_CLIENT_ID=...apps.googleusercontent.com
```

For CI, add the same three as repository **variables** (Settings > Secrets and variables > Actions > Variables).

### Supabase CLI

Migrations live in `supabase/migrations/`. Install the CLI and link it once:

```sh
npm install -g supabase        # or: brew install supabase/tap/supabase, scoop install supabase
supabase login
supabase link --project-ref tnhsbnwuptymdeyatlix
supabase db push               # applies new migrations
```

## 2. Shared signing key

Google sign-in checks the SHA-1 of the key that signed the APK, and Android only installs an update signed with the same key. So every build should use one key.

```sh
keytool -genkeypair -v -keystore amal-signing.jks -alias amal \
  -keyalg RSA -keysize 2048 -validity 10000
keytool -list -v -keystore amal-signing.jks -alias amal   # note the SHA-1
```

Keep `amal-signing.jks` and its passwords safe, outside the repo. Then:

- On your laptop, add to `local.properties`:
  ```properties
  SIGNING_KEYSTORE=/full/path/to/amal-signing.jks
  SIGNING_STORE_PASSWORD=...
  SIGNING_KEY_ALIAS=amal
  SIGNING_KEY_PASSWORD=...
  ```
- In GitHub, add repository **secrets**: `SIGNING_KEYSTORE_BASE64` (output of `base64 -w0 amal-signing.jks`), `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS`, `SIGNING_KEY_PASSWORD`.

## 3. Google sign-in

In [Google Cloud Console](https://console.cloud.google.com/):

1. Create a project, for example "Amal Tracker".
2. **Google Auth Platform > Branding**: app name, support email. **Audience**: External. While in testing, add your and your wife's Gmail addresses as test users.
3. **Clients > Create client > Web application**, name "Supabase". Under *Authorized redirect URIs* add `https://tnhsbnwuptymdeyatlix.supabase.co/auth/v1/callback`. Copy the **client ID** and **client secret**.
4. **Clients > Create client > Android**: package name `app.amaltracker`, SHA-1 from step 2 above.

In the Supabase dashboard, **Authentication > Sign In / Providers > Google**:

1. Turn it on.
2. Client IDs: paste the **Web** client ID.
3. Client secret: paste the Web client secret.
4. Save.

Then put the Web client ID in `GOOGLE_WEB_CLIENT_ID` (local.properties and the GitHub variable). The app passes it to Credential Manager, gets an ID token from Google and hands it to Supabase. Sign-in is built (M2); until this ID is set, the app's sign-in button says it isn't set up yet.

The Android client from step 4 needs no value in the app: Google matches it by package name and the SHA-1 of the signing key (`CD:96:DC:01:9B:99:DD:3F:9D:A2:45:DB:4A:0A:15:B7:3A:18:E5:D8` for the shared key). A build signed with any other key gets a sign-in error.

## 4. Database migrations

`supabase/migrations/` holds the schema. The M2 migration is already applied to the project. Apply new ones with `supabase db push` (section 1).

## 5. Keep-alive and backups (GitHub Actions)

- **Keep-alive** (`.github/workflows/keep-alive.yml`) calls `keep_alive()` twice a week so the free project doesn't pause. It uses the `SUPABASE_URL` and `SUPABASE_KEY` repository **variables**.
- **Backup** (`.github/workflows/backup.yml`) dumps the database every Friday, encrypts it and keeps it 90 days as a workflow artifact. Add two repository **secrets**:
  - `SUPABASE_DB_URL`: Supabase dashboard > Connect > **Session pooler** connection string, with your database password filled in. (The direct connection is IPv6-only, which GitHub runners can't reach.)
  - `BACKUP_PASSPHRASE`: a long random passphrase. Keep a copy outside GitHub: without it a backup can't be opened.
- Restore a backup: `gpg -d backup.sql.gz.gpg | gunzip | psql "<connection string>"`.
