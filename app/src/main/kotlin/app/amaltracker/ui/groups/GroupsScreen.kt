package app.amaltracker.ui.groups

import app.amaltracker.i18n.tr
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.amaltracker.data.repo.GroupRepository
import app.amaltracker.data.repo.GroupView
import app.amaltracker.data.repo.Snapshot
import app.amaltracker.ui.MainViewModel
import app.amaltracker.ui.account.rememberGoogleSignIn
import app.amaltracker.ui.amals.fieldColors
import app.amaltracker.ui.common.GlassCard
import app.amaltracker.ui.common.Glyph
import app.amaltracker.ui.common.GlyphIcon
import app.amaltracker.ui.common.InfoCard
import app.amaltracker.ui.common.PrimaryButton
import app.amaltracker.ui.common.SecondaryButton
import app.amaltracker.ui.common.IconTile
import app.amaltracker.ui.common.Sky
import app.amaltracker.ui.common.SkyColumn
import app.amaltracker.ui.common.SkyHeader
import app.amaltracker.ui.common.Tag
import app.amaltracker.ui.common.Tone
import app.amaltracker.ui.theme.AmalRadii
import app.amaltracker.ui.theme.AmalSpacing
import app.amaltracker.ui.theme.AmalColors

/** The Groups tab: the user's groups, and making or joining one. */
@Composable
fun GroupsTab(s: Snapshot, vm: MainViewModel, sky: Sky, onOpen: (String) -> Unit) {
    val sync by vm.sync.collectAsStateWithLifecycle()
    val groups by vm.groups.groups.collectAsStateWithLifecycle()
    val pending by vm.pendingJoin.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    var creating by remember { mutableStateOf(false) }
    var joining by remember { mutableStateOf(false) }
    val signedIn = sync.userId != null && sync.userId == s.profile.id
    val signIn = rememberGoogleSignIn(vm) { vm.signedIn() }
    LaunchedEffect(pending, signedIn) { if (pending != null && signedIn) joining = true }

    SkyColumn(sky, 138.dp) {
        SkyHeader(sky, tr("Groups"), tr("Grow together, fairly"))
        Column(Modifier.padding(horizontal = AmalSpacing.screen), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            GroupsBody(signedIn, groups, busy, signIn, onOpen, onCreate = { creating = true }, onJoin = { joining = true })
        }
    }

    if (creating) {
        TextDialog(tr("Name your group"), tr("Family, Friday circle…"), tr("Make it"), initial = "", onDismiss = { creating = false }) { name ->
            creating = false
            vm.group(tr("Group made. Share its code from Members."), onDone = onOpen) { create(name) }
        }
    }
    if (joining) {
        TextDialog(
            tr("Join a group"), tr("Invite code or link"), tr("Join"), initial = pending.orEmpty(), caps = true,
            onDismiss = { joining = false; vm.pendingJoin.value = null },
        ) { code ->
            joining = false
            vm.pendingJoin.value = null
            vm.group(tr("Joined. Its amals are on your Today now."), onDone = onOpen) { join(code) }
        }
    }
}

@Composable
private fun GroupsBody(
    signedIn: Boolean,
    groups: List<GroupView>,
    busy: Boolean,
    signIn: () -> Unit,
    onOpen: (String) -> Unit,
    onCreate: () -> Unit,
    onJoin: () -> Unit,
) {
    if (!signedIn) {
        InfoCard(Glyph.People, tr("Sign in to use groups"), tr("Groups share your ticks with the people you invite, so they need your account. Your amals on this phone come with you."))
        PrimaryButton(tr("Sign in with Google"), Modifier.fillMaxWidth(), onClick = signIn)
        return
    }
    if (groups.isEmpty()) {
        InfoCard(
            Glyph.People, tr("Compete kindly"),
            tr("Make a group for your family or friends, or join one with an invite code. Everyone is scored against their own best day."),
        )
    }
    groups.forEach { g -> GroupCard(g) { onOpen(g.id) } }
    Spacer(Modifier.height(6.dp))
    PrimaryButton(tr("Make a group"), Modifier.fillMaxWidth(), enabled = !busy, glyph = Glyph.Plus, onClick = onCreate)
    SecondaryButton(tr("Join with a code"), Modifier.fillMaxWidth(), enabled = !busy, glyph = Glyph.People, onClick = onJoin)
}

@Composable
private fun GroupCard(g: GroupView, onClick: () -> Unit) {
    GlassCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconTile(Glyph.People, AmalColors.onAccentSoft, AmalColors.accentSoft, 46.dp)
            Column(Modifier.weight(1f)) {
                Text(g.group.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    tr(if (g.members.size == 1) "1 member · {1} amals" else "{0} members · {1} amals", g.members.size, g.set.size),
                    style = MaterialTheme.typography.bodySmall, color = AmalColors.ink2,
                )
            }
            if (g.myRole != "member") Tag(tr(g.myRole.replaceFirstChar { it.uppercase() }), Tone.Warm)
            GlyphIcon(Glyph.Chevron, size = 18.dp, color = AmalColors.ink3)
        }
    }
}

@Composable
fun TextDialog(
    title: String,
    label: String,
    confirm: String,
    initial: String,
    caps: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var text by remember { mutableStateOf(initial) }
    val valid = if (caps) GroupRepository.parseCode(text) != null else text.isNotBlank()
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AmalColors.surface,
        shape = RoundedCornerShape(AmalRadii.Sheet),
        title = { Text(title) },
        text = {
            OutlinedTextField(
                text, { text = it.take(if (caps) 120 else 60) }, label = { Text(label) }, singleLine = true,
                colors = fieldColors(), shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(capitalization = if (caps) KeyboardCapitalization.Characters else KeyboardCapitalization.Sentences),
            )
        },
        confirmButton = { TextButton(enabled = valid, onClick = { onConfirm(text.trim()) }) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel")) } },
    )
}
