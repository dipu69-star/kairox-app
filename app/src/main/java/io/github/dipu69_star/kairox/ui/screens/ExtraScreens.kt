package io.github.dipu69_star.kairox.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Block
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import io.github.dipu69_star.kairox.data.model.SupportSenders
import io.github.dipu69_star.kairox.data.relTime
import io.github.dipu69_star.kairox.data.remote.AiringEntry
import io.github.dipu69_star.kairox.data.remote.AniListScheduleRepository
import io.github.dipu69_star.kairox.ui.AppState
import io.github.dipu69_star.kairox.ui.components.AvatarCircle
import io.github.dipu69_star.kairox.ui.components.GalleryEncodeResult
import io.github.dipu69_star.kairox.ui.components.PosterArt
import io.github.dipu69_star.kairox.ui.components.SectionHeader
import io.github.dipu69_star.kairox.ui.components.encodeGalleryImage
import io.github.dipu69_star.kairox.ui.navigation.Navigator
import io.github.dipu69_star.kairox.ui.navigation.Route
import io.github.dipu69_star.kairox.ui.support.KaiSupportBot
import io.github.dipu69_star.kairox.ui.support.SupportStrings
import io.github.dipu69_star.kairox.ui.support.label
import io.github.dipu69_star.kairox.ui.theme.AccentPresets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// ---------------------------------------------------------------------------
// Schedule
// ---------------------------------------------------------------------------

private val ScheduleWeekDays = listOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")

@Composable
fun ScheduleScreen(state: AppState, nav: Navigator) {
    var tab by remember { mutableStateOf("Live") }
    var dayOffset by remember { mutableStateOf(0) }
    var liveEntries by remember { mutableStateOf<List<AiringEntry>>(emptyList()) }
    var liveLoading by remember { mutableStateOf(false) }
    var liveError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(dayOffset, tab) {
        if (tab != "Live") return@LaunchedEffect
        liveLoading = true; liveError = null
        val (start, end) = AniListScheduleRepository.localDayRangeEpochSeconds(dayOffset)
        val result = AniListScheduleRepository.fetchAiringForRange(start, end)
        liveLoading = false
        result.fold(
            onSuccess = { liveEntries = it },
            onFailure = { liveEntries = emptyList(); liveError = "Could not load the live schedule. Check your connection." }
        )
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { nav.pop() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            Text("Schedule", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(listOf("Live", "Catalog")) { t ->
                Box(
                    Modifier.clip(RoundedCornerShape(18.dp))
                        .background(if (tab == t) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { tab = t }.padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Text(t, color = if (tab == t) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        if (tab == "Live") {
            val dayFmt = SimpleDateFormat("EEE d MMM", Locale.US)
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items((0..6).toList()) { offset ->
                    val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, offset) }
                    val label = if (offset == 0) "Today" else dayFmt.format(cal.time)
                    Box(
                        Modifier.clip(RoundedCornerShape(18.dp))
                            .background(if (dayOffset == offset) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { dayOffset = offset }.padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Text(label, color = if (dayOffset == offset) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            val timeFmt = SimpleDateFormat("HH:mm", Locale.US)
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                if (liveLoading) {
                    item { Text("Loading the live airing schedule…", Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                } else if (liveError != null) {
                    item { Text(liveError!!, Modifier.padding(16.dp), color = MaterialTheme.colorScheme.error) }
                } else if (liveEntries.isEmpty()) {
                    item { Text("Nothing airing in this window.", Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                items(liveEntries, key = { it.mediaId * 100000 + it.episode }) { entry ->
                    val match = state.catalog.firstOrNull { a ->
                        a.title.equals(entry.title, ignoreCase = true) ||
                            entry.title.contains(a.title, ignoreCase = true) && a.title.length > 3
                    }
                    Row(
                        Modifier.fillMaxWidth()
                            .clickable(enabled = match != null) { match?.let { nav.push(Route.Detail(it.id)) } }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(timeFmt.format(Date(entry.airingAt * 1000)), style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(52.dp))
                        if (entry.coverUrl != null) {
                            AsyncImage(entry.coverUrl, entry.title, contentScale = ContentScale.Crop,
                                modifier = Modifier.size(46.dp).clip(RoundedCornerShape(8.dp)))
                            Spacer(Modifier.width(10.dp))
                        }
                        Column(Modifier.weight(1f)) {
                            Text(entry.title, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                            Text("Episode ${entry.episode}" + (entry.averageScore?.let { " · ★ ${it / 10.0}" } ?: "") +
                                if (match != null) " · In KaiRox — tap to open" else "",
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        } else {
            val todayDow = Calendar.getInstance().get(Calendar.DAY_OF_WEEK) - 1 // 0 = Sunday
            val orderedDays = (0..6).map { (todayDow + it) % 7 }
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                orderedDays.forEach { day ->
                    val titles = state.catalog.filter { it.airDay == day }
                    if (titles.isNotEmpty()) {
                        item { SectionHeader(ScheduleWeekDays[day] + if (day == todayDow) " (today)" else "") }
                        items(titles, key = { it.id }) { anime ->
                            Row(
                                Modifier.fillMaxWidth().clickable { nav.push(Route.Detail(anime.id)) }
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(Modifier.width(52.dp).aspectRatio(0.7f).clip(RoundedCornerShape(8.dp))) {
                                    PosterArt(anime, Modifier.fillMaxSize())
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(anime.title, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                                    Text(if (anime.airTime.isNotBlank()) "Airs ${anime.airTime}" else "Air day set in the catalog",
                                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
                if (state.catalog.none { it.airDay != null }) {
                    item {
                        Text("No catalog titles have an air day set yet.", Modifier.padding(16.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Edit Profile
// ---------------------------------------------------------------------------

@Composable
fun EditProfileScreen(state: AppState, nav: Navigator) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val profile = state.profile
    var name by remember(profile?.userId) { mutableStateOf(profile?.displayName ?: "") }
    var bio by remember(profile?.userId) { mutableStateOf(profile?.bio ?: "") }
    var photoUrl by remember(profile?.userId) { mutableStateOf(profile?.photoUrl ?: "") }
    var bannerUrl by remember(profile?.userId) { mutableStateOf(profile?.bannerUrl ?: "") }
    var accentKey by remember(profile?.userId) { mutableStateOf(profile?.accentKey ?: "") }
    var photoData by remember(profile?.userId) { mutableStateOf(profile?.photoData ?: "") }
    var bannerData by remember(profile?.userId) { mutableStateOf(profile?.bannerData ?: "") }
    var message by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            when (val r = withContext(Dispatchers.IO) { encodeGalleryImage(context, uri, 512, 512, 160_000) }) {
                is GalleryEncodeResult.Success -> { photoData = r.encoded; photoUrl = ""; message = "Photo ready — tap Save." }
                is GalleryEncodeResult.Failure -> message = "Photo could not be used (${r.reason})."
            }
        }
    }
    val bannerPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            when (val r = withContext(Dispatchers.IO) { encodeGalleryImage(context, uri, 1280, 720, 400_000) }) {
                is GalleryEncodeResult.Success -> { bannerData = r.encoded; bannerUrl = ""; message = "Banner ready — tap Save." }
                is GalleryEncodeResult.Failure -> message = "Banner could not be used (${r.reason})."
            }
        }
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { nav.pop() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                Text("Edit Profile", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
        }
        if (!state.isSignedIn) {
            item { Text("Sign in to edit your profile.", Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        } else {
            item {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    Text("Profile photo", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }) { Text("Pick from gallery") }
                        if (photoData.isNotBlank() || photoUrl.isNotBlank()) {
                            OutlinedButton(onClick = { photoData = ""; photoUrl = "" }) { Text("Remove") }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Profile banner", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            bannerPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }) { Text("Pick from gallery") }
                        if (bannerData.isNotBlank() || bannerUrl.isNotBlank()) {
                            OutlinedButton(onClick = { bannerData = ""; bannerUrl = "" }) { Text("Remove") }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    OutlinedTextField(name, { name = it }, label = { Text("Display name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(bio, { bio = it }, label = { Text("Bio") }, modifier = Modifier.fillMaxWidth().height(96.dp))
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(photoUrl, { photoUrl = it }, label = { Text("Photo URL (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(bannerUrl, { bannerUrl = it }, label = { Text("Banner URL (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(12.dp))
                    Text("Profile accent", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(AccentPresets) { preset ->
                            val key = preset.name.lowercase().replace(" ", "_")
                            Box(
                                Modifier.clip(RoundedCornerShape(16.dp))
                                    .background(if (accentKey == key) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                    .clickable { accentKey = key }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(preset.name, style = MaterialTheme.typography.labelLarge,
                                    color = if (accentKey == key) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                    if (message != null) {
                        Text(message!!, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 10.dp))
                    }
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = {
                            if (name.isBlank()) { message = "Display name cannot be empty."; return@Button }
                            saving = true
                            state.saveProfileDetails(name, bio, photoUrl, bannerUrl, accentKey, photoData, bannerData) { ok ->
                                saving = false
                                if (ok) nav.pop() else message = "Could not save. Check your connection and try again."
                            }
                        },
                        enabled = !saving,
                        modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(12.dp)
                    ) { Text(if (saving) "Saving…" else "Save", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Support (Need Help)
// ---------------------------------------------------------------------------

@Composable
fun SupportScreen(state: AppState, nav: Navigator) {
    LaunchedEffect(Unit) { state.startSupportIfNeeded() }
    var tab by remember { mutableStateOf("Chat") }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = {
                if (state.openTicketId != null) state.closeTicket() else nav.pop()
            }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            Text(
                if (state.openTicketId != null) "Ticket" else "Need Help",
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold
            )
        }
        if (state.openTicketId != null) {
            TicketThread(state)
        } else {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(listOf("Chat", "My Tickets")) { t ->
                    Box(
                        Modifier.clip(RoundedCornerShape(18.dp))
                            .background(if (tab == t) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { tab = t }.padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Text(t, color = if (tab == t) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            if (tab == "Chat") {
                SupportChat(state, nav, Modifier.weight(1f))
            } else {
                SupportTickets(state, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun SupportChat(state: AppState, nav: Navigator, modifier: Modifier = Modifier) {
    var draft by remember { mutableStateOf("") }
    var summary by remember { mutableStateOf("") }
    var details by remember { mutableStateOf("") }
    var ticketMessage by remember { mutableStateOf<String?>(null) }
    Column(modifier) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(KaiSupportBot.topics.take(8), key = { it.id }) { topic ->
                Box(
                    Modifier.clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { state.onSupportTopic(topic.id) }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) { Text(topic.chipLabel, style = MaterialTheme.typography.labelLarge) }
            }
        }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(16.dp)) {
            items(state.supportChat, key = { it.id }) { msg ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = if (msg.fromUser) Arrangement.End else Arrangement.Start
                ) {
                    if (!msg.fromUser) { AvatarCircle("Kai", 28); Spacer(Modifier.width(8.dp)) }
                    Column(
                        Modifier.clip(RoundedCornerShape(16.dp))
                            .background(if (msg.fromUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        if (!msg.fromUser) Text("Kai", style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        Text(msg.text, color = if (msg.fromUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
                        if (msg.actions.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            msg.actions.forEach { action ->
                                OutlinedButton(
                                    onClick = {
                                        state.runSupportAction(action) { nav.push(Route.Settings) }
                                    },
                                    modifier = Modifier.padding(top = 4.dp)
                                ) { Text(action.label()) }
                            }
                        }
                        if (msg.askFeedback) {
                            Spacer(Modifier.height(6.dp))
                            Text(SupportStrings.feedbackQuestion(state.supportLang), style = MaterialTheme.typography.labelSmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = { state.onSupportFeedback(msg.id, true) }) {
                                    Text(SupportStrings.feedbackYes(state.supportLang))
                                }
                                TextButton(onClick = { state.onSupportFeedback(msg.id, false) }) {
                                    Text(SupportStrings.feedbackNo(state.supportLang))
                                }
                            }
                        }
                    }
                }
            }
            if (state.supportBusy) {
                item { Text(SupportStrings.typing(state.supportLang), Modifier.padding(start = 36.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            if (state.supportShowTicket) {
                item {
                    Column(
                        Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surface).padding(14.dp)
                    ) {
                        Text("Contact support", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("Kai could not solve this — send it to the support team and they will reply in My Tickets.",
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(summary, { summary = it }, label = { Text("Summary") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(details, { details = it }, label = { Text("Details") }, modifier = Modifier.fillMaxWidth().height(90.dp))
                        if (ticketMessage != null) Text(ticketMessage!!, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 6.dp))
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = {
                                if (summary.isBlank()) { ticketMessage = "Add a short summary first."; return@Button }
                                state.submitTicket(summary, details) { ok ->
                                    if (ok) { summary = ""; details = ""; ticketMessage = null }
                                    else ticketMessage = "Could not send. Check your connection and try again."
                                }
                            }) { Text("Send to support") }
                            OutlinedButton(onClick = { state.supportShowTicket = false }) { Text("Cancel") }
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(draft, { draft = it }, placeholder = { Text("Ask Kai anything…") },
                modifier = Modifier.weight(1f), singleLine = true)
            IconButton(onClick = {
                if (draft.isNotBlank()) { state.sendSupportText(draft); draft = "" }
            }) { Icon(Icons.AutoMirrored.Filled.Send, "Send") }
        }
    }
}

@Composable
private fun SupportTickets(state: AppState, modifier: Modifier = Modifier) {
    LazyColumn(modifier, contentPadding = PaddingValues(16.dp)) {
        if (state.tickets.isEmpty()) {
            item {
                Text("No tickets yet. If Kai cannot solve a problem, you can send it to the support team from the chat.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        items(state.tickets, key = { it.id }) { ticket ->
            Column(
                Modifier.fillMaxWidth().padding(vertical = 6.dp).clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .clickable { state.openTicket(ticket.id) }
                    .padding(14.dp)
            ) {
                Text(ticket.summary.ifBlank { "Support ticket" }, style = MaterialTheme.typography.labelLarge)
                Text(
                    "${ticket.status.replaceFirstChar { it.uppercase() }} · ${relTime(ticket.lastMessageAt ?: ticket.createdAt)}",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun TicketThread(state: AppState) {
    var draft by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(16.dp)) {
            items(state.ticketMessages, key = { it.id }) { msg ->
                val mine = msg.sender == SupportSenders.USER
                val isBot = msg.sender == SupportSenders.BOT
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start
                ) {
                    Column(
                        Modifier.clip(RoundedCornerShape(16.dp))
                            .background(if (mine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        if (!mine) {
                            Text(if (isBot) "Kai" else msg.authorName.ifBlank { "Support" },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        }
                        Text(msg.text, color = if (mine) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
            if (state.ticketMessages.isEmpty()) {
                item { Text("No messages yet.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(draft, { draft = it }, placeholder = { Text("Reply…") },
                modifier = Modifier.weight(1f), singleLine = true)
            IconButton(onClick = {
                if (draft.isNotBlank()) { state.postTicketMessage(draft); draft = "" }
            }) { Icon(Icons.AutoMirrored.Filled.Send, "Send") }
        }
    }
}

// ---------------------------------------------------------------------------
// Blocked
// ---------------------------------------------------------------------------

@Composable
fun BlockedScreen(state: AppState, onSignOut: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            Modifier.size(84.dp).clip(CircleShape).background(MaterialTheme.colorScheme.error.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.Block, "Blocked", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(40.dp))
        }
        Spacer(Modifier.height(18.dp))
        Text("Account blocked", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(
            "This account has been blocked by the KaiRox team. If you think this is a mistake, contact support from a different account or by email.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onSignOut, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(12.dp)) {
            Text("Sign Out", fontWeight = FontWeight.Bold)
        }
    }
}
