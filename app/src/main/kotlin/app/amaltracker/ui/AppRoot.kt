package app.amaltracker.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.navArgument
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import app.amaltracker.data.local.DayScoreEntity
import app.amaltracker.data.repo.AppState
import app.amaltracker.data.repo.Snapshot
import app.amaltracker.ui.amals.AmalEditorScreen
import app.amaltracker.ui.amals.MyAmalsScreen
import app.amaltracker.ui.common.Glyph
import app.amaltracker.ui.common.GlyphIcon
import app.amaltracker.ui.excuses.ExcusesScreen
import app.amaltracker.ui.groups.GroupDetailScreen
import app.amaltracker.ui.groups.GroupsTab
import app.amaltracker.ui.nafs.NafsScreen
import app.amaltracker.ui.stats.StatsScreen
import app.amaltracker.ui.onboarding.OnboardingScreen
import app.amaltracker.ui.profile.PrayerSettingsScreen
import app.amaltracker.ui.profile.ProfileScreen
import app.amaltracker.ui.theme.AmalColors
import app.amaltracker.ui.theme.AmalSpacing
import app.amaltracker.ui.theme.Backdrop
import app.amaltracker.ui.theme.BackdropBox
import app.amaltracker.ui.theme.PillShape
import app.amaltracker.ui.theme.glass
import app.amaltracker.ui.theme.glow
import app.amaltracker.ui.today.TodayScreen
import java.time.LocalDate

@Composable
fun AppRoot(vm: MainViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val cache by vm.dayScores.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }

    Box(Modifier.fillMaxSize()) {
        when (val st = state) {
            AppState.Loading -> BackdropBox(Backdrop.Today) {}
            AppState.NeedsSetup -> OnboardingScreen(vm)
            is AppState.Ready -> Main(st.snapshot, cache, vm)
        }
        SnackbarHost(
            snackbar,
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 96.dp, start = 16.dp, end = 16.dp),
        ) { Snackbar(it, containerColor = AmalColors.NightRaised, contentColor = AmalColors.TextPrimary) }
    }
}

@Composable
private fun Main(s: Snapshot, cache: Map<LocalDate, DayScoreEntity>, vm: MainViewModel) {
    val nav = rememberNavController()
    val pendingJoin by vm.pendingJoin.collectAsStateWithLifecycle()
    // An invite link opened while deep in a screen: go back to the tabs so the join dialog shows.
    LaunchedEffect(pendingJoin) { if (pendingJoin != null) nav.popBackStack("tabs", inclusive = false) }
    NavHost(nav, startDestination = "tabs") {
        composable("tabs") {
            Tabs(
                s, cache, vm,
                onNewAmal = { nav.navigate("editor") },
                onMyAmals = { nav.navigate("myamals") },
                onExcuses = { nav.navigate("excuses") },
                onPrayer = { nav.navigate("prayer") },
                onGroup = { nav.navigate("group/$it") },
            )
        }
        composable("group/{gid}") { entry ->
            val gid = entry.arguments?.getString("gid").orEmpty()
            BackdropBox(Backdrop.Purple) {
                GroupDetailScreen(
                    s, vm, gid, onBack = { nav.popBackStack() },
                    onNewAmal = { nav.navigate("editor?group=$gid") },
                    onEditAmal = { nav.navigate("editor?id=$it&group=$gid") },
                )
            }
        }
        composable(
            "editor?id={id}&replace={replace}&group={group}",
            arguments = listOf(
                navArgument("id") { type = NavType.StringType; nullable = true; defaultValue = null },
                navArgument("replace") { type = NavType.StringType; nullable = true; defaultValue = null },
                navArgument("group") { type = NavType.StringType; nullable = true; defaultValue = null },
            ),
        ) { entry ->
            val id = entry.arguments?.getString("id")
            val replace = entry.arguments?.getString("replace")
            val group = entry.arguments?.getString("group")
            BackdropBox(if (group != null) Backdrop.Purple else Backdrop.Today) {
                AmalEditorScreen(
                    s, vm, editId = id, replaceId = replace, groupId = group,
                    onDone = { nav.popBackStack() },
                    onReplaceType = { old -> nav.popBackStack(); nav.navigate("editor?replace=$old") },
                )
            }
        }
        composable("myamals") {
            BackdropBox(Backdrop.Today) {
                MyAmalsScreen(s, vm, onBack = { nav.popBackStack() }, onNew = { nav.navigate("editor") }, onEdit = { nav.navigate("editor?id=$it") })
            }
        }
        composable("excuses") {
            BackdropBox(Backdrop.Night) { ExcusesScreen(s, vm, onBack = { nav.popBackStack() }) }
        }
        composable("prayer") {
            BackdropBox(Backdrop.Dawn) { PrayerSettingsScreen(s, vm, onBack = { nav.popBackStack() }) }
        }
    }
}

private enum class Tab(val label: String, val glyph: Glyph, val backdrop: Backdrop) {
    TODAY("Today", Glyph.Sun, Backdrop.Today),
    GROUPS("Groups", Glyph.People, Backdrop.Purple),
    NAFS("Qalb", Glyph.Tree, Backdrop.Night),
    STATS("Stats", Glyph.Bars, Backdrop.Blue),
    PROFILE("Profile", Glyph.Person, Backdrop.Night),
}

@Composable
private fun Tabs(
    s: Snapshot,
    cache: Map<LocalDate, DayScoreEntity>,
    vm: MainViewModel,
    onNewAmal: () -> Unit,
    onMyAmals: () -> Unit,
    onExcuses: () -> Unit,
    onPrayer: () -> Unit,
    onGroup: (String) -> Unit,
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val pendingJoin by vm.pendingJoin.collectAsStateWithLifecycle()
    LaunchedEffect(pendingJoin) { if (pendingJoin != null) tab = Tab.GROUPS.ordinal }
    val current = Tab.entries[tab]
    val latest = cache[s.today()] ?: cache.maxByOrNull { it.key }?.value
    BackdropBox(current.backdrop) {
        when (current) {
            Tab.TODAY -> TodayScreen(s, cache, vm, onNewAmal)
            Tab.GROUPS -> GroupsTab(s, vm, onGroup)
            Tab.NAFS -> NafsScreen(s, cache)
            Tab.STATS -> StatsScreen(s, cache, vm)
            Tab.PROFILE -> ProfileScreen(s, latest?.xp ?: 0, vm, onMyAmals, onExcuses, onPrayer)
        }
        PillNav(
            selected = tab,
            onSelect = { tab = it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = AmalSpacing.screen, vertical = 16.dp),
        )
    }
}

@Composable
private fun PillNav(selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .height(AmalSpacing.navHeight)
            .glass(PillShape, fill = AmalColors.NavSurface)
            .padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.SpaceAround,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Tab.entries.forEachIndexed { i, t ->
            val on = i == selected
            Box(
                Modifier
                    .size(width = 56.dp, height = 52.dp)
                    .then(if (on) Modifier.glow(AmalColors.Glow, 0.35f) else Modifier)
                    .clickable(onClickLabel = t.label) { onSelect(i) },
                contentAlignment = Alignment.Center,
            ) {
                GlyphIcon(t.glyph, size = 24.dp, color = if (on) AmalColors.GlowLight else AmalColors.TextFaint)
            }
        }
    }
}
