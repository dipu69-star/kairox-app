package io.github.dipu69_star.kairox.ui.screens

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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Comment
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Gif
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import io.github.dipu69_star.kairox.data.Post
import io.github.dipu69_star.kairox.data.model.COMMUNITY_BUILDER_TYPES
import io.github.dipu69_star.kairox.data.model.COMMUNITY_POST_TYPES
import io.github.dipu69_star.kairox.data.model.TierRow
import io.github.dipu69_star.kairox.data.model.communityPostTypeLabel
import io.github.dipu69_star.kairox.ui.AppState
import io.github.dipu69_star.kairox.ui.components.AvatarCircle
import io.github.dipu69_star.kairox.ui.components.PosterArt
import io.github.dipu69_star.kairox.ui.navigation.Navigator
import io.github.dipu69_star.kairox.ui.navigation.Route
import io.github.dipu69_star.kairox.data.model.Anime as FsAnime

@Composable
fun CommunityScreen(state: AppState, nav: Navigator) {
    // Default to Latest: the feed order (pinned, then newest). Under the
    // old Trending default a brand-new post (0 likes) sank below every
    // older post with a like, so posting looked like it "didn't come
    // through" even though the post was live.
    var sort by remember { mutableStateOf("Latest") }
    val posts = if (sort == "Trending") state.posts.sortedByDescending { it.likes } else state.posts
    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 110.dp)) {
            item {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Community", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    IconButton(onClick = { nav.push(Route.Rooms) }) { Icon(Icons.Filled.Groups, "Watch Together") }
                    IconButton(onClick = { nav.push(Route.ChatList) }) { Icon(Icons.Filled.Chat, "Chat") }
                }
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(listOf("Latest", "Trending")) { s ->
                        Box(
                            Modifier.clip(RoundedCornerShape(18.dp))
                                .background(if (sort == s) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { sort = s }.padding(horizontal = 14.dp, vertical = 7.dp)
                        ) {
                            Text(s, color = if (sort == s) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
                if (!state.isSignedIn) {
                    Text("You are browsing as a guest — sign in to post, vote and chat.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                }
                Spacer(Modifier.height(8.dp))
            }
            if (posts.isEmpty()) {
                item {
                    Text("No posts yet — be the first to share something.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp))
                }
            }
            items(posts, key = { it.id }) { post -> PostCard(state, nav, post) }
        }
        FloatingActionButton(
            onClick = { nav.push(Route.CreatePost) },
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 18.dp, bottom = 96.dp),
            containerColor = MaterialTheme.colorScheme.primary
        ) { Icon(Icons.Filled.Add, "Create post") }
    }
}

@Composable
private fun PostCard(state: AppState, nav: Navigator, post: Post) {
    var menu by remember { mutableStateOf(false) }
    var reported by remember { mutableStateOf(false) }
    val myVote = state.userVotes[post.id] ?: 0L
    val liked = myVote == 1L
    val disliked = myVote == -1L
    val mine = state.isSignedIn && post.authorId == state.uid
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surface)
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AvatarCircle(post.author, 38)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(post.author, style = MaterialTheme.typography.labelLarge)
                Text(
                    post.time +
                        (if (post.type != "general") " · " + communityPostTypeLabel(post.type) else "") +
                        (if (post.pinned) " · 📌 Pinned" else ""),
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "More") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text(if (reported) "Reported ✓" else "Report post") },
                        onClick = { state.reportPost(post); reported = true; menu = false })
                    if (state.isAdmin) {
                        DropdownMenuItem(text = { Text(if (post.pinned) "Unpin post" else "Pin post") },
                            onClick = { state.setPostPinned(post, !post.pinned); menu = false })
                    }
                    if (mine || state.isAdmin) {
                        DropdownMenuItem(text = { Text("Delete post") },
                            onClick = { state.deletePost(post); menu = false })
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(post.text, style = MaterialTheme.typography.bodyLarge)
        if (post.animeId != null && post.kind == "image") {
            val anime = state.animeById(post.animeId)
            Spacer(Modifier.height(10.dp))
            Box(Modifier.fillMaxWidth().aspectRatio(16f / 8f).clip(RoundedCornerShape(12.dp))
                .clickable { nav.push(Route.Detail(post.animeId)) }) {
                if (post.posterUrl.isNotBlank()) {
                    AsyncImage(model = post.posterUrl, contentDescription = post.animeTitle,
                        contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else if (anime != null) {
                    PosterArt(anime, Modifier.fillMaxSize(), showTitle = false)
                }
                Text(post.animeTitle, color = Color.White, fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.BottomStart).padding(10.dp))
            }
        }
        if (post.kind == "matchup" && post.sideA != null && post.sideB != null) {
            Spacer(Modifier.height(10.dp))
            val myPick = state.userPollVotes[post.id]
            val total = (post.votesA + post.votesB).coerceAtLeast(1)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MatchupSideCard(post.sideA!!.title, post.sideA!!.posterUrl, post.votesA, total, myPick == "a", Modifier.weight(1f)) {
                    state.voteMatchup(post, "a")
                }
                Text("VS", fontWeight = FontWeight.Black, fontSize = 18.sp, modifier = Modifier.align(Alignment.CenterVertically))
                MatchupSideCard(post.sideB!!.title, post.sideB!!.posterUrl, post.votesB, total, myPick == "b", Modifier.weight(1f)) {
                    state.voteMatchup(post, "b")
                }
            }
            Text("${post.votesA + post.votesB} votes", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (post.kind == "poll") {
            Spacer(Modifier.height(10.dp))
            val myVoteIdx = state.userPollVotes[post.id]?.toIntOrNull()
            val total = post.pollVotes.sum()
            post.pollOptions.forEachIndexed { idx, opt ->
                val votes = post.pollVotes.getOrElse(idx) { 0 }
                val pct = if (total > 0) votes.toFloat() / total else 0f
                Box(
                    Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(10.dp))
                        .background(if (myVoteIdx == idx) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { state.votePoll(post, idx) }
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                ) {
                    Column {
                        Row {
                            Text(opt, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                            if (myVoteIdx != null) Text("${(pct * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
                        }
                        if (myVoteIdx != null) {
                            Spacer(Modifier.height(4.dp))
                            LinearProgressIndicator(progress = { pct }, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            }
            Text("$total votes", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (post.kind == "tier_list" && post.tierRows.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            post.tierRows.forEach { row ->
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(34.dp).clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) { Text(row.label, color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Black) }
                    Spacer(Modifier.width(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(row.titles.indices.toList()) { i ->
                            val poster = row.posters.getOrElse(i) { "" }
                            val title = row.titles[i]
                            Box(Modifier.size(44.dp).clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
                                if (poster.isNotBlank()) {
                                    AsyncImage(model = poster, contentDescription = title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                } else {
                                    Text(title.take(1), modifier = Modifier.align(Alignment.Center), fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { state.votePost(post, 1) }) {
                Icon(Icons.Filled.ThumbUp, "Like", tint = if (liked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("${post.likes}", style = MaterialTheme.typography.labelLarge)
            IconButton(onClick = { state.votePost(post, -1) }) {
                Icon(Icons.Filled.ThumbDown, "Dislike", tint = if (disliked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("${post.dislikes}", style = MaterialTheme.typography.labelLarge)
            IconButton(onClick = { nav.push(Route.Comments(post.id)) }) { Icon(Icons.Filled.Comment, "Comments") }
            Text("${post.comments}", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun MatchupSideCard(title: String, posterUrl: String, votes: Int, total: Int, picked: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(10.dp))
            .background(if (picked) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant)
            .clickable { onClick() }
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (posterUrl.isNotBlank()) {
            AsyncImage(model = posterUrl, contentDescription = title, contentScale = ContentScale.Crop,
                modifier = Modifier.size(64.dp).clip(RoundedCornerShape(8.dp)))
            Spacer(Modifier.height(6.dp))
        }
        Text(title, style = MaterialTheme.typography.labelLarge, maxLines = 2)
        Text("$votes votes · ${(votes * 100 / total)}%", style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun CommentsScreen(state: AppState, nav: Navigator, postId: String) {
    LaunchedEffect(postId) { state.openPostComments(postId) }
    val post = state.posts.firstOrNull { it.id == postId }
    var draft by remember { mutableStateOf("") }
    var replyTo by remember { mutableStateOf<io.github.dipu69_star.kairox.data.model.PostComment?>(null) }
    val topLevel = state.postComments.filter { it.parentId.isBlank() }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { nav.pop() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            Text("Comments", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        if (post != null) {
            Column(Modifier.padding(horizontal = 16.dp)) {
                Text(post.author, style = MaterialTheme.typography.labelLarge)
                Text(post.text, style = MaterialTheme.typography.bodyLarge)
            }
            Spacer(Modifier.height(8.dp))
        }
        val flattened = remember(state.postComments) {
            topLevel.flatMap { top ->
                listOf(top to 0) + state.postComments.filter { it.parentId == top.id }.map { it to 1 }
            }
        }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(16.dp)) {
            items(flattened, key = { it.first.id }) { (comment, depth) ->
                CommentRow(state, comment, depth = depth, onReply = { replyTo = comment })
            }
            if (topLevel.isEmpty()) {
                item { Text("No comments yet.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
        if (!state.isSignedIn) {
            Text("Sign in to join the discussion.", style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(16.dp))
        } else {
            if (replyTo != null) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Replying to ${replyTo!!.authorName}", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f), maxLines = 1)
                    TextButton(onClick = { replyTo = null }) { Text("Cancel") }
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(draft, { draft = it }, placeholder = { Text("Add a comment…") },
                    modifier = Modifier.weight(1f), singleLine = true)
                IconButton(onClick = {
                    if (draft.isNotBlank()) {
                        state.addComment(draft, replyTo?.id)
                        draft = ""; replyTo = null
                    }
                }) {
                    Icon(Icons.AutoMirrored.Filled.Send, "Send comment")
                }
            }
        }
    }
}

@Composable
private fun CommentRow(
    state: AppState,
    comment: io.github.dipu69_star.kairox.data.model.PostComment,
    depth: Int,
    onReply: () -> Unit,
) {
    val liked = state.likedCommentIds.contains(comment.id)
    Row(Modifier.fillMaxWidth().padding(start = (depth * 28).dp, top = 6.dp, bottom = 6.dp)) {
        AvatarCircle(comment.authorName.ifBlank { "Fan" }, 32)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(comment.authorName.ifBlank { "Anime Fan" }, style = MaterialTheme.typography.labelLarge)
            Text(comment.body, style = MaterialTheme.typography.bodyLarge)
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { state.toggleCommentLike(comment) }, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Filled.ThumbUp, "Like",
                        tint = if (liked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp))
                }
                Text("${comment.likeCount}", style = MaterialTheme.typography.labelSmall)
                TextButton(onClick = onReply) { Text("Reply") }
                if (state.isSignedIn && (comment.authorId == state.uid || state.isAdmin)) {
                    IconButton(onClick = { state.deleteComment(comment) }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Filled.Delete, "Delete", modifier = Modifier.size(15.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun AnimePicker(
    state: AppState,
    label: String,
    selected: FsAnime?,
    onPick: (FsAnime?) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var open by remember { mutableStateOf(false) }
    Column {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(4.dp))
        if (selected != null && !open) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(selected.title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                TextButton(onClick = { open = true }) { Text("Change") }
                TextButton(onClick = { onPick(null) }) { Text("Clear") }
            }
        } else {
            OutlinedTextField(query, { query = it; open = true }, placeholder = { Text("Search the catalog…") },
                singleLine = true, modifier = Modifier.fillMaxWidth())
            if (open) {
                val results = state.catalogDocs.filter {
                    query.isBlank() || it.title.contains(query, ignoreCase = true)
                }.take(6)
                Column(Modifier.fillMaxWidth().height(190.dp)) {
                    LazyColumn {
                        items(results, key = { it.id }) { anime ->
                            Text(anime.title, style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.fillMaxWidth().clickable {
                                    onPick(anime); open = false; query = ""
                                }.padding(vertical = 8.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CreatePostScreen(state: AppState, nav: Navigator) {
    var kind by remember { mutableStateOf("text") }
    var textType by remember { mutableStateOf("general") }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var attached by remember { mutableStateOf<FsAnime?>(null) }
    var sideA by remember { mutableStateOf<FsAnime?>(null) }
    var sideB by remember { mutableStateOf<FsAnime?>(null) }
    val pollOptions = remember { mutableStateOf(listOf("", "")) }
    val tierPicks = remember { mutableStateOf<Map<String, List<FsAnime>>>(emptyMap()) }
    var tierAnime by remember { mutableStateOf<FsAnime?>(null) }
    var tierLabel by remember { mutableStateOf("S") }
    var error by remember { mutableStateOf<String?>(null) }
    var posting by remember { mutableStateOf(false) }

    if (!state.isSignedIn) {
        Column(Modifier.fillMaxSize().padding(24.dp)) {
            IconButton(onClick = { nav.pop() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            Text("Sign in to create a post.", style = MaterialTheme.typography.titleMedium)
            Text("Guests can browse the community, but posting needs an account.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { nav.pop() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                Text("Create Post", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("text", "image", "poll", "matchup", "tier_list")) { k ->
                    Box(
                        Modifier.clip(RoundedCornerShape(18.dp))
                            .background(if (kind == k) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { kind = k }.padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Text(when (k) { "tier_list" -> "Tier List"; else -> k.replaceFirstChar { it.uppercase() } },
                            color = if (kind == k) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            if (kind == "text" || kind == "image") {
                // Category for text posts. The model and the rules have
                // always supported these types (Suggestion, Question,
                // Discussion, …) but the composer never offered them —
                // every text post silently became "general".
                Text("Category", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(COMMUNITY_POST_TYPES.filter { it.first !in COMMUNITY_BUILDER_TYPES }) { (value, label) ->
                        Box(
                            Modifier.clip(RoundedCornerShape(18.dp))
                                .background(if (textType == value) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { textType = value }.padding(horizontal = 14.dp, vertical = 7.dp)
                        ) {
                            Text(label,
                                color = if (textType == value) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
            OutlinedTextField(title, { title = it; error = null }, label = { Text("Title") },
                singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                body, { body = it; error = null },
                placeholder = { Text("Share something with the community…") },
                modifier = Modifier.fillMaxWidth().height(140.dp)
            )
        }
        when (kind) {
            "image" -> item {
                Spacer(Modifier.height(12.dp))
                AnimePicker(state, "Attach an anime", attached) { attached = it }
                if (attached != null) {
                    Spacer(Modifier.height(8.dp))
                    Box(Modifier.fillMaxWidth().aspectRatio(16f / 7f).clip(RoundedCornerShape(12.dp))) {
                        val ui = state.animeById(attached!!.id)
                        if (ui != null) PosterArt(ui, Modifier.fillMaxSize(), showTitle = false)
                    }
                }
            }
            "poll" -> item {
                Spacer(Modifier.height(12.dp))
                Text("Poll options (2–4)", style = MaterialTheme.typography.labelLarge)
                pollOptions.value.forEachIndexed { idx, value ->
                    OutlinedTextField(value, { v ->
                        pollOptions.value = pollOptions.value.toMutableList().also { it[idx] = v }
                    }, label = { Text("Option ${idx + 1}") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                }
                if (pollOptions.value.size < 4) {
                    TextButton(onClick = { pollOptions.value = pollOptions.value + "" }) { Text("+ Add option") }
                }
            }
            "matchup" -> item {
                Spacer(Modifier.height(12.dp))
                AnimePicker(state, "Side A", sideA) { sideA = it }
                Spacer(Modifier.height(10.dp))
                AnimePicker(state, "Side B", sideB) { sideB = it }
            }
            "tier_list" -> item {
                Spacer(Modifier.height(12.dp))
                Text("Build your tiers: pick an anime, then a tier.", style = MaterialTheme.typography.labelLarge)
                AnimePicker(state, "Anime", tierAnime) { tierAnime = it }
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf("S", "A", "B", "C", "D")) { label ->
                        Box(
                            Modifier.clip(RoundedCornerShape(16.dp))
                                .background(if (tierLabel == label) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { tierLabel = label }.padding(horizontal = 14.dp, vertical = 7.dp)
                        ) { Text(label, style = MaterialTheme.typography.labelLarge) }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Button(onClick = {
                    val a = tierAnime
                    if (a != null) {
                        val current = tierPicks.value[tierLabel].orEmpty()
                        if (current.none { it.id == a.id }) {
                            tierPicks.value = tierPicks.value + (tierLabel to (current + a))
                        }
                        tierAnime = null
                    }
                }, enabled = tierAnime != null) { Text("Add to tier $tierLabel") }
                tierPicks.value.forEach { (label, animes) ->
                    if (animes.isNotEmpty()) {
                        Text("$label: ${animes.joinToString(", ") { it.title }}",
                            style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp))
                    }
                }
            }
        }
        item {
            if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp))
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = {
                    val type = when (kind) {
                        "poll" -> "poll"; "matchup" -> "matchup"; "tier_list" -> "tier_list"; else -> textType
                    }
                    error = when {
                        title.isBlank() -> "Give your post a title."
                        body.isBlank() -> "Write something first."
                        kind == "poll" && pollOptions.value.count { it.isNotBlank() } < 2 -> "A poll needs at least 2 options."
                        kind == "matchup" && (sideA == null || sideB == null) -> "Pick both sides of the matchup."
                        kind == "tier_list" && tierPicks.value.values.all { it.isEmpty() } -> "Add at least one anime to a tier."
                        else -> null
                    }
                    if (error == null) {
                        posting = true
                        val rows = tierPicks.value.entries.filter { it.value.isNotEmpty() }.map { (label, animes) ->
                            TierRow(label, animes.map { it.id }, animes.map { it.title }, animes.map { it.posterUrl })
                        }
                        state.createPost(
                            type = type,
                            title = title,
                            body = body,
                            anime = if (kind == "image") attached else null,
                            pollOptions = if (kind == "poll") pollOptions.value.filter { it.isNotBlank() } else emptyList(),
                            matchupA = if (kind == "matchup") sideA else null,
                            matchupB = if (kind == "matchup") sideB else null,
                            tierRows = if (kind == "tier_list") rows else emptyList(),
                        ) { ok ->
                            posting = false
                            if (ok) nav.pop() else error = "Could not post. Check your connection and try again."
                        }
                    }
                },
                enabled = !posting,
                modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(12.dp)
            ) { Text(if (posting) "Posting…" else "Post", fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
fun ChatListScreen(state: AppState, nav: Navigator) {
    val lastChat = state.chatMessages.lastOrNull()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { nav.pop() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                Text("Chats", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
        }
        item {
            ChatListRow("Community — Public Chat",
                lastChat?.let { "${it.author}: ${it.text.ifBlank { "GIF" }}" } ?: "Say hello to the community",
                true) {
                nav.push(Route.ChatRoom("Community — Public Chat"))
            }
        }
        item {
            ChatListRow("Watch Together Rooms", "Join a room and watch in sync with friends", false) {
                nav.push(Route.Rooms)
            }
        }
    }
}

@Composable
private fun ChatListRow(title: String, subtitle: String, isGroup: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onClick() }.padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(46.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Groups, null, tint = MaterialTheme.colorScheme.onPrimary)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.labelLarge)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

@Composable
fun ChatRoomScreen(state: AppState, nav: Navigator, name: String) {
    var draft by remember { mutableStateOf("") }
    var replyTo by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()
    val messages = state.chatMessages
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { nav.pop() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                Text("Public community chat", style = MaterialTheme.typography.labelSmall, color = Color(0xFF22C55E))
            }
        }
        LazyColumn(Modifier.weight(1f), state = listState, contentPadding = PaddingValues(16.dp)) {
            items(messages, key = { it.id }) { msg ->
                Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = if (msg.mine) Arrangement.End else Arrangement.Start,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        if (!msg.mine) { AvatarCircle(msg.author, 28); Spacer(Modifier.width(8.dp)) }
                        Column(
                            Modifier.clip(RoundedCornerShape(16.dp))
                                .background(if (msg.mine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { replyTo = msg.text.ifBlank { "GIF" } }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            if (!msg.mine) Text(msg.author, style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            if (msg.replyTo != null) Text("↪ ${msg.replyTo}", style = MaterialTheme.typography.labelSmall,
                                color = if (msg.mine) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant)
                            if (msg.gif) {
                                Box(Modifier.size(120.dp, 84.dp).clip(RoundedCornerShape(8.dp))
                                    .background(Color.Black.copy(alpha = 0.3f)), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.Gif, "GIF", tint = Color.White, modifier = Modifier.size(40.dp))
                                }
                            } else {
                                Text(msg.text, color = if (msg.mine) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
                            }
                            Text(msg.time, style = MaterialTheme.typography.labelSmall,
                                color = if (msg.mine) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f) else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            if (messages.isEmpty()) {
                item { Text("No messages yet — say hello!", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
        if (!state.isSignedIn) {
            Text("Sign in to send messages.", style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(16.dp))
        } else {
            if (replyTo != null) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Replying to: $replyTo", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f), maxLines = 1)
                    TextButton(onClick = { replyTo = null }) { Text("Cancel") }
                }
            }
            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = {
                    state.sendChat("", gif = true, replyTo = replyTo ?: "")
                    replyTo = null
                }) { Icon(Icons.Filled.Gif, "Send GIF") }
                OutlinedTextField(draft, { draft = it }, placeholder = { Text("Message…") }, modifier = Modifier.weight(1f), singleLine = true)
                IconButton(onClick = {
                    if (draft.isNotBlank()) {
                        state.sendChat(draft, replyTo = replyTo ?: "")
                        draft = ""; replyTo = null
                    }
                }) { Icon(Icons.AutoMirrored.Filled.Send, "Send") }
            }
        }
    }
}

@Composable
fun RoomsScreen(state: AppState, nav: Navigator) {
    var roomName by remember { mutableStateOf("") }
    var isPrivate by remember { mutableStateOf(false) }
    var roomAnime by remember { mutableStateOf<FsAnime?>(null) }
    var joinCode by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { nav.pop() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                Text("Watch Together", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            Column(Modifier.padding(horizontal = 16.dp)) {
                Text("Create a room", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(roomName, { roomName = it }, placeholder = { Text("Room name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                AnimePicker(state, "Anime to watch", roomAnime) { roomAnime = it }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Private room", modifier = Modifier.weight(1f))
                    Switch(checked = isPrivate, onCheckedChange = { isPrivate = it })
                }
                Button(
                    onClick = {
                        val anime = roomAnime
                        error = when {
                            !state.isSignedIn -> "Sign in to create a room."
                            roomName.isBlank() -> "Give your room a name."
                            anime == null -> "Pick an anime to watch."
                            else -> null
                        }
                        if (error == null && anime != null) {
                            state.ensureEpisodes(anime.id)
                            state.createRoom(roomName, isPrivate, anime, null) { roomId ->
                                if (roomId != null) {
                                    roomName = ""
                                    nav.push(Route.RoomDetail(roomId))
                                } else {
                                    error = "Could not create the room."
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(12.dp)
                ) { Text("Create Room", fontWeight = FontWeight.Bold) }
                Spacer(Modifier.height(14.dp))
                Text("Join with a code", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(joinCode, { joinCode = it }, placeholder = { Text("Room code") },
                        singleLine = true, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(onClick = {
                        if (joinCode.isNotBlank()) {
                            state.joinRoomByCode(joinCode) { room ->
                                if (room != null) nav.push(Route.RoomDetail(room.id))
                                else error = "No room found with that code."
                            }
                        }
                    }) { Text("Join") }
                }
                if (error != null) Text(error!!, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp))
                Spacer(Modifier.height(16.dp))
                Text("Open rooms — tap to join", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(6.dp))
        }
        items(state.rooms, key = { it.id }) { room ->
            val anime = state.animeById(room.animeId)
            Row(
                Modifier.fillMaxWidth().clickable { nav.push(Route.RoomDetail(room.id)) }
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.width(96.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(8.dp))) {
                    if (room.posterUrl.isNotBlank()) {
                        AsyncImage(model = room.posterUrl, contentDescription = room.animeTitle,
                            contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    } else if (anime != null) {
                        PosterArt(anime, Modifier.fillMaxSize(), showTitle = false)
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(room.name, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                    Text("${room.animeTitle} · Host: ${room.host}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${if (room.isPrivate) "Private · code ${room.code}" else "Public"} · ${if (room.isPlaying) "Playing now" else "Paused"}",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.Filled.PlayArrow, null, tint = MaterialTheme.colorScheme.primary)
            }
        }
        if (state.rooms.isEmpty()) {
            item { Text("No rooms yet — create the first one.", Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

@Composable
fun RoomDetailScreen(state: AppState, nav: Navigator, roomId: String) {
    LaunchedEffect(roomId) { state.openRoom(roomId) }
    DisposableEffect(roomId) { onDispose { state.closeRoom() } }
    val room = state.roomDetail
    var chatDraft by remember { mutableStateOf("") }
    if (room == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Loading room…", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    val anime = state.animeById(room.animeId)
    val isHost = state.isSignedIn && room.hostId == state.uid
    LaunchedEffect(room.animeId) { state.ensureEpisodes(room.animeId) }
    val episodes = state.uiEpisodes(room.animeId)
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { nav.pop() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            Column(Modifier.weight(1f)) {
                Text(room.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                Text("Room code: ${room.code} · ${if (isHost) "You are the host" else "Host: ${room.hostName}"}",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clickable {
            val epId = room.episodeId.ifBlank { episodes.firstOrNull()?.id ?: "" }
            if (epId.isNotBlank()) nav.push(Route.Player(room.animeId, epId))
        }) {
            if (room.posterUrl.isNotBlank()) {
                AsyncImage(model = room.posterUrl, contentDescription = room.animeTitle,
                    contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else if (anime != null) {
                PosterArt(anime, Modifier.fillMaxSize(), showTitle = false)
            }
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)))
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(if (room.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, null, tint = Color.White, modifier = Modifier.size(44.dp))
                Text(
                    "${room.animeTitle} · Episode ${room.episodeNumber} — " +
                        if (room.isPlaying) "playing in sync, tap to open player" else "paused, tap to open player",
                    color = Color.White, fontWeight = FontWeight.Bold
                )
            }
        }
        if (isHost) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically
            ) {
                Button(onClick = { state.setRoomPlayback(!room.isPlaying, room.positionMs) }, modifier = Modifier.weight(1f)) {
                    Text(if (room.isPlaying) "Pause for everyone" else "Play for everyone")
                }
                OutlinedButton(onClick = {
                    val epId = room.episodeId.ifBlank { episodes.firstOrNull()?.id ?: "" }
                    if (epId.isNotBlank()) nav.push(Route.Player(room.animeId, epId))
                }, modifier = Modifier.weight(1f)) {
                    Text("Open Player")
                }
            }
            if (episodes.isNotEmpty()) {
                Text("Set episode", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 16.dp))
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(episodes.take(30), key = { it.id }) { ep ->
                        Box(
                            Modifier.clip(RoundedCornerShape(16.dp))
                                .background(if (room.episodeId == ep.id) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                .clickable {
                                    state.episodeDoc(room.animeId, ep.id)?.let { state.setRoomEpisode(it) }
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text("E${ep.number}", style = MaterialTheme.typography.labelLarge,
                                color = if (room.episodeId == ep.id) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        }
        Text("Members (${state.roomMembers.size})", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(state.roomMembers, key = { it.id }) { member ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    AvatarCircle(member.name.ifBlank { "Fan" }, 44)
                    Text(member.name.substringBefore(" "), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        Text("Room chat", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(16.dp)) {
            items(state.roomMessages, key = { it.id }) { m ->
                Text(
                    "${m.authorName.ifBlank { "Fan" }}: ${m.text}",
                    style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(vertical = 3.dp)
                )
            }
            if (state.roomMessages.isEmpty()) {
                item { Text("No messages yet.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
        if (state.isSignedIn) {
            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(chatDraft, { chatDraft = it }, placeholder = { Text("Message the room…") }, modifier = Modifier.weight(1f), singleLine = true)
                IconButton(onClick = { if (chatDraft.isNotBlank()) { state.sendRoomMessage(chatDraft); chatDraft = "" } }) {
                    Icon(Icons.AutoMirrored.Filled.Send, "Send")
                }
            }
        } else {
            Text("Sign in to chat in rooms.", style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(16.dp))
        }
    }
}
