package io.github.dipu69_star.kairox.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import io.github.dipu69_star.kairox.data.Anime
import kotlin.math.abs

/**
 * AsyncImage with a hard decode-size cap. Every image call site used to
 * hand Coil a bare URL string, so the request size came from the layout
 * constraints — and whenever a card is first measured with an unbounded
 * constraint (lazy lists/grids do this), Coil falls back to decoding at
 * the poster's ORIGINAL size. Catalog posters run to thousands of
 * pixels; a handful of those decodes exhausts the heap of a 4 GB phone
 * and the process dies while entering an image-heavy screen. An
 * explicit size on the request always wins over the layout size, so
 * the decode stays bounded however the card is measured. The caps are
 * ~3–4x the largest on-screen size of each slot: nothing looks softer,
 * the bitmaps are just no longer allowed to be enormous.
 */
@Composable
fun CappedAsyncImage(
    url: String,
    contentDescription: String?,
    maxWidthPx: Int,
    maxHeightPx: Int,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
) {
    val context = LocalContext.current
    val request = remember(url, maxWidthPx, maxHeightPx) {
        ImageRequest.Builder(context).data(url).size(maxWidthPx, maxHeightPx).build()
    }
    AsyncImage(model = request, contentDescription = contentDescription, contentScale = contentScale, modifier = modifier)
}

/**
 * Poster art: the title's real catalog poster (Coil) over its two-tone
 * gradient. Titles without a poster URL — or while the image loads — show
 * the theme's typographic gradient art.
 */
@Composable
fun PosterArt(anime: Anime, modifier: Modifier = Modifier, showTitle: Boolean = true) {
    val a = Color(anime.hueA); val b = Color(anime.hueB)
    Box(
        modifier = modifier
            .background(Brush.linearGradient(listOf(a, b)))
    ) {
        if (anime.posterUrl.isNotBlank()) {
            CappedAsyncImage(
                url = anime.posterUrl,
                contentDescription = anime.title,
                maxWidthPx = 720, maxHeightPx = 1080,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            // soft highlight circle for depth
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .size(90.dp)
                    .background(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.20f), Color.Transparent)), CircleShape)
            )
            Text(
                text = anime.title.take(1),
                color = Color.White.copy(alpha = 0.16f),
                fontSize = 84.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier.align(Alignment.Center)
            )
            if (showTitle) {
                Text(
                    text = anime.title,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    lineHeight = 16.sp,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                )
            }
        }
    }
}

/** Wide hero art: banner image when the catalog has one, else the poster. */
@Composable
fun PosterBanner(anime: Anime, modifier: Modifier = Modifier) {
    val url = anime.bannerUrl.ifBlank { anime.posterUrl }
    val a = Color(anime.hueA); val b = Color(anime.hueB)
    Box(modifier = modifier.background(Brush.linearGradient(listOf(a, b)))) {
        if (url.isNotBlank()) {
            CappedAsyncImage(
                url = url,
                contentDescription = anime.title,
                maxWidthPx = 1280, maxHeightPx = 720,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = anime.title.take(1),
                color = Color.White.copy(alpha = 0.16f),
                fontSize = 120.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier.align(Alignment.Center)
            )
        }
    }
}

/** Episode thumbnail: real thumbnail when present, else the series poster art. */
@Composable
fun EpisodeThumb(anime: Anime?, thumbnailUrl: String, modifier: Modifier = Modifier) {
    Box(modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant)) {
        if (thumbnailUrl.isNotBlank()) {
            CappedAsyncImage(
                url = thumbnailUrl,
                contentDescription = null,
                maxWidthPx = 640, maxHeightPx = 360,
                modifier = Modifier.fillMaxSize()
            )
        } else if (anime != null) {
            PosterArt(anime, Modifier.fillMaxSize(), showTitle = false)
        }
    }
}

@Composable
fun SmallBadge(text: String, accent: Boolean = false) {
    Box(
        Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(if (accent) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.55f))
            .padding(horizontal = 5.dp, vertical = 2.dp)
    ) {
        Text(text, color = if (accent) MaterialTheme.colorScheme.onPrimary else Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun AnimeCard(anime: Anime, onClick: () -> Unit, modifier: Modifier = Modifier, width: Int = 118) {
    Column(modifier = modifier.width(width.dp).clickable { onClick() }) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(0.70f)
                .clip(RoundedCornerShape(12.dp))
        ) {
            PosterArt(anime, Modifier.fillMaxSize())
            Row(
                Modifier.align(Alignment.TopStart).padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (anime.sub) SmallBadge("SUB")
                if (anime.dub) SmallBadge("DUB", accent = true)
            }
            Box(Modifier.align(Alignment.TopEnd).padding(6.dp)) { SmallBadge(anime.type.uppercase()) }
            // Entry-only titles (nothing uploaded yet): say so on the card
            // itself, so users don't tap through to a dead end.
            if (anime.episodes == 0) {
                Box(Modifier.align(Alignment.BottomStart).padding(6.dp)) { SmallBadge("No episodes yet") }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(anime.title, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Star, null, tint = Color(0xFFFACC15), modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(2.dp))
            Text(
                "${anime.rating} · ${anime.year} · ${anime.status}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(4.dp, 18.dp).clip(RoundedCornerShape(2.dp)).background(MaterialTheme.colorScheme.primary))
        Spacer(Modifier.width(8.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        if (action != null && onAction != null) {
            Text(action, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.clickable { onAction() }.padding(4.dp))
        }
    }
}

@Composable
fun AnimeRail(title: String, items: List<Anime>, onOpen: (Anime) -> Unit) {
    if (items.isEmpty()) return
    SectionHeader(title)
    LazyRow(
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(items, key = { it.id }) { AnimeCard(it, onClick = { onOpen(it) }) }
    }
    Spacer(Modifier.height(14.dp))
}

@Composable
fun AvatarCircle(name: String, size: Int = 40, online: Boolean? = null) {
    val seed = abs(name.hashCode())
    val c1 = Color(0xFF000000 or (seed.toLong() and 0xFFFFFF) or 0xFF303050)
    Box(Modifier.size(size.dp)) {
        Box(
            Modifier.fillMaxSize().clip(CircleShape)
                .background(Brush.linearGradient(listOf(Color(0xFF38BDF8), c1))),
            contentAlignment = Alignment.Center
        ) {
            Text(name.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Bold, fontSize = (size * 0.42).sp)
        }
        if (online != null) {
            Box(
                Modifier.align(Alignment.BottomEnd).size((size * 0.28).dp).clip(CircleShape)
                    .background(if (online) Color(0xFF22C55E) else Color(0xFF64748B))
            )
        }
    }
}

/**
 * Author avatar for community content: the author's real profile photo
 * when the stored authorPhotoUrl is an http(s) URL (Google sign-in photo
 * or a profile photoUrl), otherwise the gradient-initial [AvatarCircle]
 * every author row in the app already falls back to.
 */
@Composable
fun AuthorAvatar(name: String, photoUrl: String, size: Int = 40) {
    if (photoUrl.startsWith("http")) {
        CappedAsyncImage(
            url = photoUrl,
            contentDescription = name,
            maxWidthPx = 160, maxHeightPx = 160,
            modifier = Modifier.size(size.dp).clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
        )
    } else {
        AvatarCircle(name, size)
    }
}

@Composable
fun SkeletonRow() {
    val transition = rememberInfiniteTransition(label = "sk")
    val alpha by transition.animateFloat(0.35f, 0.75f, infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "a")
    LazyRow(
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(5) {
            Column(Modifier.width(118.dp)) {
                Box(Modifier.fillMaxWidth().aspectRatio(0.70f).clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = alpha)))
                Spacer(Modifier.height(6.dp))
                Box(Modifier.fillMaxWidth(0.8f).height(12.dp).clip(RoundedCornerShape(4.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = alpha)))
            }
        }
    }
}

@Composable
fun RateStars(current: Int, onRate: (Int) -> Unit) {
    Row {
        (1..5).forEach { i ->
            Icon(
                Icons.Filled.Star, contentDescription = "Rate $i",
                tint = if (i <= current) Color(0xFFFACC15) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                modifier = Modifier.size(30.dp).clickable { onRate(i) }.padding(2.dp)
            )
        }
    }
}
