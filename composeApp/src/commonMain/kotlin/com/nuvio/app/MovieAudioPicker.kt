package com.nuvio.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.nuvio.app.core.ui.NuvioLoadingIndicator
import com.nuvio.app.core.ui.nuvio
import com.nuvio.app.features.debrid.DebridSettingsRepository
import com.nuvio.app.features.debrid.DirectDebridPlaybackResolver
import com.nuvio.app.features.home.MetaPreview
import com.nuvio.app.features.player.languageLabelForCode
import com.nuvio.app.features.player.updateMoviePrebuffer
import com.nuvio.app.features.streams.MovieAudioChoice
import com.nuvio.app.features.streams.StreamLaunch
import com.nuvio.app.features.streams.StreamsRepository
import com.nuvio.app.features.streams.StreamsUiState
import com.nuvio.app.features.streams.movieAudioChoices
import com.nuvio.app.features.streams.resolveStreamResumeState
import com.nuvio.app.features.watching.domain.isSeriesLikeWatchingContentType
import com.nuvio.app.features.watchprogress.ContinueWatchingItem
import com.nuvio.app.features.watchprogress.WatchProgressRepository
import com.nuvio.app.features.watchprogress.shouldTreatAsInProgressForContinueWatching
import com.nuvio.app.features.watchprogress.toContinueWatchingItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withContext
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.action_close
import nuvio.composeapp.generated.resources.home_movie_audio
import nuvio.composeapp.generated.resources.home_movie_no_audio
import nuvio.composeapp.generated.resources.home_movie_streams
import nuvio.composeapp.generated.resources.home_view_details
import nuvio.composeapp.generated.resources.player_loading_preparing
import nuvio.composeapp.generated.resources.streams_finding_streams
import org.jetbrains.compose.resources.stringResource

internal fun MetaPreview.startedItem(): ContinueWatchingItem? {
    val progress = when {
        type == "movie" -> WatchProgressRepository.progressForVideo(id, id)
        type.isSeriesLikeWatchingContentType() -> WatchProgressRepository.resumeEntryForSeries(id)
        else -> null
    }
    return progress?.takeIf { it.shouldTreatAsInProgressForContinueWatching() }?.toContinueWatchingItem()
}

internal val ContinueWatchingItem.hasPlaybackToResume: Boolean
    get() = !isNextUp && !isWatched && !isReleaseAlert &&
        (resumePositionMs > 0L || (resumeProgressFraction ?: 0f) > 0f)

// Use a representative country where the language and country codes differ.
internal fun movieLanguageFlag(language: String): String {
    val country = when (val code = language.lowercase()) {
        "en", "cy" -> "gb"
        "es-419" -> "mx"
        "pt-br" -> "br"
        "zh", "zh-cn" -> "cn"
        "zh-tw" -> "tw"
        "af", "zu" -> "za"
        "sq" -> "al"
        "am" -> "et"
        "ar" -> "sa"
        "hy" -> "am"
        "eu", "ca", "gl" -> "es"
        "be" -> "by"
        "bn" -> "bd"
        "ba", "bs" -> "ba"
        "my" -> "mm"
        "cs" -> "cz"
        "da" -> "dk"
        "et" -> "ee"
        "tl" -> "ph"
        "ka" -> "ge"
        "el" -> "gr"
        "gu", "hi", "kn", "ml", "mr", "pa", "ta", "te" -> "in"
        "he" -> "il"
        "ga" -> "ie"
        "ja" -> "jp"
        "kk" -> "kz"
        "km" -> "kh"
        "ko" -> "kr"
        "lo" -> "la"
        "ms" -> "my"
        "ne" -> "np"
        "fa" -> "ir"
        "sr" -> "rs"
        "si" -> "lk"
        "sl" -> "si"
        "sw" -> "ke"
        "sv" -> "se"
        "uk" -> "ua"
        "ur" -> "pk"
        "vi" -> "vn"
        else -> code
    }
    return buildString {
        for (letter in country) {
            append('\uD83C')
            append('\uDDE6' + (letter - 'a'))
        }
    }
}

internal fun MetaPreview.movieLaunch(profileId: Int): StreamLaunch {
    val resume = resolveStreamResumeState(
        WatchProgressRepository.progressForVideo(id, id), null, null, startFromBeginning = false,
    )
    return StreamLaunch(
        profileId = profileId, type = type, videoId = id, parentMetaId = id, parentMetaType = type,
        title = name, logo = logo, poster = poster, background = banner ?: landscapePoster,
        pauseDescription = description, resumePositionMs = resume.positionMs,
        resumeProgressFraction = resume.progressFraction, manualSelection = true,
    )
}

internal fun ContinueWatchingItem.movieLaunch(profileId: Int) = StreamLaunch(
    profileId = profileId, type = parentMetaType, videoId = videoId,
    parentMetaId = parentMetaId, parentMetaType = parentMetaType,
    title = title, logo = logo, poster = poster, background = (rawBackgroundUrl ?: background)?.takeIf(String::isNotBlank),
    pauseDescription = pauseDescription, resumePositionMs = resumePositionMs,
    resumeProgressFraction = resumeProgressFraction, manualSelection = true,
)

@Composable
internal fun MovieAudioPicker(
    movie: StreamLaunch,
    p2pEnabled: Boolean,
    onDismiss: () -> Unit,
    onDetails: () -> Unit,
    onPlay: (StreamLaunch) -> Unit,
) {
    val token = StreamsRepository.requestToken(movie.type, movie.videoId, manualSelection = true)
    var loading by remember(movie) { mutableStateOf(true) }
    var choices by remember(movie) { mutableStateOf(emptyList<MovieAudioChoice>()) }
    var handedOff by remember(movie) { mutableStateOf(false) }
    val settings = remember(movie) { DebridSettingsRepository.snapshot() }
    suspend fun options(state: StreamsUiState) = withContext(Dispatchers.Default) {
        movieAudioChoices(state.groups.flatMap { it.streams }, settings, p2pEnabled, movie.title)
    }

    DisposableEffect(movie) {
        StreamsRepository.reload(movie.type, movie.videoId, movie.parentMetaId, manualSelection = true)
        onDispose {
            if (!handedOff) {
                updateMoviePrebuffer(emptyList(), selected = false)
                if (StreamsRepository.uiState.value.requestToken == token) StreamsRepository.clear()
            }
        }
    }
    LaunchedEffect(movie, p2pEnabled) {
        StreamsRepository.uiState.collectLatest { state ->
            if (state.requestToken != token) return@collectLatest
            val next = options(state)
            if (handedOff) return@collectLatest
            choices = next
            loading = state.isAnyLoading
            val candidates = next.mapNotNull { choice ->
                val stream = choice.streams.firstOrNull() ?: return@mapNotNull null
                // Only reuse an existing debrid link. Creating a new one requires a user selection.
                DirectDebridPlaybackResolver.cachedPlayableStream(stream, null, null) ?: stream
            }
            if (!handedOff) updateMoviePrebuffer(candidates, selected = false)
        }
    }
    MovieAudioDialog(
        title = movie.title, choices = choices, loading = loading, preparing = handedOff,
        poster = movie.poster, backdrop = movie.background,
        onSelect = { pick ->
            // The row already holds ranked sources. Never wait for unrelated add-ons after a tap.
            if (!handedOff && StreamsRepository.playRankedSources(token, pick.streams)) {
                handedOff = true
                onPlay(movie.copy(quickPlayLanguage = pick.language))
            }
        },
        onDismiss = onDismiss, onDetails = onDetails,
        onManual = {
            updateMoviePrebuffer(emptyList(), selected = false)
            handedOff = true
            onPlay(movie)
        },
    )
}

@Composable
internal fun MovieAudioDialog(
    title: String,
    choices: List<MovieAudioChoice>,
    loading: Boolean,
    preparing: Boolean,
    onSelect: (MovieAudioChoice) -> Unit,
    onDismiss: () -> Unit,
    onDetails: () -> Unit,
    onManual: () -> Unit,
    poster: String? = null,
    backdrop: String? = null,
) {
    val tokens = MaterialTheme.nuvio
    val space = tokens.spacing
    val colors = tokens.colors
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BoxWithConstraints(Modifier.fillMaxSize().background(colors.background)) {
            val languageHeight = maxHeight * 0.38f
            val portrait = maxHeight > maxWidth
            val vertical = poster?.takeIf { it.isNotBlank() }
            val horizontal = backdrop?.takeIf { it.isNotBlank() }
            val artwork = if (portrait) vertical ?: horizontal else horizontal ?: vertical
            AsyncImage(
                model = artwork, contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(), alignment = Alignment.TopCenter,
            )
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                0f to Color.Transparent,
                0.26f to Color.Black.copy(alpha = 0.10f),
                0.68f to Color.Black.copy(alpha = 0.80f),
                1f to Color.Black,
            )))
            Column(
                modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().safeDrawingPadding()
                    .verticalScroll(rememberScrollState()).padding(
                        horizontal = space.screenHorizontal, vertical = space.cardPadding,
                    ),
                verticalArrangement = Arrangement.spacedBy(space.listGap),
            ) {
                Text(title, style = MaterialTheme.typography.headlineMedium, color = Color.White,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(space.listGap)) {
                    Text(
                        stringResource(when {
                            preparing -> Res.string.player_loading_preparing
                            loading && choices.isEmpty() -> Res.string.streams_finding_streams
                            else -> Res.string.home_movie_audio
                        }),
                        style = MaterialTheme.typography.bodyLarge, color = colors.textSecondary,
                    )
                    if (loading || preparing) NuvioLoadingIndicator(size = tokens.icons.md)
                }
                if (!preparing && choices.isNotEmpty()) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth().heightIn(max = languageHeight)
                            .verticalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(space.controlGap),
                        verticalArrangement = Arrangement.spacedBy(space.controlGap),
                    ) {
                        choices.forEachIndexed { index, choice ->
                            androidx.compose.runtime.key(choice.language) {
                                MovieLanguageChip(choice, highlighted = index == 0, onClick = { onSelect(choice) })
                            }
                        }
                    }
                } else if (!loading && !preparing) {
                    Text(stringResource(Res.string.home_movie_no_audio), color = colors.textPrimary)
                    Button(onClick = onManual) {
                        Text(stringResource(Res.string.home_movie_streams))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(space.controlGap)) {
                    if (!preparing) TextButton(onClick = onDetails) {
                        Text(stringResource(Res.string.home_view_details), color = colors.textSecondary)
                    }
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(Res.string.action_close), color = colors.textSecondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun MovieLanguageChip(choice: MovieAudioChoice, highlighted: Boolean, onClick: () -> Unit) {
    val tokens = MaterialTheme.nuvio
    val color = if (highlighted) tokens.colors.textInverse else tokens.colors.textPrimary
    Surface(
        onClick = onClick, shape = tokens.shapes.chip,
        color = if (highlighted) tokens.colors.textPrimary else tokens.colors.surfaceElevated,
        contentColor = color,
    ) {
        Row(
            Modifier.heightIn(min = 48.dp).padding(horizontal = tokens.spacing.cardPaddingCompact),
            horizontalArrangement = Arrangement.spacedBy(tokens.spacing.controlGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val media = choice.media
            val flag = movieLanguageFlag(choice.language)
            val name = if (choice.language == "es" && media?.castilian == true) "Castellano"
                else languageLabelForCode(choice.language)
            Text(flag)
            Text(name, style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.weight(1f, fill = false), maxLines = 2, overflow = TextOverflow.Ellipsis)
            choice.qualityLabel?.let { quality ->
                Text(
                    quality,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.border(tokens.borders.thin, color.copy(alpha = 0.4f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                )
            }
        }
    }
}
