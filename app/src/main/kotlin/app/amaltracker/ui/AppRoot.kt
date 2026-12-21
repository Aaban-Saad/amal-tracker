package app.amaltracker.ui

import app.amaltracker.i18n.tr
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.key
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import app.amaltracker.ui.common.rememberSky
import app.amaltracker.ui.theme.accentBrush
import app.amaltracker.ui.theme.boxShadow
import app.amaltracker.ui.theme.press
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsBottomHeight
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
import app.amaltracker.ui.groups.MemberScreen
import app.amaltracker.ui.groups.GroupsTab
import app.amaltracker.ui.nafs.NafsScreen
import app.amaltracker.ui.nafs.QalbIntro
import app.amaltracker.ui.nafs.QalbIntroPrefs
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.mutableStateOf
import app.amaltracker.ui.stats.StatsScreen
import app.amaltracker.ui.onboarding.OnboardingScreen
import app.amaltracker.ui.profile.PrayerSettingsScreen
import app.amaltracker.ui.profile.ProfileScreen
import app.amaltracker.ui.qibla.QiblaScreen
import app.amaltracker.ui.theme.AmalColors
import app.amaltracker.ui.theme.AmalSpacing
import app.amaltracker.ui.theme.BackdropBox
import app.amaltracker.ui.theme.PillShape
import app.amaltracker.ui.theme.glass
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
            AppState.Loading -> BackdropBox {}
            AppState.NeedsSetup -> OnboardingScreen(vm)
            is AppState.Ready -> Main(st.snapshot, cache, vm)
        }
        // 3-button navigation is transparent (edge to edge): give it a backdrop so scrolled content
        // doesn't run under the buttons. With gesture navigation this is only a thin strip.
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().windowInsetsBottomHeight(WindowInsets.navigationBars)
                .background(AmalColors.bg.copy(alpha = 0.94f)),
        )
        SnackbarHost(
            snackbar,
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = AmalSpacing.navClearance, start = 16.dp, end = 16.dp),
        ) { Snackbar(it, shape = PillShape, containerColor = AmalColors.ink, contentColor = AmalColors.bg) }
    }
}

@Composable
private fun Main(s: Snapshot, cache: Map<LocalDate, DayScoreEntity>, vm: MainViewModel) {
    val nav = rememberNavController()
    val pendingJoin by vm.pendingJoin.collectAsStateWithLifecycle()
    // An invite link opened while deep in a screen: go back to the tabs so the join dialog shows.
    LaunchedEffect(pendingJoin) { if (pendingJoin != null) nav.popBackStack("tabs", inclusive = false) }
    // The qalb tree introduction: once on each phone after sign-in or setup, and on request from the Qalb tab.
    val context = LocalContext.current
    var intro by rememberSaveable { mutableStateOf(!QalbIntroPrefs.seen(context)) }
    Box(Modifier.fillMaxSize()) {
    NavHost(nav, startDestination = "tabs") {
        composable("tabs") {
            Tabs(
                s, cache, vm,
                onNewAmal = { nav.navigate("editor") },
                onMyAmals = { nav.navigate("myamals") },
                onExcuses = { nav.navigate("excuses") },
                onPrayer = { nav.navigate("prayer") },
                onQibla = { nav.navigate("qibla") },
                onGroup = { nav.navigate("group/$it") },
                onIntro = { intro = true },
            )
        }
        composable("group/{gid}") { entry ->
            val gid = entry.arguments?.getString("gid").orEmpty()
            BackdropBox {
                GroupDetailScreen(
                    s, vm, gid, onBack = { nav.popBackStack() },
                    onNewAmal = { nav.navigate("editor?group=$gid") },
                    onEditAmal = { nav.navigate("editor?id=$it&group=$gid") },
                    onMember = { nav.navigate("group/$gid/member/$it") },
                )
            }
        }
        composable("group/{gid}/member/{uid}") { entry ->
            BackdropBox {
                MemberScreen(s, vm, entry.arguments?.getString("gid").orEmpty(), entry.arguments?.getString("uid").orEmpty(), onBack = { nav.popBackStack() })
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
            BackdropBox {
                AmalEditorScreen(
                    s, vm, editId = id, replaceId = replace, groupId = group,
                    onDone = { nav.popBackStack() },
                    onReplaceType = { old -> nav.popBackStack(); nav.navigate("editor?replace=$old") },
                )
            }
        }
        composable("myamals") {
            BackdropBox {
                MyAmalsScreen(s, vm, onBack = { nav.popBackStack() }, onNew = { nav.navigate("editor") }, onEdit = { nav.navigate("editor?id=$it") })
            }
        }
        composable("excuses") {
            BackdropBox { ExcusesScreen(s, vm, onBack = { nav.popBackStack() }) }
        }
        composable("prayer") {
            BackdropBox { PrayerSettingsScreen(s, vm, onBack = { nav.popBackStack() }, onQibla = { nav.navigate("qibla") }) }
        }
        composable("qibla") {
            BackdropBox { QiblaScreen(s, vm, onBack = { nav.popBackStack() }) }
        }
    }
    if (intro) QalbIntro { QalbIntroPrefs.markSeen(context); intro = false }
    }
}

private enum class Tab(val label: String, val glyph: Glyph) {
    TODAY("Today", Glyph.Sun),
    GROUPS("Groups", Glyph.People),
    NAFS("Qalb", Glyph.Tree),
    STATS("Stats", Glyph.Bars),
    PROFILE("Profile", Glyph.Person),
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
    onQibla: () -> Unit,
    onGroup: (String) -> Unit,
    onIntro: () -> Unit,
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val pendingJoin by vm.pendingJoin.collectAsStateWithLifecycle()
    LaunchedEffect(pendingJoin) { if (pendingJoin != null) tab = Tab.GROUPS.ordinal }
    val current = Tab.entries[tab]
    val latest = cache[s.today()] ?: cache.maxByOrNull { it.key }?.value
    val sky = rememberSky(s)
    BackdropBox {
        key(current) {
            Box(Modifier.fillMaxSize().enterMotion()) {
                when (current) {
                    Tab.TODAY -> TodayScreen(s, cache, vm, sky, onNewAmal, onOpenQalb = { tab = Tab.NAFS.ordinal }, onQibla = onQibla)
                    Tab.GROUPS -> GroupsTab(s, vm, sky, onGroup)
                    Tab.NAFS -> NafsScreen(s, cache, sky, onIntro)
                    Tab.STATS -> StatsScreen(s, cache, vm, sky)
                    Tab.PROFILE -> ProfileScreen(s, latest?.xp ?: 0, vm, sky, onMyAmals, onExcuses, onPrayer)
                }
            }
        }
        PillNav(
            selected = tab,
            onSelect = { tab = it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = AmalSpacing.navBottom),
        )
    }
}

/** A screen slides up 10dp and fades in when it opens, as in the template. */
private fun Modifier.enterMotion(): Modifier = composed {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) { a.animateTo(1f, tween(450, easing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f))) }
    graphicsLayer { alpha = a.value; translationY = (1f - a.value) * 10.dp.toPx() }
}

/** The floating pill tab bar: labelled tabs, the active one a glowing gradient pill. */
@Composable
private fun PillNav(selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .height(AmalSpacing.navHeight)
            .boxShadow(AmalColors.shadow, 30.dp, 37.dp, offsetY = 14.dp)
            .glass(PillShape, fill = AmalColors.nav)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Tab.entries.forEachIndexed { i, t ->
            val on = i == selected
            val a by animateFloatAsState(if (on) 1f else 0f, tween(300), label = "tab")
            Column(
                Modifier
                    .weight(1f)
                    .height(64.dp)
                    .semantics { this.selected = on }
                    .press(role = Role.Tab) { onSelect(i) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
            ) {
                Box(Modifier.size(50.dp, 32.dp), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier
                            .matchParentSize()
                            .graphicsLayer { alpha = a }
                            .boxShadow(AmalColors.glow, 14.dp, 16.dp)
                            .clip(PillShape)
                            .background(accentBrush()),
                    )
                    GlyphIcon(t.glyph, size = 21.dp, color = lerp(AmalColors.ink2, AmalColors.onAccent, a))
                }
                Text(
                    tr(t.label), style = MaterialTheme.typography.labelSmall,
                    color = if (on) AmalColors.ink else AmalColors.ink2, maxLines = 1,
                )
            }
        }
    }
}
