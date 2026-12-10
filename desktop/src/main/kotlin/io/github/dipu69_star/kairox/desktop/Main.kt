package io.github.dipu69_star.kairox.desktop

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import io.github.dipu69_star.kairox.desktop.data.AuthRepository
import io.github.dipu69_star.kairox.desktop.data.CatalogRepository
import io.github.dipu69_star.kairox.desktop.data.FirestoreClient
import io.github.dipu69_star.kairox.desktop.ui.App
import io.github.dipu69_star.kairox.desktop.ui.KaiRoxTheme
import org.jetbrains.skia.Image

private fun loadAppIcon(): Painter? = runCatching {
    val bytes = object {}.javaClass.getResourceAsStream("/icon.png")?.use { it.readBytes() }
        ?: return null
    BitmapPainter(Image.makeFromEncoded(bytes).toComposeImageBitmap())
}.getOrNull()

fun main() {
    val auth = AuthRepository()
    val firestore = FirestoreClient(tokenProvider = { auth.currentToken() })
    val catalogRepository = CatalogRepository(firestore)
    val icon = loadAppIcon()

    application {
        val windowState = rememberWindowState(width = 1280.dp, height = 820.dp)
        var isFullscreen by remember { mutableStateOf(false) }

        // Warm up the stored session's ID token in the background; catalog
        // browsing works as guest either way.
        LaunchedEffect(Unit) { runCatching { auth.validToken() } }

        LaunchedEffect(isFullscreen) {
            windowState.placement =
                if (isFullscreen) WindowPlacement.Fullscreen else WindowPlacement.Floating
        }

        Window(
            onCloseRequest = ::exitApplication,
            state = windowState,
            title = "KaiRox",
            icon = icon
        ) {
            KaiRoxTheme {
                App(
                    auth = auth,
                    catalogRepository = catalogRepository,
                    isFullscreen = isFullscreen,
                    onToggleFullscreen = { isFullscreen = !isFullscreen }
                )
            }
        }
    }
}
