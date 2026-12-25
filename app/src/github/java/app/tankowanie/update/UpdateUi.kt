package app.tankowanie.update

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Put it once next to the content of the main screen. It offers a new version by itself, with all its changes, and
 * after an update shows once what has changed.
 */
@Composable
fun UpdateHost(texts: UpdateTexts = remember { UpdateTexts.auto() }) {
    val context = LocalContext.current
    val state by updateState()
    var news by remember { mutableStateOf(emptyList<UpdateFeed.Release>()) }
    var open by rememberSaveable { mutableStateOf(false) }
    var askNotices by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(texts) { UpdateNotice.language(context, texts) }
    LaunchedEffect(state) {
        if (AppUpdater.openAsked()) {
            AppUpdater.openDone()
            open = true
        }
        if (state.working()) return@LaunchedEffect
        news = withContext(Dispatchers.Default) { AppUpdater.whatsNew(context) }
        if (news.isEmpty() && AppUpdater.offerDue(context)) open = true
        if (news.isEmpty() && !open && UpdateNotice.offerDue(context)) askNotices = true
    }

    if (news.isNotEmpty()) {
        val done = {
            AppUpdater.whatsNewSeen(context)
            news = emptyList()
            open = open || AppUpdater.offerDue(context)
            askNotices = !open && UpdateNotice.offerDue(context)
        }
        AlertDialog(
            onDismissRequest = done,
            title = { Text(texts.whatsNew(news.first().version)) },
            text = { Changes(news, texts, Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = { TextButton(onClick = done) { Text(texts.close()) } },
        )
    } else if (open && state.release != null) {
        val hide = {
            if (!state.working()) AppUpdater.later(context)
            open = false
        }
        AlertDialog(
            onDismissRequest = hide,
            title = { Text(texts.newVersion(state.release.version)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Changes(state.changes, texts, Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()))
                    if (!AppUpdater.allowed(context)) Text(texts.firstTime(), style = MaterialTheme.typography.bodySmall)
                    Status(state, texts)
                }
            },
            confirmButton = { UpdateButton(state, texts) },
            dismissButton = { TextButton(onClick = hide) { Text(if (state.working()) texts.hide() else texts.later()) } },
        )
    } else if (askNotices) {
        val answer = { yes: Boolean ->
            askNotices = false
            UpdateNotice.offerAnswered(context, yes)
        }
        AlertDialog(
            onDismissRequest = { answer(false) },
            title = { Text(texts.offerTitle()) },
            text = { Text(texts.offerText()) },
            confirmButton = { TextButton(onClick = { answer(true) }) { Text(texts.offerYes()) } },
            dismissButton = { TextButton(onClick = { answer(false) }) { Text(texts.offerNo()) } },
        )
    }
}

/** For the settings screen: the installed version, a check on demand, the new version with its changes and the history. */
@Composable
fun UpdateCard(modifier: Modifier = Modifier, texts: UpdateTexts = remember { UpdateTexts.auto() }) {
    val context = LocalContext.current
    val state by updateState()
    var past by rememberSaveable { mutableStateOf(false) }
    val history by produceState(emptyList<UpdateFeed.Release>(), state.phase) {
        value = withContext(Dispatchers.Default) { AppUpdater.history(context) }
    }

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(texts.title(), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        Text(texts.installed(AppUpdater.installedVersion(context)), style = MaterialTheme.typography.bodyMedium)
        if (state.release != null) {
            Text(texts.newVersion(state.release.version), style = MaterialTheme.typography.titleSmall)
            Changes(state.changes, texts)
            if (!AppUpdater.allowed(context)) Text(texts.firstTime(), style = MaterialTheme.typography.bodySmall)
        }
        Status(state, texts)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (state.release != null) UpdateButton(state, texts)
            else Button(onClick = { AppUpdater.check(context) }, enabled = !state.working()) { Text(texts.check()) }
            if (history.isNotEmpty()) TextButton(onClick = { past = !past }) { Text(if (past) texts.hide() else texts.history()) }
        }
        NoticeSwitch(state, texts)
        if (past) Changes(history, texts)
    }
}

/** Whether the app tells about new versions with a notification. */
@Composable
private fun NoticeSwitch(state: AppUpdater.State, texts: UpdateTexts) {
    val context = LocalContext.current
    val status = remember(state) { UpdateNotice.status(context) }
    val on = status == UpdateNotice.Status.ON
    Row(
        Modifier.fillMaxWidth().toggleable(on, role = Role.Switch) { UpdateNotice.turn(context, it) }.padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(texts.noticeSwitch(), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Switch(checked = on, onCheckedChange = null)
    }
    if (status == UpdateNotice.Status.BLOCKED) Text(texts.noticeBlocked(), style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun UpdateButton(state: AppUpdater.State, texts: UpdateTexts) {
    val context = LocalContext.current
    Button(onClick = { AppUpdater.update(context) }, enabled = state.phase != AppUpdater.Phase.DOWNLOADING && state.phase != AppUpdater.Phase.CHECKING) {
        Text(if (state.phase == AppUpdater.Phase.FAILED) texts.again() else texts.update())
    }
}

@Composable
private fun Status(state: AppUpdater.State, texts: UpdateTexts) {
    val text = texts.status(state)
    if (text.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text,
            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.bodyMedium,
            color = if (state.phase == AppUpdater.Phase.FAILED) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (state.phase == AppUpdater.Phase.DOWNLOADING && state.percent >= 0) {
            val shape = RoundedCornerShape(3.dp)
            Box(Modifier.fillMaxWidth().height(6.dp).clip(shape).background(MaterialTheme.colorScheme.surfaceVariant)) {
                Box(Modifier.fillMaxWidth(state.percent / 100f).height(6.dp).clip(shape).background(MaterialTheme.colorScheme.primary))
            }
        }
    }
}

/** All changes of all given versions, newest first. Nothing is cut off, so the caller provides the scrolling. */
@Composable
private fun Changes(releases: List<UpdateFeed.Release>, texts: UpdateTexts, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        releases.forEach { release ->
            Text(texts.version(release.version, release.date), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            val changes = texts.changes(release)
            if (changes.isEmpty()) Text(texts.noChanges(), style = MaterialTheme.typography.bodyMedium)
            changes.forEach { line ->
                when (line.kind) {
                    UpdateFeed.Kind.HEADING -> Text(line.text, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                    UpdateFeed.Kind.ITEM -> Row {
                        Text("•", Modifier.width(14.dp), style = MaterialTheme.typography.bodyMedium)
                        Text(line.text, style = MaterialTheme.typography.bodyMedium)
                    }
                    else -> Text(line.text, style = MaterialTheme.typography.bodyMedium)
                }
            }
            Box(Modifier.padding(bottom = 4.dp))
        }
    }
}

@Composable
private fun updateState(): State<AppUpdater.State> {
    val state = remember { mutableStateOf(AppUpdater.state()) }
    DisposableEffect(Unit) {
        val listener = AppUpdater.Listener { state.value = it }
        AppUpdater.listen(listener)
        onDispose { AppUpdater.unlisten(listener) }
    }
    return state
}
