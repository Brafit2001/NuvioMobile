package com.nuvio.app.features.home.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImagePainter
import coil3.compose.LocalPlatformContext
import coil3.compose.rememberAsyncImagePainter
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.nuvio.app.core.ui.focusedAlignment
import com.nuvio.app.core.ui.rememberBackdropFocusState
import com.nuvio.app.features.home.MetaPreview
import kotlinx.coroutines.delay

private const val POSTER_DELAY_MS = 400L

internal data class HeroArtwork(
    val backdrop: Painter?,
    val alignment: Alignment,
    val logo: Painter?,
)

@Composable
internal fun rememberHeroArtwork(
    item: MetaPreview,
    width: Int,
    height: Int,
    layout: HomeHeroLayout,
): HeroArtwork {
    val banner = item.banner?.takeIf { it.isNotBlank() } ?: item.landscapePoster?.takeIf { it.isNotBlank() }
    val poster = item.poster?.takeIf { it.isNotBlank() } ?: item.rawPosterUrl
    val alignment = if (layout.isTablet) Alignment.TopCenter else Alignment.Center
    val background = heroBackdrop(banner, width, height, alignment)
    // Keep an already visible poster in place when details supply a banner later.
    val fallback = if (background.painter == null && !poster.isNullOrBlank() && poster != banner) {
        var loadPoster by remember(poster) { mutableStateOf(banner == null) }
        if (!loadPoster) {
            LaunchedEffect(banner, background.failed) {
                if (banner != null && !background.failed) delay(POSTER_DELAY_MS)
                loadPoster = true
            }
        }
        if (loadPoster) heroBackdrop(poster, width, height, alignment) else null
    } else null
    val backdrop = fallback ?: background
    val logoWidth = (width * layout.contentWidthFraction * layout.logoWidthFraction).toInt()
    val logo = heroImage(item.logo, logoWidth, (logoWidth / 2.6f).toInt(), ContentScale.Fit)
    return HeroArtwork(
        backdrop = backdrop.painter,
        alignment = backdrop.alignment,
        logo = (logo as? AsyncImagePainter.State.Success)?.painter,
    )
}

private data class HeroBackdrop(val painter: Painter?, val alignment: Alignment, val failed: Boolean)

@Composable
private fun heroBackdrop(url: String?, width: Int, height: Int, alignment: Alignment): HeroBackdrop {
    val focus = rememberBackdropFocusState(url)
    val image = heroImage(url, width, height, ContentScale.Crop) {
        focus.onImageLoaded(it.result.image)
    }
    return HeroBackdrop(
        painter = if (image is AsyncImagePainter.State.Success && focus.isResolved) image.painter else null,
        alignment = focus.focusedAlignment(alignment),
        failed = image is AsyncImagePainter.State.Error,
    )
}

@Composable
private fun heroImage(
    url: String?,
    width: Int,
    height: Int,
    scale: ContentScale,
    onSuccess: ((AsyncImagePainter.State.Success) -> Unit)? = null,
): AsyncImagePainter.State? {
    if (url.isNullOrBlank()) return null
    val context = LocalPlatformContext.current
    return key(url) {
        val request = remember(context, url, width, height) {
            ImageRequest.Builder(context)
                .data(url)
                .size(width.coerceAtLeast(1), height.coerceAtLeast(1))
                .crossfade(false)
                .build()
        }
        val painter = rememberAsyncImagePainter(model = request, contentScale = scale, onSuccess = onSuccess)
        val state by painter.state.collectAsState()
        state
    }
}
