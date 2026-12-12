package io.github.dipu69_star.kairox.ui.screens

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.dipu69_star.kairox.data.model.LEVEL_BADGES
import io.github.dipu69_star.kairox.ui.AppState
import io.github.dipu69_star.kairox.ui.components.AnimeRail
import io.github.dipu69_star.kairox.ui.components.AvatarCircle
import io.github.dipu69_star.kairox.ui.components.CappedAsyncImage
import io.github.dipu69_star.kairox.ui.components.SectionHeader
import io.github.dipu69_star.kairox.ui.components.decodeProfileImage
import io.github.dipu69_star.kairox.ui.components.encodeGalleryImage
import io.github.dipu69_star.kairox.ui.navigation.Navigator
import io.github.dipu69_star.kairox.ui.navigation.Route
import io.github.dipu69_star.kairox.ui.theme.SkyBlue
import io.github.dipu69_star.kairox.ui.theme.SkyDeep
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Decodes a Base64 profile image (users doc photoData/bannerData) to a bitmap. */
@Composable
fun rememberProfileBitmap(data: String?): androidx.compose.ui.graphics.ImageBitmap? {
    return remember(data) {
        val bytes = decodeProfileImage(data)
        if (bytes == null) null
        else runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull()
    }
}

@Composable
fun ProfileAvatar(state: AppState, size: Int, modifier: Modifier = Modifier) {
    val bitmap = rememberProfileBitmap(state.userPhotoData.ifBlank { null })
    Box(modifier.size(size.dp)) {
        when {
            bitmap != null -> Image(bitmap, state.userName, contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(CircleShape))
            state.userPhotoUrl.isNotBlank() -> CappedAsyncImage(state.userPhotoUrl, state.userName,
                maxWidthPx = 256, maxHeightPx = 256,
                modifier = Modifier.fillMaxSize().clip(CircleShape))
            else -> AvatarCircle(state.userName, size)
        }
    }
}

@Composable
fun ProfileScreen(state: AppState, nav: Navigator) {
    // 2.1.0 (owner's order): guests browse freely; the glass login page
    // lives here in the Profile tab. Signing in swaps this tab to the
    // profile below automatically via auth state.
    if (!state.isSignedIn || state.authHold) {
        var signUp by remember { mutableStateOf(false) }
        if (signUp) {
            RegisterScreen(state, onSuccess = { signUp = false },
                onLogin = { signUp = false },
                onBack = { nav.switchTab(Route.Home) }, bottomPadding = 110)
        } else {
            LoginScreen(state, onSuccess = {},
                onRegister = { signUp = true },
                onBack = { nav.switchTab(Route.Home) }, bottomPadding = 110)
        }
        return
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var photoMessage by remember { mutableStateOf<String?>(null) }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null && state.isSignedIn) {
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    encodeGalleryImage(context, uri, 512, 512, 160_000)
                }
                when (result) {
                    is io.github.dipu69_star.kairox.ui.components.GalleryEncodeResult.Success -> {
                        state.updateProfilePhotoData(result.encoded)
                        photoMessage = "Profile photo updated."
                    }
                    is io.github.dipu69_star.kairox.ui.components.GalleryEncodeResult.Failure ->
                        photoMessage = "That photo could not be used (${result.reason})."
                }
            }
        }
    }
    val watched = state.watchStatus.count { it.value == "Completed" }
    val watching = state.watchStatus.count { it.value == "Watching" }
    val episodesWatched = state.history.size
    val hoursWatched = (state.history.sumOf { it.positionMs } / 3_600_000L).toInt()
    val profile = state.profile
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 110.dp)) {
        item {
            var verifyMessage by remember { mutableStateOf<String?>(null) }
            Column(Modifier.padding(horizontal = 16.dp)) {
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.clickable {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                    ) {
                        ProfileAvatar(state, 72)
                        Box(
                            Modifier.align(Alignment.BottomEnd).size(22.dp).clip(CircleShape)
                                .background(SkyBlue),
                            contentAlignment = Alignment.Center
                        ) { Icon(Icons.Filled.Edit, "Change photo", tint = Color.White, modifier = Modifier.size(13.dp)) }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(state.userName, style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold, maxLines = 1)
                            IconButton(onClick = { nav.push(Route.EditProfile) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Filled.Edit, "Edit profile", tint = SkyBlue, modifier = Modifier.size(17.dp))
                            }
                        }
                        Text(state.userHandle, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.clip(RoundedCornerShape(8.dp))
                                    .background(Brush.horizontalGradient(listOf(SkyBlue, SkyDeep)))
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text("Level ${state.level}", color = Color.White,
                                    style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.width(10.dp))
                            Icon(Icons.Filled.Star, null, tint = Color(0xFFFACC15), modifier = Modifier.size(17.dp))
                            Text(" ${state.points} pts", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                if (photoMessage != null) {
                    Text(photoMessage!!, style = MaterialTheme.typography.labelSmall, color = SkyBlue,
                        modifier = Modifier.padding(top = 6.dp))
                }
                if (!profile?.bio.isNullOrBlank()) {
                    Text(profile?.bio ?: "", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 8.dp))
                }
                Spacer(Modifier.height(12.dp))
                LinearProgressIndicator(
                    progress = { (state.points % 500) / 500f },
                    color = SkyBlue, modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                )
                Text("${500 - (state.points % 500)} pts to Level ${state.level + 1}",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp))
                val email = state.firebaseUser?.email
                if (!email.isNullOrBlank() && state.firebaseUser?.isEmailVerified == false) {
                    Spacer(Modifier.height(14.dp))
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.surface).padding(16.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Email, null, tint = SkyBlue)
                            Text("  Verify your email", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Text("$email is not verified yet. We'll send a link to it — open it to verify.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = { state.resendVerification { verifyMessage = it } },
                            modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(24.dp)
                        ) { Text("Send verification email", fontWeight = FontWeight.Bold) }
                        if (verifyMessage != null) {
                            Text(verifyMessage!!, style = MaterialTheme.typography.labelSmall, color = SkyBlue,
                                modifier = Modifier.padding(top = 8.dp))
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                // Real KaiRox features only — no invented tiers or ad claims.
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surface).padding(16.dp)
                ) {
                    Text("Your benefits · KaiRox Member", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    listOf(
                        "Browse and stream the full catalog",
                        "Downloads for offline watching",
                        "My List and favourites synced to your account",
                        "Community posts, comments and chat",
                        "Watch Together rooms with friends",
                        "Your own profile picture",
                    ).forEach { benefit ->
                        Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.CheckCircle, null, tint = SkyBlue, modifier = Modifier.size(19.dp))
                            Text("  $benefit", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    StatBox("Completed", "$watched")
                    StatBox("Watching", "$watching")
                    StatBox("Episodes", "$episodesWatched")
                    StatBox("Hours", "$hoursWatched")
                    StatBox("Favourites", "${state.favourites.size}")
                }
                Spacer(Modifier.height(8.dp))
            }
            ProfileRow(Icons.Filled.History, "Continue Watching") { nav.switchTab(Route.MyList) }
            ProfileRow(Icons.Filled.Download, "Downloads") { nav.push(Route.Downloads) }
            ProfileRow(Icons.Filled.Chat, "Friends & Chat") { nav.push(Route.ChatList) }
            ProfileRow(Icons.Filled.Groups, "Watch Together") { nav.push(Route.Rooms) }
            ProfileRow(Icons.Filled.Favorite, "My List") { nav.switchTab(Route.MyList) }
            ProfileRow(Icons.Filled.Star, "Rewards & Shop") { nav.push(Route.Shop) }
            ProfileRow(Icons.Filled.Notifications, "Notifications") { nav.push(Route.Notifications) }
            ProfileRow(Icons.Filled.Settings, "Settings") { nav.push(Route.Settings) }
        }
        item {
            Spacer(Modifier.height(14.dp))
            AnimeRail("Favourites", state.favourites.mapNotNull { state.animeById(it) }) { nav.push(Route.Detail(it.id)) }
        }
        // My Posts are real lazy items, not a forEach inside one item:
        // the old shape composed EVERY post card at once the moment the
        // section scrolled into view (one giant LazyColumn item), which
        // janked — and on weak phones could OOM — Profile entry for
        // anyone with a long post history.
        item { SectionHeader("My Posts") }
        val myPosts = if (state.isSignedIn) state.posts.filter { it.authorId == state.uid } else emptyList()
        if (myPosts.isEmpty()) {
            item {
                Text(
                    if (state.isSignedIn) "You have not posted yet." else "Sign in to post in the community.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }
        items(myPosts, key = { it.id }) { p ->
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surface).padding(14.dp)
                    .clickable { nav.push(Route.Comments(p.id)) }
            ) {
                Text(p.text, style = MaterialTheme.typography.bodyLarge)
                Text("▲ ${p.likes} · ${p.comments} comments · ${p.time}", style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun ProfileRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = SkyBlue, modifier = Modifier.size(23.dp))
        Text("   $label", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun StatBox(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun ShopScreen(state: AppState, nav: Navigator) {
    var message by remember { mutableStateOf<String?>(null) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { nav.pop() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                Text("Rewards & Shop", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            Column(Modifier.padding(horizontal = 16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Star, null, tint = Color(0xFFFACC15))
                    Text(" ${state.points} points · Level ${state.level}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                if (!state.isSignedIn) {
                    Text("Sign in to earn points and shop — guests cannot hold a wallet.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp))
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surface)
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Daily login reward", style = MaterialTheme.typography.labelLarge)
                        Text("+50 points, once per day", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Button(
                        onClick = {
                            state.claimDaily { gained ->
                                message = if (gained > 0) "Daily reward claimed: +$gained pts" else "Already claimed today."
                            }
                        },
                        enabled = state.isSignedIn && !state.dailyClaimed
                    ) {
                        Text(if (state.dailyClaimed) "Claimed ✓" else "Claim")
                    }
                }
                if (message != null) Text(message!!, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp))
                Spacer(Modifier.height(16.dp))
                Text("Levels & Badges", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LEVEL_BADGES.forEachIndexed { i, name ->
                        val unlocked = state.level > i
                        Box(
                            Modifier.clip(RoundedCornerShape(10.dp))
                                .background(if (unlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Text(name, fontSize = 11.sp, color = if (unlocked) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text("Avatar & Profile Shop", style = MaterialTheme.typography.titleMedium)
            }
        }
        item {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.height(430.dp)
            ) {
                gridItems(state.shopItems, key = { it.id }) { item ->
                    val owned = state.ownedItems.contains(item.id)
                    Column(
                        Modifier.clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surface).padding(10.dp)
                    ) {
                        Box(
                            Modifier.fillMaxWidth().aspectRatio(1.4f).clip(RoundedCornerShape(10.dp))
                                .background(Brush.linearGradient(listOf(Color(item.hueA), Color(item.hueB)))),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(item.name.take(1), color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Black)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(item.name, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                        Text(item.kind, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(6.dp))
                        Button(
                            onClick = {
                                state.buy(item) { ok, err ->
                                    message = when {
                                        ok -> "Purchased ${item.name}!"
                                        err.isNotBlank() -> err
                                        else -> "Not enough points for ${item.name}."
                                    }
                                }
                            },
                            enabled = !owned,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(if (owned) "Owned ✓" else "Buy · ${item.price} pts") }
                    }
                }
            }
        }
        item {
            Column(Modifier.padding(horizontal = 16.dp)) {
                Text("Inventory", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                if (state.ownedItems.isEmpty()) {
                    Text("Nothing owned yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    state.ownedItems.forEach { id ->
                        val item = state.shopItems.firstOrNull { it.id == id }
                        Text("• ${item?.name ?: id} (${item?.kind ?: ""})", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(vertical = 2.dp))
                    }
                }
                Text("Your wallet and inventory are stored on your account and sync across devices.",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp))
            }
        }
    }
}

@Composable
fun NotificationsScreen(state: AppState, nav: Navigator) {
    LaunchedEffect(state.uid) { state.markNotificationsRead() }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { nav.pop() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                Text("Notifications", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
        }
        if (!state.isSignedIn) {
            item {
                Text("Sign in to see notifications about your posts and comments.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp))
            }
        } else if (state.notifications.isEmpty()) {
            item {
                Text("No notifications yet — community activity on your posts will show up here.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp))
            }
        }
        items(state.notifications.toList(), key = { it.id }) { n ->
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 7.dp)
                    .clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surface).padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(n.title, style = MaterialTheme.typography.labelLarge)
                    Text(n.body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(n.time, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (n.postId.isNotBlank()) {
                    OutlinedButton(onClick = { nav.push(Route.Comments(n.postId)) }) { Text("View") }
                }
            }
        }
    }
}
