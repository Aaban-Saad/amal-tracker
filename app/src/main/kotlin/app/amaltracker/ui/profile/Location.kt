package app.amaltracker.ui.profile

import app.amaltracker.i18n.trRaw
import app.amaltracker.i18n.tr
import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import app.amaltracker.ui.common.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import app.amaltracker.domain.CITIES
import app.amaltracker.domain.City
import app.amaltracker.ui.amals.fieldColors
import app.amaltracker.ui.common.Divider
import app.amaltracker.ui.common.Glyph
import app.amaltracker.ui.common.GlyphIcon
import app.amaltracker.ui.common.SecondaryButton
import app.amaltracker.ui.common.SettingRow
import app.amaltracker.ui.theme.AmalColors
import app.amaltracker.ui.theme.AmalRadii
import app.amaltracker.ui.theme.glass
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

data class Place(val latitude: Double, val longitude: Double, val name: String)

/** Coarse location from the phone, no Google services needed. Null if off or unavailable. */
@SuppressLint("MissingPermission")
suspend fun currentLocation(context: Context): Location? {
    val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    if (!granted) return null
    val lm = context.getSystemService(LocationManager::class.java) ?: return null
    val providers = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER, LocationManager.PASSIVE_PROVIDER)
        .filter { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) }
    providers.firstNotNullOfOrNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }?.let { return it }
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
    val provider = providers.firstOrNull() ?: return null
    return withTimeoutOrNull(10_000) {
        suspendCancellableCoroutine { cont ->
            lm.getCurrentLocation(provider, null, context.mainExecutor) { cont.resume(it) }
        }
    }
}

/** "Use my location" plus a searchable list of cities. */
@Composable
fun LocationPicker(onPicked: (Place) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }

    fun fetch() {
        status = tr("Finding you…")
        scope.launch {
            val loc = currentLocation(context)
            if (loc == null) {
                status = tr("Couldn't get a location. Pick your city below.")
            } else {
                status = null
                onPicked(Place(loc.latitude, loc.longitude, trRaw("My location ({0})", "%.2f, %.2f".format(Locale.US, loc.latitude, loc.longitude))))
            }
        }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) fetch() else status = tr("Location is off. Pick your city below.")
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SecondaryButton(tr("Use my location"), glyph = Glyph.Pin) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) fetch()
            else permission.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
        }
        status?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2) }
        OutlinedTextField(
            value = query, onValueChange = { query = it }, singleLine = true,
            label = { Text(tr("Or search a city")) },
            modifier = Modifier.fillMaxWidth(), colors = fieldColors(), shape = RoundedCornerShape(AmalRadii.Field),
        )
        val matches = CITIES.filter { query.isBlank() || it.label.contains(query.trim(), ignoreCase = true) }
        Column(
            Modifier.fillMaxWidth().heightIn(max = 260.dp).glass().verticalScroll(rememberScrollState()),
        ) {
            matches.forEachIndexed { i, c: City ->
                if (i > 0) Divider()
                SettingRow(
                    c.name, c.country,
                    leading = { GlyphIcon(Glyph.Pin, size = 18.dp, color = AmalColors.ink2) },
                    trailing = null,
                    onClick = { onPicked(Place(c.latitude, c.longitude, c.label)) },
                )
            }
            if (matches.isEmpty()) Text(tr("No match"), Modifier.padding(16.dp), color = AmalColors.ink2)
        }
    }
}
