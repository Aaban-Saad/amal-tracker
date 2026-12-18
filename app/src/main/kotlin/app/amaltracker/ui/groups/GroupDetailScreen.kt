package app.amaltracker.ui.groups

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.amaltracker.data.repo.AmalInfo
import app.amaltracker.data.repo.AmalState
import app.amaltracker.data.repo.BoardPeriod
import app.amaltracker.data.repo.BoardRow
import app.amaltracker.data.repo.FeedCard
import app.amaltracker.data.repo.GroupRepository
import app.amaltracker.data.repo.GroupView
import app.amaltracker.data.repo.MemberView
import app.amaltracker.data.repo.Snapshot
import app.amaltracker.domain.GrowthStage
import app.amaltracker.domain.Levels
import app.amaltracker.domain.NafsMood
import app.amaltracker.domain.SalahProfile
import app.amaltracker.domain.SalahTier
import app.amaltracker.domain.percent
import app.amaltracker.ui.MainViewModel
import app.amaltracker.ui.amals.fieldColors
import app.amaltracker.ui.common.AmalTile
import app.amaltracker.ui.common.Avatar
import app.amaltracker.ui.common.StepCircle
import app.amaltracker.ui.common.Tone
import app.amaltracker.ui.common.Chip
import app.amaltracker.ui.common.Divider
import app.amaltracker.ui.common.GlassCard
import app.amaltracker.ui.common.Glyph
import app.amaltracker.ui.common.GlyphIcon
import app.amaltracker.ui.common.InfoCard
import app.amaltracker.ui.common.PrimaryButton
import app.amaltracker.ui.common.RoundIconButton
import app.amaltracker.ui.common.ScreenHeader
import app.amaltracker.ui.common.SecondaryButton
import app.amaltracker.ui.common.SectionTitle
import app.amaltracker.ui.common.Segmented
import app.amaltracker.ui.common.Tag
import app.amaltracker.ui.common.TickOrb
import app.amaltracker.ui.common.ToggleRow
import app.amaltracker.ui.nafs.NafsIsland
import app.amaltracker.ui.theme.AmalColors
import app.amaltracker.ui.theme.AmalRadii
import app.amaltracker.ui.theme.AmalSpacing
import app.amaltracker.ui.theme.glass
import app.amaltracker.ui.theme.glassSelected
import app.amaltracker.ui.theme.press
import app.amaltracker.ui.today.AmalSheet
import app.amaltracker.ui.today.pct
import java.time.DayOfWeek
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

private enum class Section(val label: String) { BOARD("Board"), FEED("Feed"), AMALS("Amals"), MEMBERS("Members") }

private val FEED_TIME = DateTimeFormatter.ofPattern("EEE h a")

@Composable
fun GroupDetailScreen(
    s: Snapshot,
    vm: MainViewModel,
    gid: String,
    onBack: () -> Unit,
    onNewAmal: () -> Unit,
    onEditAmal: (String) -> Unit,
    onMember: (String) -> Unit,
) {
    val groups by vm.groups.groups.collectAsStateWithLifecycle()
    val g = groups.firstOrNull { it.id == gid }
    var section by rememberSaveable { mutableStateOf(Section.BOARD) }
    var settings by remember { mutableStateOf(false) }

    // Live while open: any change to a log the user can read triggers a pull.
    LaunchedEffect(gid) { runCatching { vm.groups.watchLogs() } }
    LaunchedEffect(gid) { runCatching { vm.syncer.syncNow() } }

    Column {
        ScreenHeader(g?.group?.name ?: "Group", onBack = onBack) {
            if (g?.isAdmin == true) RoundIconButton(Glyph.Edit, "Group settings", size = 44.dp) { settings = true }
        }
        if (g == null) {
            Text(
                "You're no longer in this group.", style = MaterialTheme.typography.bodyMedium, color = AmalColors.ink2,
                modifier = Modifier.padding(20.dp),
            )
            return@Column
        }
        Segmented(Section.entries, section, { it.label }, Modifier.padding(horizontal = AmalSpacing.screen)) { section = it }
        Column(
            Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = AmalSpacing.screen).padding(top = 14.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when (section) {
                Section.BOARD -> Board(vm, g, onMember)
                Section.FEED -> Feed(vm, g)
                Section.AMALS -> Amals(s, vm, g, onNewAmal, onEditAmal)
                Section.MEMBERS -> Members(vm, g, onMember, onLeft = onBack)
            }
        }
    }
    if (settings && g != null) SettingsSheet(vm, g) { settings = false }
}

// ---------------------------------------------------------------- board

@Composable
private fun Board(vm: MainViewModel, g: GroupView, onMember: (String) -> Unit) {
    var period by rememberSaveable { mutableStateOf(BoardPeriod.WEEK) }
    val version by vm.groups.dataVersion.collectAsStateWithLifecycle(null)
    val rows by produceState<List<BoardRow>?>(null, g.id, period, version) { value = vm.groups.board(g.id, period) }
    Segmented(BoardPeriod.entries, period, { it.label }) { period = it }
    val week = g.weekStart.getDisplayName(TextStyle.FULL, Locale.getDefault())
    Text(
        when (period) {
            BoardPeriod.WEEK -> "This week, from $week. Everyone is scored against their own best day."
            BoardPeriod.MONTH -> "This month so far."
            BoardPeriod.ALL -> "Since the group began, or since each person joined."
        },
        style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2,
    )
    val list = rows
    if (list == null) {
        Text("Scoring…", style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2)
        return
    }
    if (g.set.isEmpty()) InfoCard(Glyph.Tree, "No amals yet", "The group scores only its own amal set. Add some under Amals.")
    list.forEachIndexed { i, r -> BoardRowView(i + 1, r) { onMember(r.member.userId) } }
}

@Composable
private fun BoardRowView(rank: Int, r: BoardRow, onClick: () -> Unit) {
    val m = r.member
    val res = r.result
    val shape = RoundedCornerShape(AmalRadii.Row)
    Row(
        Modifier.fillMaxWidth().then(if (m.isMe) Modifier.glassSelected(shape) else Modifier.glass(shape)).press(scale = 0.985f, onClick = onClick).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        RankBadge(rank)
        val stage = GrowthStage.forLevel(Levels.levelFor(res.xp))
        NafsIsland(
            NafsMood.fromHealth(res.health.roundToInt()), Modifier.width(46.dp),
            stage = stage, resting = res.excusedToday, lantern = stage.hasLantern, animate = false,
        )
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(m.name + if (m.isMe) " (you)" else "", style = MaterialTheme.typography.bodyLarge, maxLines = 1)
                if (res.excusedToday) Tag("Excused", Tone.Rest)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                GlyphIcon(Glyph.Flame, size = 14.dp, color = AmalColors.warm, stroke = 2.2f)
                Text(
                    if (m.scoreOnly) "${res.streak} days" else "${res.streak} days · ${res.done} done",
                    style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2,
                )
            }
        }
        Text(
            pct(res.score) + if (res.score != null) "%" else "",
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Normal),
            color = if (rank == 1) AmalColors.warm else AmalColors.ink,
        )
    }
}

/** The place on the board: a gold medal for first, a soft disc for the rest. */
@Composable
private fun RankBadge(rank: Int) {
    Box(
        Modifier.size(28.dp).clip(CircleShape).background(if (rank == 1) AmalColors.warmSoft else AmalColors.surface2),
        contentAlignment = Alignment.Center,
    ) {
        Text("$rank", style = MaterialTheme.typography.labelMedium, color = if (rank == 1) AmalColors.onWarmSoft else AmalColors.ink2)
    }
}

// ---------------------------------------------------------------- feed

@Composable
private fun Feed(vm: MainViewModel, g: GroupView) {
    val version by vm.groups.dataVersion.collectAsStateWithLifecycle(null)
    val cards by produceState<List<FeedCard>?>(null, g.id, version) { value = vm.groups.feed(g.id) }
    val list = cards ?: return Text("Loading…", style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2)
    if (list.isEmpty()) {
        InfoCard(Glyph.Sun, "Nothing this week yet", "Ticks of the group's amals show here as people log them. Members who share only their score don't appear.")
    }
    list.forEach { c ->
        GlassCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Avatar(c.member.name, 34.dp, highlight = c.member.isMe)
                Text(c.member.name + if (c.member.isMe) " (you)" else "", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Text(c.at.format(FEED_TIME), style = MaterialTheme.typography.labelSmall, color = AmalColors.ink2)
            }
            Spacer(Modifier.height(8.dp))
            c.items.forEach { item ->
                Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlyphIcon(Glyph.Check, size = 16.dp, color = AmalColors.accent, stroke = 2.4f)
                    Text(item.amalName, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    if (item.late) Tag("logged later", Tone.Warm)
                    Text(item.result, style = MaterialTheme.typography.bodyMedium, color = AmalColors.accent)
                }
            }
        }
    }
}

// ---------------------------------------------------------------- amals

@Composable
private fun Amals(s: Snapshot, vm: MainViewModel, g: GroupView, onNewAmal: () -> Unit, onEditAmal: (String) -> Unit) {
    var adding by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<String?>(null) }
    Text(
        "The group scores these, with its own weights. They show on every member's Today; one tick counts everywhere.",
        style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2,
    )
    if (g.set.isEmpty()) InfoCard(Glyph.Plus, "No amals yet", if (g.isAdmin) "Add built-ins, your own amals, or make new ones for the group." else "An admin adds the group's amals.")
    if (g.set.isNotEmpty()) GlassCard(padding = 0.dp) {
        g.set.forEachIndexed { i, e ->
            val a = s.amal(e.templateId)
            if (i > 0) Divider()
            Row(
                Modifier.fillMaxWidth().press(enabled = g.isAdmin, scale = 0.985f) { selected = e.templateId }.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (a != null) AmalTile(a, size = 40.dp)
                Column(Modifier.weight(1f)) {
                    Text(a?.name ?: "Syncing…", style = MaterialTheme.typography.bodyLarge)
                    val weight = e.weightOverride ?: a?.latest?.weight
                    val required = e.required ?: a?.latest?.required ?: true
                    Text(
                        listOfNotNull(a?.category?.displayName, weight?.let { "weight $it" }, if (required) null else "optional").joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2,
                    )
                }
                if (a?.isGroupOwned == true) Tag("Group's own", Tone.Rest)
                if (g.isAdmin) GlyphIcon(Glyph.Chevron, size = 16.dp, color = AmalColors.ink3)
            }
        }
    }
    if (g.isAdmin) {
        Spacer(Modifier.height(4.dp))
        PrimaryButton("Add an amal", glyph = Glyph.Plus) { adding = true }
    }
    if (adding) AddSheet(s, vm, g, onNew = { adding = false; onNewAmal() }) { adding = false }
    selected?.let { tid ->
        val e = g.set.firstOrNull { it.templateId == tid }
        if (e == null) selected = null
        else EntrySheet(vm, g, s.amal(tid), e, onEdit = { selected = null; onEditAmal(tid) }) { selected = null }
    }
}

@Composable
private fun AddSheet(s: Snapshot, vm: MainViewModel, g: GroupView, onNew: () -> Unit, onDismiss: () -> Unit) {
    val inSet = remember(g.set) { g.set.map { it.templateId }.toSet() }
    val choices = s.amals.filter { (it.isBuiltIn || it.mine) && !it.replacement && (it.isBuiltIn || it.state == AmalState.ACTIVE) }
        .sortedWith(compareBy({ !it.isBuiltIn }, { it.category.ordinal }, { it.user?.sortOrder ?: 0 }))
    val picked = remember { mutableStateListOf<String>() }
    val count = picked.size
    AmalSheet(
        onDismiss,
        footer = {
            PrimaryButton(
                when (count) {
                    0 -> "Pick amals to add"
                    1 -> "Add 1 amal"
                    else -> "Add $count amals"
                },
                enabled = count > 0,
                glyph = Glyph.Plus,
            ) {
                val ids = choices.map { it.id }.filter { it in picked }
                val message = if (ids.size == 1) "${choices.first { it.id == ids[0] }.name} added. It's on everyone's Today."
                else "${ids.size} amals added. They're on everyone's Today."
                vm.group(message) { addToSet(g.id, ids) }
                onDismiss()
            }
        },
    ) {
        Text("Add to ${g.group.name}", style = MaterialTheme.typography.titleLarge)
        Text(
            "Tick as many as you like, then add them together.",
            style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2, modifier = Modifier.padding(top = 4.dp),
        )
        Spacer(Modifier.height(12.dp))
        SecondaryButton("Make a new amal for the group", glyph = Glyph.Plus, onClick = onNew)
        SectionTitle("Built in and your own")
        GlassCard(padding = 0.dp) {
            choices.forEachIndexed { i, a ->
                if (i > 0) Divider()
                val added = a.id in inSet
                AmalLine(
                    a,
                    when {
                        added -> "In the group"
                        a.isBuiltIn -> "Built in"
                        else -> "Yours"
                    },
                    on = added || a.id in picked,
                    enabled = !added,
                ) { if (a.id in picked) picked.remove(a.id) else picked.add(a.id) }
            }
        }
    }
}

@Composable
private fun AmalLine(a: AmalInfo, note: String, on: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.55f)
            .press(enabled = enabled, label = a.name, role = Role.Checkbox, scale = 0.985f, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AmalTile(a, size = 38.dp)
        Column(Modifier.weight(1f)) {
            Text(a.name, style = MaterialTheme.typography.bodyLarge)
            Text(note, style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2)
        }
        TickOrb(on, size = 24.dp)
    }
}

@Composable
private fun EntrySheet(
    vm: MainViewModel,
    g: GroupView,
    a: AmalInfo?,
    e: app.amaltracker.data.local.GroupAmalEntity,
    onEdit: () -> Unit,
    onDismiss: () -> Unit,
) {
    val ownWeight = a?.latest?.weight ?: 1
    val ownRequired = a?.latest?.required ?: true
    var weight by remember { mutableStateOf(e.weightOverride ?: ownWeight) }
    var required by remember { mutableStateOf(e.required ?: ownRequired) }
    var confirmRemove by remember { mutableStateOf(false) }
    AmalSheet(onDismiss) {
        Text(a?.name ?: "Amal", style = MaterialTheme.typography.titleLarge)
        Text("For this group only. Changes apply to every week, past ones too.", style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2)
        Spacer(Modifier.height(12.dp))
        Stepper("Weight", weight, 1, 20) { weight = it }
        Spacer(Modifier.height(8.dp))
        GlassCard(padding = 0.dp) {
            ToggleRow("Required", if (required) "Counts every time it is due" else "Optional: counts only when done", required) { required = it }
        }
        Spacer(Modifier.height(12.dp))
        PrimaryButton("Save") {
            vm.group("Saved") {
                updateSetEntry(g.id, e.templateId, weight.takeIf { it != ownWeight }, required.takeIf { it != ownRequired })
            }
            onDismiss()
        }
        Spacer(Modifier.height(8.dp))
        if (a?.isGroupOwned == true) {
            SecondaryButton("Edit name, goal or repeat", onClick = onEdit)
            Spacer(Modifier.height(8.dp))
        }
        SecondaryButton("Archive from the group", color = AmalColors.error) { confirmRemove = true }
    }
    if (confirmRemove) {
        Confirm(
            "Archive ${a?.name ?: "this amal"}?",
            "It leaves the group's set from today. Past weeks keep their scores, and everyone's logs stay.",
            "Archive",
            onDismiss = { confirmRemove = false },
        ) {
            vm.group("Archived from the group") { removeFromSet(g.id, e.templateId) }
            confirmRemove = false
            onDismiss()
        }
    }
}

// ---------------------------------------------------------------- members

@Composable
private fun Members(vm: MainViewModel, g: GroupView, onMember: (String) -> Unit, onLeft: () -> Unit) {
    val context = LocalContext.current
    var leaving by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    val code = g.group.inviteCode
    val link = GroupRepository.LINK + code

    GlassCard {
        Text("Invite code", style = MaterialTheme.typography.labelMedium, color = AmalColors.ink2)
        Text(code, style = MaterialTheme.typography.headlineMedium.copy(fontFamily = FontFamily.Monospace, letterSpacing = 3.sp), color = AmalColors.accent)
        Text("Anyone with the code or link can join.", style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("Share link", false, glyph = Glyph.Share) { share(context, g.group.name, link, code) }
            Chip("Copy", false) {
                (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Invite", link))
                vm.toast("Link copied")
            }
            if (g.isAdmin) Chip("New code", false) { vm.group("New code made. The old one no longer works.") { regenerateCode(g.id) } }
        }
    }

    SectionTitle("Members", trailing = "${g.members.size}")
    GlassCard(padding = 0.dp) {
        g.members.forEachIndexed { i, m ->
            if (i > 0) Divider()
            Row(
                Modifier.fillMaxWidth().press(scale = 0.985f) { onMember(m.userId) }.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Avatar(m.name, 38.dp, highlight = m.isMe)
                Column(Modifier.weight(1f)) {
                    Text(m.name + if (m.isMe) " (you)" else "", style = MaterialTheme.typography.bodyLarge)
                    if (m.scoreOnly) Text("Shares only their score", style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2)
                }
                if (m.role != "member") Tag(m.role.replaceFirstChar { it.uppercase() }, Tone.Warm)
                GlyphIcon(Glyph.Chevron, size = 16.dp, color = AmalColors.ink3)
            }
        }
    }
    Spacer(Modifier.height(8.dp))
    if (g.isOwner) {
        SecondaryButton("Delete group", color = AmalColors.error) { deleting = true }
        Text("To leave, hand the group to someone else first: open a member and tap Manage member.", style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2)
    } else {
        SecondaryButton("Leave group", color = AmalColors.error) { leaving = true }
    }

    if (leaving) {
        Confirm(
            "Leave ${g.group.name}?",
            "Its amals leave your Today. Your logs stay in your own history.",
            "Leave", onDismiss = { leaving = false },
        ) {
            leaving = false
            vm.group("You left the group", onDone = { _: Unit -> onLeft() }) { leave(g.id) }
        }
    }
    if (deleting) {
        Confirm(
            "Delete ${g.group.name}?",
            "Everyone leaves the group and its board goes. Everyone's logs stay in their own history.",
            "Delete", onDismiss = { deleting = false },
        ) {
            deleting = false
            vm.group("Group deleted", onDone = { _: Unit -> onLeft() }) { delete(g.id) }
        }
    }
}

private fun share(context: Context, name: String, link: String, code: String) {
    val text = "Join my group \"$name\" on Amal Tracker: $link\n(or enter the code $code under Groups)"
    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Invite to $name"))
}

@Composable
internal fun MemberSheet(vm: MainViewModel, g: GroupView, m: MemberView, onDismiss: () -> Unit) {
    var transferring by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf(false) }
    AmalSheet(onDismiss) {
        Text(m.name, style = MaterialTheme.typography.titleLarge)
        Text(m.role.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2)
        Spacer(Modifier.height(14.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (g.isOwner) {
                if (m.role == "member") {
                    SecondaryButton("Make admin") { vm.group("${m.name} is an admin now") { setRole(g.id, m.userId, "admin") }; onDismiss() }
                } else {
                    SecondaryButton("Make a member again") { vm.group("${m.name} is a member now") { setRole(g.id, m.userId, "member") }; onDismiss() }
                }
                SecondaryButton("Hand the group to ${m.name}") { transferring = true }
            }
            SecondaryButton("Remove from group", color = AmalColors.error) { removing = true }
        }
        Text("Admins manage the amal set and members. Only the owner changes roles or deletes the group.", style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2, modifier = Modifier.padding(top = 10.dp))
    }
    if (transferring) {
        Confirm("Hand the group to ${m.name}?", "They become the owner and you become an admin.", "Hand over", onDismiss = { transferring = false }) {
            vm.group("${m.name} owns the group now") { transfer(g.id, m.userId) }
            transferring = false
            onDismiss()
        }
    }
    if (removing) {
        Confirm("Remove ${m.name}?", "They leave the group. Their logs stay in their own history.", "Remove", onDismiss = { removing = false }) {
            vm.group("${m.name} was removed") { removeMember(g.id, m.userId) }
            removing = false
            onDismiss()
        }
    }
}

// ---------------------------------------------------------------- settings

@Composable
private fun SettingsSheet(vm: MainViewModel, g: GroupView, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(g.group.name) }
    var week by remember { mutableStateOf(g.weekStart) }
    val tiers = remember { mutableStateMapOf<String, Int>().apply { putAll(g.tiers) } }
    AmalSheet(onDismiss) {
        Text("Group settings", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            name, { name = it.take(60) }, label = { Text("Name") }, singleLine = true,
            colors = fieldColors(), shape = RoundedCornerShape(AmalRadii.Field), modifier = Modifier.fillMaxWidth(),
        )
        SectionTitle("Week starts on")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY, DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY).forEach { d ->
                Chip(d.getDisplayName(TextStyle.SHORT, Locale.getDefault()), week == d) { week = d }
            }
        }
        SalahProfile.entries.forEach { scale ->
            SectionTitle(if (scale == SalahProfile.MOSQUE) "Mosque scale" else "Home scale", trailing = "% of full")
            SalahTier.forProfile(scale).filter { it != SalahTier.MISSED && it != SalahTier.BEST }.forEach { t ->
                val key = "${scale.name.lowercase()}.${t.name}"
                val base = t.percent(scale) ?: 0
                Stepper(t.label(scale), t.percent(scale, tiers) ?: base, 0, 100, step = 5) { v ->
                    if (v == base) tiers.remove(key) else tiers[key] = v
                }
                Spacer(Modifier.height(6.dp))
            }
        }
        Text("The best tier is always 100%. Changes rescore every week.", style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2)
        Spacer(Modifier.height(12.dp))
        PrimaryButton("Save", enabled = name.isNotBlank()) {
            val t = tiers.toMap()
            vm.group("Saved") { update(g.id, name, week, t) }
            onDismiss()
        }
    }
}

private fun SalahTier.label(scale: SalahProfile) = (if (scale == SalahProfile.MOSQUE) mosqueLabel else homeLabel) ?: name

// ---------------------------------------------------------------- shared bits

@Composable
private fun Stepper(label: String, value: Int, min: Int, max: Int, step: Int = 1, onChange: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(AmalRadii.Option)).background(AmalColors.surface2.copy(alpha = 0.5f))
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        StepCircle(Glyph.Minus, "Less $label", enabled = value > min) { onChange((value - step).coerceAtLeast(min)) }
        Text("$value", style = MaterialTheme.typography.titleMedium, modifier = Modifier.width(56.dp), textAlign = TextAlign.Center)
        StepCircle(Glyph.Plus, "More $label", enabled = value < max) { onChange((value + step).coerceAtMost(max)) }
    }
}

@Composable
private fun Confirm(title: String, body: String, action: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AmalColors.surface,
        shape = RoundedCornerShape(AmalRadii.Sheet),
        title = { Text(title) },
        text = { Text(body, color = AmalColors.ink2) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(action, color = AmalColors.error) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
