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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material.icons.filled.Download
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
import coil.compose.AsyncImage
import io.github.dipu69_star.kairox.data.model.LEVEL_BADGES
import io.github.dipu69_star.kairox.ui.AppState
import io.github.dipu69_star.kairox.ui.components.AnimeRail
import io.github.dipu69_star.kairox.ui.components.AvatarCircle
import io.github.dipu69_star.kairox.ui.components.SectionHeader
import io.github.dipu69_star.kairox.ui.components.decodeProfileImage
import io.github.dipu69_star.kairox.ui.components.encodeGalleryImage
import io.github.dipu69_star.kairox.ui.navigation.Navigator
import io.github.dipu69_star.kairox.ui.navigation.Route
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
            state.userPhotoUrl.isNotBlank() -> AsyncImage(state.userPhotoUrl, state.userName,
                contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().clip(CircleShape))
            else -> AvatarCircle(state.userName, size)
        }
    }
}

@Composable
fun ProfileScreen(state: AppState, nav: Navigator) {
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
    val bannerBitmap = rememberProfileBitmap(profile?.bannerData?.ifBlank { null })
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 110.dp)) {
        item {
            Box(Modifier.fillMaxWidth().height(110.dp)) {
                when {
                    bannerBitmap != null -> Image(bannerBitmap, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    !profile?.bannerUrl.isNullOrBlank() -> AsyncImage(profile?.bannerUrl, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    else -> Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF0C4A6E), Color(0xFF38BDF8)))))
                }
                Row(Modifier.align(Alignment.TopEnd).padding(8.dp)) {
                    IconButton(onClick = { nav.push(Route.Downloads) }) { Icon(Icons.Filled.Download, "Downloads", tint = Color.White) }
                    IconButton(onClick = { nav.push(Route.Notifications) }) { Icon(Icons.Filled.Notifications, "Notifications", tint = Color.White) }
                    IconButton(onClick = { nav.push(Route.Settings) }) { Icon(Icons.Filled.Settings, "Settings", tint = Color.White) }
                }
            }
            Column(Modifier.padding(horizontal = 16.dp)) {
                // offset (not padding): negative padding throws during measure
                // and crashed this screen; offset shifts the avatar up over the
                // banner without changing the layout size it reserves.
                Box(Modifier.offset(y = (-28).dp)) {
                    Box(
                        Modifier.clickable(enabled = state.isSignedIn) {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                    ) {
                        ProfileAvatar(state, 64)
                        if (state.isSignedIn) {
                            Box(
                                Modifier.align(Alignment.BottomEnd).size(20.dp).clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center
                            ) { Icon(Icons.Filled.Edit, "Change photo", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(12.dp)) }
                        }
                    }
                }
                if (photoMessage != null) {
                    Text(photoMessage!!, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.height(6.dp))
                Text(state.userName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("${state.userHandle} · Level ${state.level} · ${state.points} pts",
                    color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                if (!profile?.bio.isNullOrBlank()) {
                    Text(profile?.bio ?: "", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 4.dp))
                }
                if (state.isSignedIn) {
                    Text("Edit profile", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.clickable { nav.push(Route.EditProfile) }.padding(vertical = 2.dp))
                }
                if (!state.isSignedIn) {
                    Text("You are browsing as a guest. Sign in from Settings to save progress across devices, earn points and post in the community.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    StatBox("Completed", "$watched")
                    StatBox("Watching", "$watching")
                    StatBox("Episodes", "$episodesWatched")
                    StatBox("Hours", "$hoursWatched")
                    StatBox("Favourites", "${state.favourites.size}")
                }
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(progress = { (state.points % 500) / 500f }, modifier = Modifier.fillMaxWidth())
                Text("${500 - (state.points % 500)} pts to Level ${state.level + 1}",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = { nav.push(Route.Shop) }, modifier = Modifier.weight(1f)) { Text("Rewards & Shop") }
                    OutlinedButton(onClick = { nav.switchTab(Route.MyList) }, modifier = Modifier.weight(1f)) { Text("My List") }
                }
            }
        }
        item {
            Spacer(Modifier.height(14.dp))
            AnimeRail("Favourites", state.favourites.mapNotNull { state.animeById(it) }) { nav.push(Route.Detail(it.id)) }
        }
        item {
            SectionHeader("My Posts")
            val myPosts = if (state.isSignedIn) state.posts.filter { it.authorId == state.uid } else emptyList()
            if (myPosts.isEmpty()) {
                Text(
                    if (state.isSignedIn) "You have not posted yet." else "Sign in to post in the community.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
            myPosts.forEach { p ->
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
