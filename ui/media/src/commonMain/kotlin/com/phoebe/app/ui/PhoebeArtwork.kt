package com.phoebe.app.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.annotation.ExperimentalCoilApi
import coil3.compose.AsyncImagePainter
import coil3.compose.LocalPlatformContext
import coil3.compose.asPainter
import coil3.compose.rememberAsyncImagePainter
import coil3.memory.MemoryCache
import coil3.network.ConcurrentRequestStrategy
import coil3.network.NetworkHeaders
import coil3.network.httpHeaders
import coil3.network.ktor3.KtorNetworkFetcherFactory
import coil3.request.ImageRequest
import com.phoebe.app.data.ArtworkOriginSnapshot
import com.phoebe.app.data.applyEmbyFamilyArtworkAuth
import com.phoebe.app.data.ArtworkAuthHolder
import com.phoebe.app.data.ArtworkOriginHolder
import com.phoebe.app.data.bindPlexCoverArt
import com.phoebe.app.data.cachedArtworkPathForUrl
import com.phoebe.app.data.embyFamilyArtworkAuthHeaders
import com.phoebe.app.data.isEmbyFamilyArtworkUrl
import com.phoebe.app.data.isPlexMediaPathOrUrl
import com.phoebe.app.data.isRebaseableServerArtworkUrl
import com.phoebe.app.data.plexAssetPath
import com.phoebe.app.domain.Track
import com.phoebe.app.platform.PlatformStorage
import com.phoebe.app.platform.createPlatformMediaHttpClient
import com.phoebe.app.platform.currentTimeMs
import com.phoebe.app.platform.prefersReducedArtworkEffects
import com.phoebe.app.platform.remoteArtworkCacheMaxEstimatedBytes
import com.phoebe.app.platform.remoteArtworkLoadParallelism
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.http.Url
import io.ktor.http.isSuccess
import io.ktor.http.protocolWithAuthority
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.yield
import kotlin.math.PI
import kotlin.math.max

private const val RemoteArtworkRetryDelayMs = 15_000L
private const val RemoteArtworkPreviewLoadGraceMs = 700L
private const val ArtworkLoadRetryDelayMs = 900L
private const val MaxArtworkLoadAutoRetries = 2

/**
 * App-wide artwork origin + auth snapshot collected once at the root so individual list rows
 * do not each attach two StateFlow collectors and a retry LaunchedEffect while scrolling.
 */
@Immutable
data class ArtworkRuntimeState(
    val origins: ArtworkOriginSnapshot,
    val plexToken: String?,
)

val LocalArtworkRuntimeState = compositionLocalOf<ArtworkRuntimeState?> { null }

@Composable
fun rememberArtworkRuntimeState(): ArtworkRuntimeState {
    val origins by ArtworkOriginHolder.snapshot.collectAsState()
    val plexToken by ArtworkAuthHolder.tokenFlow.collectAsState()
    LaunchedEffect(origins.liveOrigin, plexToken) {
        RemoteArtworkCache.retryFailedLoadsNow()
    }
    return remember(origins, plexToken) {
        ArtworkRuntimeState(origins = origins, plexToken = plexToken)
    }
}

@Composable
fun ArtworkImage(
    seed: String,
    thumbUrl: String?,
    modifier: Modifier = Modifier,
    radius: Dp = 10.dp,
    shape: Shape = RoundedCornerShape(radius),
    elevated: Boolean = true,
    maxDecodeDimension: Int = ListArtworkMaxDecodeDimension,
    fallbackThumbUrl: String? = null,
    alignment: Alignment = Alignment.Center,
    contentScale: ContentScale = ContentScale.Crop,
    pendingResolution: Boolean = false,
) {
    CoilArtworkImage(
        seed = seed,
        thumbUrl = thumbUrl,
        fallbackThumbUrl = fallbackThumbUrl,
        modifier = modifier,
        radius = radius,
        shape = shape,
        elevated = elevated,
        maxDecodeDimension = maxDecodeDimension,
        alignment = alignment,
        contentScale = contentScale,
        pendingResolution = pendingResolution,
    )
}

@Composable
private fun CoilArtworkImage(
    seed: String,
    thumbUrl: String?,
    fallbackThumbUrl: String?,
    modifier: Modifier,
    radius: Dp,
    shape: Shape,
    elevated: Boolean,
    maxDecodeDimension: Int,
    alignment: Alignment,
    contentScale: ContentScale,
    pendingResolution: Boolean = false,
) {
    val providedRuntimeState = LocalArtworkRuntimeState.current
    val artworkOrigins: ArtworkOriginSnapshot
    val plexToken: String?
    if (providedRuntimeState != null) {
        artworkOrigins = providedRuntimeState.origins
        plexToken = providedRuntimeState.plexToken
    } else {
        artworkOrigins = ArtworkOriginHolder.snapshot.collectAsState().value
        plexToken = ArtworkAuthHolder.tokenFlow.collectAsState().value
        LaunchedEffect(artworkOrigins.liveOrigin, plexToken) {
            RemoteArtworkCache.retryFailedLoadsNow()
        }
    }
    val waitingForLiveOrigin = pendingResolution || remember(thumbUrl, fallbackThumbUrl, artworkOrigins, plexToken) {
        listOfNotNull(thumbUrl, fallbackThumbUrl).any { url ->
            url.isNotBlank() && url.isRebaseableServerArtworkUrl()
        } && (artworkOrigins.candidateOrigins().isEmpty() || plexToken.isNullOrBlank())
    }
    val platformContext = LocalPlatformContext.current
    val imageLoader = rememberPhoebeArtworkImageLoader(platformContext)

    // Ultra-fast synchronous Coil memory-cache path: compute the origin-independent key directly
    // from (thumbUrl, fallbackThumbUrl, maxDecodeDimension) without invoking multi-origin URL
    // binding, AsyncImagePainter, StateFlow collectors, or recomposition passes on cached rows.
    val fastCacheKey = remember(thumbUrl, fallbackThumbUrl, maxDecodeDimension) {
        fastPrimaryArtworkCacheKey(thumbUrl, fallbackThumbUrl, maxDecodeDimension)
    }
    val unsizedFallbackCacheKey = remember(thumbUrl, fallbackThumbUrl, maxDecodeDimension) {
        if (maxDecodeDimension >= HeroArtworkMaxDecodeDimension) {
            fastUnsizedPlexArtworkCacheKey(thumbUrl, fallbackThumbUrl)
        } else {
            null
        }
    }
    val memoryCachedPainter = remember(
        imageLoader,
        platformContext,
        fastCacheKey,
        unsizedFallbackCacheKey,
        waitingForLiveOrigin,
    ) {
        if (waitingForLiveOrigin) {
            null
        } else {
            fastCacheKey
                ?.let { imageLoader.memoryCache?.get(MemoryCache.Key(it))?.image?.asPainter(platformContext) }
                ?: unsizedFallbackCacheKey
                    ?.let { imageLoader.memoryCache?.get(MemoryCache.Key(it))?.image?.asPainter(platformContext) }
        }
    }
    if (memoryCachedPainter != null) {
        Image(
            painter = memoryCachedPainter,
            contentDescription = null,
            contentScale = contentScale,
            alignment = alignment,
            modifier = artworkSurfaceModifier(modifier, shape, elevated),
        )
        return
    }

    // If a lower-resolution thumbnail of this exact track/album is already warm in Coil's
    // memory cache (e.g. Home screen -> Full Screen player), show it immediately while the
    // full-resolution hero request loads — and keep it as a fallback if the high-res fetch fails.
    val memoryPreviewPainter = remember(imageLoader, platformContext, thumbUrl, fallbackThumbUrl, maxDecodeDimension) {
        if (maxDecodeDimension <= ThumbnailArtworkMaxDecodeDimension) {
            null
        } else {
            cachedPreviewArtworkPainter(
                imageLoader = imageLoader,
                platformContext = platformContext,
                thumbUrl = thumbUrl,
                fallbackThumbUrl = fallbackThumbUrl,
                requestedDimension = maxDecodeDimension,
            )
        }
    }

    val candidates = remember(thumbUrl, fallbackThumbUrl, maxDecodeDimension, artworkOrigins, plexToken) {
        artworkImageCandidates(thumbUrl, maxDecodeDimension, fallbackThumbUrl, artworkOrigins, plexToken)
    }

    var candidateIndex by remember(candidates) { mutableIntStateOf(0) }
    var retryAttempt by remember(candidates) { mutableIntStateOf(0) }
    val candidate = candidates.getOrNull(candidateIndex)
    var retainedPainter by remember(seed, thumbUrl, fallbackThumbUrl, maxDecodeDimension) {
        mutableStateOf<Painter?>(null)
    }
    var retainFallbackWhileLoading by remember(seed, thumbUrl, fallbackThumbUrl, maxDecodeDimension) {
        mutableStateOf(waitingForLiveOrigin)
    }
    val request = remember(platformContext, candidate) {
        candidate?.let {
            ImageRequest.Builder(platformContext)
                .data(it.fetchUrl)
                .applyArtworkHeaders(it.fetchUrl)
                .applyStableArtworkCacheKeys(it.fetchUrl)
                .build()
        }
    }
    // Paint from Coil's disk cache while the origin is still being probed. Without this the
    // whole screen sits on spinners for as long as `/identity` takes, even though every one of
    // these images is already on disk.
    val diskPreview = if (waitingForLiveOrigin) {
        rememberDiskCachedArtwork(
            imageLoader = imageLoader,
            thumbUrl = thumbUrl,
            fallbackThumbUrl = fallbackThumbUrl,
            maxDecodeDimension = maxDecodeDimension,
            enabled = true,
        )
    } else {
        null
    }
    val painter = key(candidate?.fetchUrl, candidateIndex, maxDecodeDimension, waitingForLiveOrigin, retryAttempt) {
        rememberAsyncImagePainter(model = request, imageLoader = imageLoader)
    }
    val painterState by painter.state.collectAsState()

    // A cold-start request can lose a transient race (connection pool warming up, origin
    // resolving mid-flight) with no other origin left to try. Give it a couple of short,
    // silent retries before conceding to the Missing placeholder, so a passing hiccup does
    // not read to the user as a permanently failed load.
    val errorState = painterState as? AsyncImagePainter.State.Error
    if (errorState != null) {
        LaunchedEffect(errorState) {
            if (errorState.result.throwable !is CancellationException) {
                when {
                    candidateIndex < candidates.lastIndex -> candidateIndex += 1
                    retryAttempt < MaxArtworkLoadAutoRetries -> {
                        delay(ArtworkLoadRetryDelayMs)
                        retryAttempt += 1
                    }
                }
            }
        }
    }

    SideEffect {
        if (waitingForLiveOrigin) {
            retainFallbackWhileLoading = true
        }
        painterState.painter?.let { drawablePainter ->
            retainedPainter = drawablePainter
            retainFallbackWhileLoading = false
        }
    }

    val diskPreviewPainter = remember(diskPreview) { diskPreview?.let(::BitmapPainter) }
    val visualState = resolveCoilArtworkVisualState(
        painterState = painterState,
        hasCandidate = candidate != null,
        exhaustedCandidates = candidateIndex >= candidates.lastIndex && retryAttempt >= MaxArtworkLoadAutoRetries,
        hasRetainedPainter = retainedPainter != null || diskPreviewPainter != null || memoryPreviewPainter != null,
        retainFallbackWhileLoading = retainFallbackWhileLoading,
        waitingForLiveOrigin = waitingForLiveOrigin,
    )
    val displayPainter = when {
        painterState.painter != null -> painter
        retainedPainter != null -> retainedPainter
        memoryPreviewPainter != null -> memoryPreviewPainter
        else -> diskPreviewPainter
    }

    // Direct conditional rendering instead of per-tile Crossfade avoids allocating an offscreen
    // graphicsLayer and flushing layers on RenderThread for every row scrolling into view.
    when (visualState) {
        RemoteArtworkVisualState.Image -> {
            val visiblePainter = displayPainter
            if (visiblePainter != null) {
                Image(
                    painter = visiblePainter,
                    contentDescription = null,
                    contentScale = contentScale,
                    alignment = alignment,
                    modifier = artworkSurfaceModifier(modifier, shape, elevated),
                )
            } else {
                Box(modifier)
            }
        }
        RemoteArtworkVisualState.Loading -> {
            ArtworkLoadingSlot(modifier, radius, shape = shape, elevated = elevated)
        }
        RemoteArtworkVisualState.Missing -> {
            AlbumArtwork(seed, modifier, radius, shape = shape, elevated = elevated)
        }
    }
}

/**
 * One shared loader for every artwork composable.
 *
 * Building a loader per call site also built an HTTP client per call site — on
 * desktop that is an OkHttp client with its own connection pool and dispatcher
 * threads, so a screen full of list rows spun up dozens of them. A single loader
 * also means one shared memory cache, so the same album art decodes once rather
 * than once per widget.
 *
 * Keyed by a lifecycle-stable context ([stableArtworkImageLoaderContext]) so
 * Android configuration changes do not retain old Activities and their caches.
 * Non-Android platforms still key by the supplied context for tests and previews.
 */
private val artworkImageLoaders = mutableMapOf<PlatformContext, ImageLoader>()
private val artworkImageLoaderLock = ArtworkCacheLock()

internal fun phoebeArtworkImageLoader(context: PlatformContext): ImageLoader {
    val loaderContext = stableArtworkImageLoaderContext(context)
    return artworkImageLoaderLock.withCacheLock {
        artworkImageLoaders.getOrPut(loaderContext) { buildArtworkImageLoader(loaderContext) }
    }
}

@Composable
private fun rememberPhoebeArtworkImageLoader(context: PlatformContext): ImageLoader {
    val loaderContext = stableArtworkImageLoaderContext(context)
    return remember(loaderContext) { phoebeArtworkImageLoader(context) }
}

/**
 * Pin this request to an origin-independent cache key.
 *
 * See [stableArtworkCacheKey]: without it Coil keys on the full URL, so the relay host and the
 * session token become part of the key and every cached thumbnail is orphaned the moment either
 * one changes.
 */
private fun ImageRequest.Builder.applyStableArtworkCacheKeys(fetchUrl: String): ImageRequest.Builder {
    val key = stableArtworkCacheKey(fetchUrl) ?: return this
    return memoryCacheKey(key).diskCacheKey(key)
}

private fun cachedPreviewArtworkPainter(
    imageLoader: ImageLoader,
    platformContext: PlatformContext,
    thumbUrl: String?,
    fallbackThumbUrl: String?,
    requestedDimension: Int,
): Painter? {
    val memoryCache = imageLoader.memoryCache ?: return null
    val sources = listOfNotNull(
        thumbUrl?.takeIf { it.isNotBlank() },
        fallbackThumbUrl?.takeIf { it.isNotBlank() && it != thumbUrl },
    )
    for (source in sources) {
        for (dim in ArtworkPreviewMemoryLookupDimensions) {
            if (dim >= requestedDimension) continue
            val key = fastPrimaryArtworkCacheKey(source, null, dim) ?: continue
            val cached = memoryCache[MemoryCache.Key(key)]?.image?.asPainter(platformContext)
            if (cached != null) return cached
        }
    }
    return null
}

/**
 * Decode this artwork straight out of Coil's disk cache, bypassing the request pipeline.
 *
 * Only used while [enabled] (no probed origin), where the pipeline cannot run at all: there is
 * no host to build a URL against. Reading the snapshot directly means a cold start paints known
 * artwork immediately instead of holding spinners for the length of the `/identity` race.
 */
@Composable
private fun rememberDiskCachedArtwork(
    imageLoader: ImageLoader,
    thumbUrl: String?,
    fallbackThumbUrl: String?,
    maxDecodeDimension: Int,
    enabled: Boolean,
): ImageBitmap? = produceState<ImageBitmap?>(
    initialValue = null,
    thumbUrl,
    fallbackThumbUrl,
    maxDecodeDimension,
    enabled,
    imageLoader,
) {
    if (!enabled) {
        value = null
        return@produceState
    }
    val sources = listOfNotNull(
        thumbUrl?.takeIf { it.isNotBlank() },
        fallbackThumbUrl?.takeIf { it.isNotBlank() },
    )
    if (sources.isEmpty()) return@produceState
    value = withContext(artworkIoDispatcher()) {
        sources.firstNotNullOfOrNull { source ->
            placeholderArtworkFetchUrls(source, maxDecodeDimension)
                .firstNotNullOfOrNull { fetchUrl ->
                    val key = stableArtworkCacheKey(fetchUrl) ?: return@firstNotNullOfOrNull null
                    readDiskCachedArtwork(imageLoader, key, maxDecodeDimension)
                }
        }
    }
}.value

@OptIn(ExperimentalCoilApi::class)
private fun readDiskCachedArtwork(
    imageLoader: ImageLoader,
    key: String,
    maxDecodeDimension: Int,
): ImageBitmap? {
    val diskCache = imageLoader.diskCache ?: return null
    return runCatching {
        diskCache.openSnapshot(key)?.use { snapshot ->
            val bytes = diskCache.fileSystem.read(snapshot.data) { readByteArray() }
            bytes.takeIf { it.isNotEmpty() }?.let { decodeImageBitmap(it, maxDecodeDimension) }
        }
    }.getOrNull()
}

@OptIn(ExperimentalCoilApi::class)
private fun buildArtworkImageLoader(context: PlatformContext): ImageLoader =
    ImageLoader.Builder(context)
        .apply {
            artworkMemoryCacheMaxBytes?.let { maxBytes ->
                memoryCache { MemoryCache.Builder().maxSizeBytes(maxBytes).build() }
            }
        }
        .components {
            // Shares RemoteArtworkCache's client rather than minting another one.
            add(
                KtorNetworkFetcherFactory(
                    RemoteArtworkCache.httpClient,
                    ConcurrentRequestStrategy.UNCOORDINATED,
                ),
            )
        }
        .build()

internal data class ArtworkImageCandidate(
    val sourceUrl: String,
    val fetchUrl: String,
)

private fun artworkImageCandidates(
    url: String?,
    maxDecodeDimension: Int,
    fallbackUrl: String? = null,
    artworkOrigins: ArtworkOriginSnapshot = ArtworkOriginHolder.snapshot.value,
    plexToken: String? = ArtworkAuthHolder.plexToken,
): List<ArtworkImageCandidate> {
    val primary = url?.takeIf { it.isNotBlank() }
    val fallback = fallbackUrl?.takeIf { it.isNotBlank() && it != primary }
    val origins = artworkOrigins.candidateOrigins()
    return listOfNotNull(primary, fallback)
        .flatMap { sourceUrl ->
            artworkOriginFetchCandidates(
                sourceUrl = sourceUrl,
                maxDecodeDimension = maxDecodeDimension,
                origins = origins,
                plexToken = plexToken,
            )
        }
        .distinctBy { it.fetchUrl }
}

/**
 * Bind Plex art onto ranked live bases. Try transcoded URLs across all ranked hosts first
 * (so a dead WAN hop fails over straight to the relay without retrying on the same dead host),
 * then fall back to the direct original thumb URL in case PMS `/photo/:/transcode` rejects
 * a sized `upscale=0` request (e.g. hero `1024px` requests for smaller source cover art).
 */
internal fun artworkOriginFetchCandidates(
    sourceUrl: String,
    maxDecodeDimension: Int,
    origins: List<String>,
    plexToken: String? = ArtworkAuthHolder.plexToken,
): List<ArtworkImageCandidate> {
    if (sourceUrl.isPlexMediaPathOrUrl()) {
        if (origins.isEmpty()) return emptyList()
        val token = plexToken?.takeIf { it.isNotBlank() } ?: return emptyList()
        val sized = origins.map { origin ->
            ArtworkImageCandidate(
                sourceUrl,
                bindPlexCoverArt(sourceUrl, origin, token, maxDecodeDimension),
            )
        }
        val directFallback = origins.map { origin ->
            ArtworkImageCandidate(
                sourceUrl,
                bindPlexCoverArt(sourceUrl, origin, token, size = null),
            )
        }
        return (sized + directFallback).distinctBy { it.fetchUrl }
    }
    if (!sourceUrl.isRemoteArtworkUrl()) {
        return listOf(ArtworkImageCandidate(sourceUrl, sourceUrl))
    }
    val fetchUrls = remoteArtworkRequestUrls(sourceUrl, maxDecodeDimension)
    return fetchUrls.map { ArtworkImageCandidate(sourceUrl, it) }
}

/** Test helper: single live base. */
internal fun artworkOriginFetchCandidates(
    sourceUrl: String,
    maxDecodeDimension: Int,
    liveOrigin: String?,
    plexToken: String? = ArtworkAuthHolder.plexToken,
): List<ArtworkImageCandidate> =
    artworkOriginFetchCandidates(
        sourceUrl = sourceUrl,
        maxDecodeDimension = maxDecodeDimension,
        origins = listOfNotNull(liveOrigin?.trimEnd('/')?.takeIf { it.isNotBlank() }),
        plexToken = plexToken,
    )

private const val PlexArtworkClientIdentifier = "phoebe-compose-multiplatform"

private fun ImageRequest.Builder.applyArtworkHeaders(fetchUrl: String): ImageRequest.Builder {
    val networkHeaders = NetworkHeaders.Builder().apply {
        set("Accept", "image/jpeg,image/png,image/webp,image/*,*/*")
        embyFamilyArtworkAuthHeaders(fetchUrl).forEach { (name, value) -> set(name, value) }
        plexArtworkAuthHeaders(fetchUrl).forEach { (name, value) -> set(name, value) }
    }.build()
    return httpHeaders(networkHeaders)
}

private fun plexArtworkAuthHeaders(fetchUrl: String): Map<String, String> {
    if (!fetchUrl.isPlexMediaPathOrUrl() && !fetchUrl.hasQueryParameter("X-Plex-Token")) {
        return emptyMap()
    }
    val token = fetchUrl.substringAfter('?', "").substringBefore('#')
        .split('&')
        .firstOrNull { it.substringBefore('=').equals("X-Plex-Token", ignoreCase = true) }
        ?.substringAfter('=', missingDelimiterValue = "")
        ?.takeIf { it.isNotBlank() }
        ?: ArtworkAuthHolder.plexToken
    if (token.isNullOrBlank()) return emptyMap()
    return mapOf(
        "X-Plex-Token" to token,
        "X-Plex-Client-Identifier" to PlexArtworkClientIdentifier,
        "X-Plex-Product" to "Phoebe",
    )
}

private fun artworkSurfaceModifier(modifier: Modifier, shape: Shape, elevated: Boolean): Modifier =
    when {
        !elevated || prefersReducedArtworkEffects() -> modifier.clip(shape)
        else -> modifier
            .shadow(18.dp, shape, ambientColor = Color.Black.copy(alpha = 0.38f))
            .clip(shape)
    }

@Composable
fun TrackArtworkImage(
    track: Track,
    modifier: Modifier = Modifier,
    radius: Dp = 10.dp,
    shape: Shape = RoundedCornerShape(radius),
    elevated: Boolean = true,
    maxDecodeDimension: Int = ListArtworkMaxDecodeDimension,
    alignment: Alignment = Alignment.Center,
    contentScale: ContentScale = ContentScale.Crop,
    pendingResolution: Boolean = false,
) {
    ArtworkImage(
        seed = track.album,
        thumbUrl = track.localArtworkUri,
        modifier = modifier,
        radius = radius,
        shape = shape,
        elevated = elevated,
        maxDecodeDimension = maxDecodeDimension,
        fallbackThumbUrl = track.thumbUrl,
        alignment = alignment,
        contentScale = contentScale,
        pendingResolution = pendingResolution,
    )
}

@Composable
fun rememberRemoteImage(
    url: String?,
    maxDecodeDimension: Int = ListArtworkMaxDecodeDimension,
    fallbackUrl: String? = null,
): ImageBitmap? = rememberRemoteImageState(url, maxDecodeDimension, fallbackUrl).image

internal sealed interface RemoteImageLoadState {
    val image: ImageBitmap?

    data object Loading : RemoteImageLoadState {
        override val image: ImageBitmap? = null
    }

    data object Unavailable : RemoteImageLoadState {
        override val image: ImageBitmap? = null
    }

    data class Preview(override val image: ImageBitmap) : RemoteImageLoadState
    data class Ready(override val image: ImageBitmap) : RemoteImageLoadState
}

internal enum class RemoteArtworkVisualState {
    Image,
    Loading,
    Missing,
}

/**
 * A newly remembered Coil painter starts [AsyncImagePainter.State.Empty] with nothing to draw.
 * Keep previously displayed content through request-key changes, but do not classify a fresh
 * empty painter as an image or the placeholder disappears for a frame before loading begins.
 */
internal fun resolveCoilArtworkVisualState(
    painterState: AsyncImagePainter.State,
    hasCandidate: Boolean,
    exhaustedCandidates: Boolean,
    hasRetainedPainter: Boolean = false,
    retainFallbackWhileLoading: Boolean = false,
    waitingForLiveOrigin: Boolean = false,
): RemoteArtworkVisualState {
    if (painterState.painter != null || hasRetainedPainter) return RemoteArtworkVisualState.Image
    if (waitingForLiveOrigin || retainFallbackWhileLoading) return RemoteArtworkVisualState.Loading
    if (!hasCandidate) return RemoteArtworkVisualState.Missing
    return when (painterState) {
        is AsyncImagePainter.State.Success -> RemoteArtworkVisualState.Image
        is AsyncImagePainter.State.Error ->
            if (exhaustedCandidates) RemoteArtworkVisualState.Missing else RemoteArtworkVisualState.Loading
        is AsyncImagePainter.State.Empty,
        is AsyncImagePainter.State.Loading,
        -> RemoteArtworkVisualState.Loading
    }
}

@Composable
private fun rememberRemoteImageState(
    url: String?,
    maxDecodeDimension: Int = ListArtworkMaxDecodeDimension,
    fallbackUrl: String? = null,
): RemoteImageLoadState {
    val primary = url?.takeIf { it.isNotBlank() }
    val fallbackSource = fallbackUrl?.takeIf { it.isNotBlank() }
    val target = primary ?: fallbackSource ?: return RemoteImageLoadState.Unavailable
    val fallback = fallbackSource?.takeIf { it != target }
    val retryEpoch = RemoteArtworkCache.retryEpoch
    return produceState(
        initialValue = cachedStateForDisplay(target, maxDecodeDimension, fallback),
        target,
        fallback,
        maxDecodeDimension,
        retryEpoch,
    ) {
        value = cachedStateForDisplay(target, maxDecodeDimension, fallback)
        while (true) {
            RemoteArtworkCache.cachedRequested(target, maxDecodeDimension, fallback)?.let {
                value = RemoteImageLoadState.Ready(it)
                return@produceState
            }

            var loadedTarget = false
            val requestedDimension = maxDecodeDimension.normalizedArtworkDecodeDimension()
            for (dim in remoteArtworkFetchDecodeDimensions(maxDecodeDimension)) {
                val image = if (dim == requestedDimension) {
                    RemoteArtworkCache.awaitLoadWithFallback(target, fallback, dim)
                } else {
                    withTimeoutOrNull(RemoteArtworkPreviewLoadGraceMs) {
                        RemoteArtworkCache.awaitLoadWithFallback(target, fallback, dim)
                    }
                }
                image?.let {
                    if (dim == requestedDimension) {
                        value = RemoteImageLoadState.Ready(image)
                        loadedTarget = true
                    } else {
                        value = RemoteImageLoadState.Preview(image)
                    }
                }
                if (loadedTarget) break
                RemoteArtworkCache.cachedRequested(target, maxDecodeDimension, fallback)?.let {
                    value = RemoteImageLoadState.Ready(it)
                    loadedTarget = true
                    break
                }
            }

            if (loadedTarget) {
                return@produceState
            }

            val current = cachedStateForDisplay(target, maxDecodeDimension, fallback)
            value = if (current is RemoteImageLoadState.Preview) current else RemoteImageLoadState.Unavailable
            delay(RemoteArtworkRetryDelayMs)
        }
    }.value
}

internal fun cachedStateForDisplay(url: String, maxDecodeDimension: Int, fallbackUrl: String? = null): RemoteImageLoadState {
    RemoteArtworkCache.cachedRequested(url, maxDecodeDimension, fallbackUrl)?.let {
        return RemoteImageLoadState.Ready(it)
    }
    progressivePreviewDecodeDimensions(maxDecodeDimension).asReversed().forEach { previewDimension ->
        RemoteArtworkCache.cachedRequested(url, previewDimension, fallbackUrl)?.let {
            return RemoteImageLoadState.Preview(it)
        }
    }
    return RemoteImageLoadState.Loading
}

internal fun progressivePreviewDecodeDimensions(maxDecodeDimension: Int): List<Int> {
    val requested = maxDecodeDimension.takeIf { it > 0 } ?: Int.MAX_VALUE
    if (requested <= ThumbnailArtworkMaxDecodeDimension) return emptyList()
    return listOf(ThumbnailArtworkMaxDecodeDimension, ListArtworkMaxDecodeDimension)
        .filter { it < requested }
        .distinct()
}

internal fun remoteArtworkFetchDecodeDimensions(maxDecodeDimension: Int): List<Int> {
    val requested = maxDecodeDimension.normalizedArtworkDecodeDimension()
    val preview = when {
        requested <= ListArtworkMaxDecodeDimension -> null
        requested <= GridArtworkMaxDecodeDimension -> ThumbnailArtworkMaxDecodeDimension
        else -> ListArtworkMaxDecodeDimension
    }
    return (listOfNotNull(preview?.takeIf { it < requested }) + requested).distinct()
}

data class ArtworkCacheStats(
    val imageCount: Int,
    val estimatedBytes: Long,
    val inFlightCount: Int,
)

object RemoteArtworkCache {
    private const val DefaultMaxEntries = 300
    private const val FailedLoadRetryMs = 60L * 1000L
    private const val RemoteArtworkLoadTimeoutMs = 12_000L
    private const val RemoteArtworkAlternateFetchGraceMs = 700L
    private const val FallbackArtworkGraceMs = 350L
    private const val DefaultLoadPermits = 8
    private const val DownloadModeMaxEntries = 32
    private const val DownloadModeMaxEstimatedBytes = 4L * 1024L * 1024L
    private const val PlaybackModeMaxEntries = 4
    private const val PlaybackModeMaxEstimatedBytes = 1L * 1024L * 1024L

    private data class CacheKey(
        val url: String,
        val maxDecodeDimension: Int,
    )

    private class InFlightLoad(
        var waiters: Int,
    ) {
        lateinit var deferred: Deferred<ImageBitmap?>
    }

    private val images = mutableMapOf<CacheKey, ImageBitmap>()
    private val cacheLock = ArtworkCacheLock()

    internal val httpClient: HttpClient by lazy {
        createPlatformMediaHttpClient()
    }
    private val storage: PlatformStorage by lazy { PlatformStorage() }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val platformLoadPermits = remoteArtworkLoadParallelism().coerceIn(1, DefaultLoadPermits)
    private var gate = Semaphore(permits = platformLoadPermits)
    private val inFlight = mutableMapOf<CacheKey, InFlightLoad>()
    private val estimatedBytesByKey = mutableMapOf<CacheKey, Long>()
    private val accessOrder = LinkedHashMap<CacheKey, Unit>()
    private val recentFailures = mutableMapOf<CacheKey, Long>()
    private val platformMaxEstimatedBytes = remoteArtworkCacheMaxEstimatedBytes().coerceAtLeast(4L * 1024L * 1024L)
    private var maxEntries = DefaultMaxEntries
    private var maxEstimatedBytes = platformMaxEstimatedBytes
    private var estimatedBytes = 0L
    internal var loadArtworkForTest: (suspend (url: String, maxDecodeDimension: Int) -> ImageBitmap?)? = null
    internal var fetchRemoteArtworkBytesForTest: (suspend (sourceUrl: String, fetchUrl: String) -> ByteArray?)? = null
    internal var decodeImageBitmapForTest: ((bytes: ByteArray, maxDecodeDimension: Int) -> ImageBitmap?)? = null
    internal var retryEpoch by mutableLongStateOf(0L)
        private set

    fun cached(url: String, maxDecodeDimension: Int = ListArtworkMaxDecodeDimension): ImageBitmap? =
        withCacheLock {
            val key = CacheKey(url, maxDecodeDimension.normalizedDecodeDimension())
            cachedLocked(key)
        }

    fun cachedRequested(url: String, maxDecodeDimension: Int, fallbackUrl: String? = null): ImageBitmap? =
        withCacheLock { cachedRequestedLocked(url, maxDecodeDimension, fallbackUrl) }

    fun cachedForDisplay(url: String, maxDecodeDimension: Int, fallbackUrl: String? = null): ImageBitmap? =
        withCacheLock {
            cachedRequestedLocked(url, maxDecodeDimension, fallbackUrl)
                ?: progressivePreviewDecodeDimensions(maxDecodeDimension).firstNotNullOfOrNull { previewDimension ->
                    cachedRequestedLocked(url, previewDimension, fallbackUrl)
                }
        }

    fun configureDownloadMemoryMode(enabled: Boolean) {
        withCacheLock {
            if (enabled) {
                maxEntries = DownloadModeMaxEntries
                maxEstimatedBytes = minOf(platformMaxEstimatedBytes, DownloadModeMaxEstimatedBytes)
            } else {
                maxEntries = DefaultMaxEntries
                maxEstimatedBytes = platformMaxEstimatedBytes
            }
            trimToLimitsLocked()
        }
    }

    fun configurePlaybackMemoryMode(enabled: Boolean) {
        withCacheLock {
            if (enabled) {
                maxEntries = PlaybackModeMaxEntries
                maxEstimatedBytes = minOf(platformMaxEstimatedBytes, PlaybackModeMaxEstimatedBytes)
            } else {
                maxEntries = DefaultMaxEntries
                maxEstimatedBytes = platformMaxEstimatedBytes
            }
            trimToLimitsLocked()
        }
    }

    /** Drop least-recent artwork when the process is under memory pressure. */
    fun trimForMemoryPressure(aggressive: Boolean) {
        withCacheLock {
            val targetEntries = if (aggressive) {
                max(8, maxEntries / 4)
            } else {
                max(16, maxEntries / 2)
            }
            val targetBytes = if (aggressive) {
                max(1L * 1024L * 1024L, maxEstimatedBytes / 4)
            } else {
                max(2L * 1024L * 1024L, maxEstimatedBytes / 2)
            }
            trimToTargetsLocked(
                targetEntries = targetEntries,
                targetBytes = minOf(platformMaxEstimatedBytes, targetBytes),
            )
        }
    }

    /** Evict all decoded artwork when the runtime reports critical heap pressure. */
    fun clearUnderMemoryPressure() {
        withCacheLock {
            images.clear()
            estimatedBytesByKey.clear()
            accessOrder.clear()
            recentFailures.clear()
            estimatedBytes = 0L
            inFlight.values.forEach { it.deferred.cancel() }
            inFlight.clear()
        }
    }

    fun retryFailedLoadsNow() {
        withCacheLock {
            recentFailures.clear()
        }
        retryEpoch += 1
    }

    suspend fun awaitLoad(url: String, maxDecodeDimension: Int = ListArtworkMaxDecodeDimension): ImageBitmap? {
        val key = CacheKey(url, maxDecodeDimension.normalizedDecodeDimension())
        withCacheLock { cachedLocked(key) }?.let { return it }
        if (!withCacheLock { shouldRetryFailedLoadLocked(key) }) return null

        val load = withCacheLock {
            cachedLocked(key)?.let { return it }
            if (!shouldRetryFailedLoadLocked(key)) return null
            inFlight[key]?.also { it.waiters += 1 }
                ?: InFlightLoad(waiters = 1).also { load ->
                    load.deferred = scope.async(start = CoroutineStart.LAZY) {
                        try {
                            fetchAndDecode(key)
                        } finally {
                            withCacheLock {
                                if (inFlight[key] === load) {
                                    inFlight.remove(key)
                                }
                            }
                        }
                    }
                    inFlight[key] = load
                    load.deferred.start()
                }
        }
        return try {
            load.deferred.await()
        } finally {
            releaseWaiter(key, load)
        }
    }

    suspend fun awaitLoadWithFallback(
        url: String,
        fallbackUrl: String?,
        maxDecodeDimension: Int = ListArtworkMaxDecodeDimension,
    ): ImageBitmap? {
        cachedRequested(url, maxDecodeDimension, fallbackUrl)?.let { return it }
        if (fallbackUrl == null || fallbackUrl == url) {
            return awaitLoad(url, maxDecodeDimension)
        }

        withTimeoutOrNull(FallbackArtworkGraceMs) {
            awaitLoad(url, maxDecodeDimension)
        }?.let { return it }

        awaitLoad(fallbackUrl, maxDecodeDimension)?.let { return it }
        cachedRequested(url, maxDecodeDimension, fallbackUrl)?.let { return it }
        return awaitLoad(url, maxDecodeDimension)
    }

    internal fun hasRecentFailure(url: String, maxDecodeDimension: Int = ListArtworkMaxDecodeDimension): Boolean {
        val key = CacheKey(url, maxDecodeDimension.normalizedDecodeDimension())
        return withCacheLock { !shouldRetryFailedLoadLocked(key) }
    }

    private suspend fun fetchAndDecode(key: CacheKey): ImageBitmap? {
        withCacheLock { cachedLocked(key) }?.let { return it }
        return gate.withPermit {
            withCacheLock { cachedLocked(key) }?.let { return@withPermit it }
            val url = key.url
            val remote = url.startsWith("http://") || url.startsWith("https://")
            val testLoader = loadArtworkForTest
            val decoded = if (testLoader != null) {
                testLoader(url, key.maxDecodeDimension)
            } else {
                try {
                    if (remote) {
                        loadRemoteArtwork(url, key.maxDecodeDimension)
                    } else {
                        storage.readUriBytes(url)?.let { bytes ->
                            yield()
                            decodeArtworkBytes(bytes, key.maxDecodeDimension)
                        }
                    }
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Throwable) {
                    null
                }
            }
            if (decoded != null) {
                withCacheLock { putLocked(key, decoded) }
                decoded
            } else {
                withCacheLock { recentFailures[key] = currentTimeMs() }
                null
            }
        }
    }

    private suspend fun loadRemoteArtwork(url: String, maxDecodeDimension: Int): ImageBitmap? {
        val fetchUrls = remoteArtworkRequestUrls(url, maxDecodeDimension)
        decodeDiskCachedArtwork(fetchUrls, maxDecodeDimension)?.let { return it }
        decodeLegacyCachedArtwork(url, maxDecodeDimension)?.let { return it }
        return withTimeoutOrNull(RemoteArtworkLoadTimeoutMs) {
            fetchAndDecodeRemoteArtwork(url, fetchUrls, maxDecodeDimension)
        } ?: decodeLegacyCachedArtwork(url, maxDecodeDimension)
    }

    private suspend fun fetchAndDecodeRemoteArtwork(
        url: String,
        fetchUrls: List<String>,
        maxDecodeDimension: Int,
    ): ImageBitmap? {
        if (fetchUrls.size == 1) {
            return fetchDecodeAndPersistRemoteArtwork(url, fetchUrls.first(), maxDecodeDimension)
        }
        val primary = fetchUrls.first()
        fetchRemoteArtworkBytesWithGrace(url, primary)?.let { bytes ->
            return decodeAndPersistRemoteArtwork(primary, bytes, maxDecodeDimension)
        }
        fetchUrls.drop(1).firstNotNullOfOrNull { fetchUrl ->
            fetchDecodeAndPersistRemoteArtwork(url, fetchUrl, maxDecodeDimension)
        }?.let { return it }
        return fetchDecodeAndPersistRemoteArtwork(url, primary, maxDecodeDimension)
    }

    private suspend fun fetchRemoteArtworkBytesWithGrace(sourceUrl: String, fetchUrl: String): ByteArray? =
        withTimeoutOrNull(RemoteArtworkAlternateFetchGraceMs) {
            fetchRemoteArtworkBytes(sourceUrl, fetchUrl)
        }

    private suspend fun fetchDecodeAndPersistRemoteArtwork(
        sourceUrl: String,
        fetchUrl: String,
        maxDecodeDimension: Int,
    ): ImageBitmap? =
        fetchRemoteArtworkBytes(sourceUrl, fetchUrl)?.let { bytes ->
            decodeAndPersistRemoteArtwork(fetchUrl, bytes, maxDecodeDimension)
        }

    private suspend fun decodeAndPersistRemoteArtwork(
        fetchUrl: String,
        bytes: ByteArray,
        maxDecodeDimension: Int,
    ): ImageBitmap? {
        yield()
        return decodeArtworkBytes(bytes, maxDecodeDimension)?.also {
            runCatching { ArtworkDiskCache.write(fetchUrl, bytes) }
        }
    }

    private suspend fun decodeDiskCachedArtwork(fetchUrls: List<String>, maxDecodeDimension: Int): ImageBitmap? =
        fetchUrls.firstNotNullOfOrNull { fetchUrl ->
            try {
                ArtworkDiskCache.read(fetchUrl)?.let { bytes ->
                    yield()
                    decodeArtworkBytes(bytes, maxDecodeDimension)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Throwable) {
                null
            }
        }

    private suspend fun decodeLegacyCachedArtwork(url: String, maxDecodeDimension: Int): ImageBitmap? =
        try {
            storage.readBytes(cachedArtworkPathForUrl(url))?.let { bytes ->
                yield()
                decodeArtworkBytes(bytes, maxDecodeDimension)
            }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Throwable) {
            null
        }

    private suspend fun fetchRemoteArtworkBytes(sourceUrl: String, fetchUrl: String): ByteArray? =
        fetchRemoteArtworkBytesForTest?.invoke(sourceUrl, fetchUrl)
            ?: fetchRemoteArtworkBytesFromNetwork(sourceUrl, fetchUrl)

    private suspend fun fetchRemoteArtworkBytesFromNetwork(sourceUrl: String, fetchUrl: String): ByteArray? =
        try {
            val response = httpClient.get(fetchUrl) {
                applyEmbyFamilyArtworkAuth(sourceUrl)
            }
            if (!response.status.isSuccess()) return null
            val bytes = response.body<ByteArray>()
            bytes.takeIf { it.isNotEmpty() }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Throwable) {
            null
        }

    private fun decodeArtworkBytes(bytes: ByteArray, maxDecodeDimension: Int): ImageBitmap? =
        decodeImageBitmapForTest?.invoke(bytes, maxDecodeDimension)
            ?: decodeImageBitmap(bytes, maxDecodeDimension)

    private fun cachedLocked(key: CacheKey): ImageBitmap? {
        val image = images[key] ?: return null
        touchLocked(key)
        return image
    }

    private fun putLocked(key: CacheKey, image: ImageBitmap) {
        val newBytes = image.estimatedBytes()
        estimatedBytes -= estimatedBytesByKey[key] ?: 0L
        images[key] = image
        estimatedBytesByKey[key] = newBytes
        estimatedBytes += newBytes
        clearFailuresForUrlLocked(key.url)
        touchLocked(key)
        trimToLimitsLocked()
    }

    private fun cachedRequestedLocked(url: String, maxDecodeDimension: Int, fallbackUrl: String? = null): ImageBitmap? =
        cachedLocked(CacheKey(url, maxDecodeDimension.normalizedDecodeDimension()))
            ?: fallbackUrl?.let { cachedLocked(CacheKey(it, maxDecodeDimension.normalizedDecodeDimension())) }
            ?: cachedListArtworkFromAnyDimensionLocked(url, maxDecodeDimension)
            ?: fallbackUrl?.let { cachedListArtworkFromAnyDimensionLocked(it, maxDecodeDimension) }

    private fun cachedListArtworkFromAnyDimensionLocked(url: String, maxDecodeDimension: Int): ImageBitmap? {
        val requested = maxDecodeDimension.normalizedDecodeDimension()
        if (requested > ListArtworkMaxDecodeDimension) return null
        val candidate = images.keys
            .asSequence()
            .filter { it.url == url }
            .sortedWith(
                compareBy<CacheKey> { if (it.maxDecodeDimension >= requested) 0 else 1 }
                    .thenBy { kotlin.math.abs(it.maxDecodeDimension - requested) },
            )
            .firstOrNull()
            ?: return null
        return cachedLocked(candidate)
    }

    private fun clearFailuresForUrlLocked(url: String) {
        recentFailures.keys.removeAll { it.url == url }
    }

    private fun touchLocked(key: CacheKey) {
        accessOrder.remove(key)
        accessOrder[key] = Unit
    }

    private fun trimToLimitsLocked() {
        trimToTargetsLocked(maxEntries, maxEstimatedBytes)
    }

    private fun trimToTargetsLocked(targetEntries: Int, targetBytes: Long) {
        while (images.size > targetEntries || estimatedBytes > targetBytes) {
            val eldest = accessOrder.keys.firstOrNull() ?: return
            accessOrder.remove(eldest)
            images.remove(eldest)
            estimatedBytes -= estimatedBytesByKey.remove(eldest) ?: 0L
            recentFailures.remove(eldest)
        }
    }

    private fun shouldRetryFailedLoadLocked(key: CacheKey): Boolean {
        val failedAt = recentFailures[key] ?: return true
        val retry = currentTimeMs() - failedAt >= FailedLoadRetryMs
        if (retry) recentFailures.remove(key)
        return retry
    }

    private fun releaseWaiter(key: CacheKey, load: InFlightLoad) {
        withCacheLock {
            val current = inFlight[key] ?: return
            if (current !== load) return
            current.waiters -= 1
            if (current.waiters <= 0 && !current.deferred.isCompleted) {
                inFlight.remove(key)
                current.deferred.cancel()
            }
        }
    }

    private inline fun <T> withCacheLock(block: () -> T): T = cacheLock.withCacheLock(block)

    fun stats(): ArtworkCacheStats =
        withCacheLock {
            ArtworkCacheStats(
                imageCount = images.size,
                estimatedBytes = estimatedBytes,
                inFlightCount = inFlight.size,
            )
        }

    internal fun putForTest(url: String, maxDecodeDimension: Int, image: ImageBitmap) {
        withCacheLock {
            putLocked(CacheKey(url, maxDecodeDimension.normalizedDecodeDimension()), image)
        }
    }

    internal fun clearForTest() {
        withCacheLock {
            images.clear()
            estimatedBytesByKey.clear()
            accessOrder.clear()
            recentFailures.clear()
            estimatedBytes = 0L
            maxEntries = DefaultMaxEntries
            maxEstimatedBytes = platformMaxEstimatedBytes
            loadArtworkForTest = null
            fetchRemoteArtworkBytesForTest = null
            decodeImageBitmapForTest = null
            gate = Semaphore(permits = platformLoadPermits)
            inFlight.clear()
        }
        ArtworkDiskCache.resetBackendForTest()
        retryEpoch = 0L
    }

    internal fun markFailedForTest(url: String, maxDecodeDimension: Int = ListArtworkMaxDecodeDimension) {
        withCacheLock {
            recentFailures[CacheKey(url, maxDecodeDimension.normalizedDecodeDimension())] = currentTimeMs()
        }
    }

    internal fun configureLimitsForTest(maxEntries: Int = DefaultMaxEntries, maxEstimatedBytes: Long = platformMaxEstimatedBytes) {
        withCacheLock {
            this.maxEntries = max(1, maxEntries)
            this.maxEstimatedBytes = max(1L, maxEstimatedBytes)
            trimToLimitsLocked()
        }
    }

    private fun Int.normalizedDecodeDimension(): Int =
        normalizedArtworkDecodeDimension()

    private fun ImageBitmap.estimatedBytes(): Long =
        width.toLong() * height.toLong() * bytesPerPixel()

    private fun ImageBitmap.bytesPerPixel(): Long =
        when (config) {
            ImageBitmapConfig.Alpha8 -> 1L
            ImageBitmapConfig.Rgb565 -> 2L
            ImageBitmapConfig.F16 -> 8L
            else -> 4L
        }
}

private fun Int.normalizedArtworkDecodeDimension(): Int =
    takeIf { it > 0 } ?: Int.MAX_VALUE

private fun String.isRemoteArtworkUrl(): Boolean =
    startsWith("http://") || startsWith("https://")

/** Ask remote servers for a smaller JPEG when the URL supports sizing query params. */
internal fun remoteArtworkRequestUrls(url: String, maxDecodeDimension: Int): List<String> {
    val sized = url.withRequestImageSize(maxDecodeDimension)
    return if (sized == url) listOf(url) else listOf(sized, url)
}

private fun String.withRequestImageSize(maxDecodeDimension: Int): String {
    if (!startsWith("http://") && !startsWith("https://")) return this
    val pixels = maxDecodeDimension.coerceIn(64, HeroArtworkMaxDecodeDimension)
    return when {
        contains("maxWidth=", ignoreCase = true) || contains("maxHeight=", ignoreCase = true) -> this
        contains("width=", ignoreCase = true) || contains("height=", ignoreCase = true) -> this
        isEmbyFamilyArtworkUrl() -> appendQueryParameters(
            "maxWidth" to pixels.toString(),
            "maxHeight" to pixels.toString(),
        )
        isSubsonicCoverArtUrl() || isMusicAssistantImageProxyUrl() -> withQueryParameter("size", pixels.toString())
        isPlexArtworkUrl() -> asPlexTranscodeUrl(pixels)
        else -> this
    }
}

private fun String.asPlexTranscodeUrl(pixels: Int): String {
    val parsed = runCatching { Url(this) }.getOrNull() ?: return this
    if (parsed.host.isBlank()) return this
    val path = plexAssetPath(this)?.substringBefore('?') ?: return this
    if (path.length <= 1 || path == "/photo/:/transcode") return this
    val token = parsed.parameters.entries()
        .firstOrNull { it.key.equals("X-Plex-Token", ignoreCase = true) }
        ?.value
        ?.firstOrNull()
        ?.takeIf { it.isNotBlank() }
        ?: return this
    return bindPlexCoverArt(
        pathOrUrl = this,
        liveBase = parsed.protocolWithAuthority,
        token = token,
        size = pixels,
    )
}

private fun String.isPlexArtworkUrl(): Boolean =
    hasQueryParameter("X-Plex-Token")

internal fun String.isSubsonicCoverArtUrl(): Boolean =
    contains("/rest/getCoverArt", ignoreCase = true) || contains("getCoverArt.view", ignoreCase = true)

internal fun String.isMusicAssistantImageProxyUrl(): Boolean =
    contains("/imageproxy", ignoreCase = true)

private fun String.hasQueryParameter(name: String): Boolean {
    val query = substringAfter('?', "").substringBefore('#')
    if (query.isBlank()) return false
    return query.split('&').any { parameter ->
        parameter.substringBefore('=').equals(name, ignoreCase = true)
    }
}

private fun String.withQueryParameter(name: String, value: String): String {
    val fragmentStart = indexOf('#')
    val beforeFragment = if (fragmentStart >= 0) substring(0, fragmentStart) else this
    val fragment = if (fragmentStart >= 0) substring(fragmentStart) else ""
    val queryStart = beforeFragment.indexOf('?')
    if (queryStart < 0) return appendQueryParameters(name to value)

    val base = beforeFragment.substring(0, queryStart)
    val query = beforeFragment.substring(queryStart + 1)
    var replaced = false
    val updatedQuery = query
        .split('&')
        .joinToString("&") { parameter ->
            val key = parameter.substringBefore('=')
            if (key.equals(name, ignoreCase = true)) {
                replaced = true
                "$key=$value"
            } else {
                parameter
            }
        }
    return if (replaced) {
        "$base?$updatedQuery$fragment"
    } else {
        appendQueryParameters(name to value)
    }
}

private fun String.appendQueryParameters(vararg parameters: Pair<String, String>): String {
    val fragmentStart = indexOf('#')
    val beforeFragment = if (fragmentStart >= 0) substring(0, fragmentStart) else this
    val fragment = if (fragmentStart >= 0) substring(fragmentStart) else ""
    val separator = when {
        beforeFragment.endsWith('?') || beforeFragment.endsWith('&') -> ""
        beforeFragment.contains('?') -> "&"
        else -> "?"
    }
    return buildString {
        append(beforeFragment)
        append(separator)
        append(parameters.joinToString("&") { (name, value) -> "$name=$value" })
        append(fragment)
    }
}

@Composable
fun AlbumArtwork(
    seed: String,
    modifier: Modifier = Modifier,
    radius: Dp = 10.dp,
    shape: Shape = RoundedCornerShape(radius),
    elevated: Boolean = true,
) {
    if (!elevated || prefersReducedArtworkEffects()) {
        Box(
            modifier
                .clip(shape)
                .background(ArtworkBrush(seed)),
        )
        return
    }
    Box(
        modifier
            .shadow(18.dp, shape, ambientColor = Color.Black.copy(alpha = 0.38f))
            .clip(shape)
            .background(ArtworkBrush(seed)),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(Brush.verticalGradient(listOf(Color(0xFF17345E), Color(0xFF7F5C91), Color(0xFF162033))), alpha = 0.94f)
            drawCircle(Color.White.copy(alpha = 0.08f), radius = size.minDimension * 0.52f, center = Offset(size.width * 0.58f, size.height * 0.34f))
            drawRect(Color(0x33200630), topLeft = Offset(0f, size.height * 0.58f), size = Size(size.width, size.height * 0.42f))
            drawLine(
                color = Color.White.copy(alpha = 0.18f),
                start = Offset(0f, size.height * 0.61f),
                end = Offset(size.width, size.height * 0.61f),
                strokeWidth = 1.dp.toPx(),
            )
            repeat(28) { star ->
                val x = ((star * 47) % 100) / 100f * size.width
                val y = ((star * 29) % 48) / 100f * size.height
                drawCircle(Color.White.copy(alpha = 0.35f), radius = 0.8.dp.toPx(), center = Offset(x, y))
            }
            val figureX = size.width * 0.5f
            val groundY = size.height * 0.69f
            drawCircle(Color(0xFF050710), radius = size.width * 0.018f, center = Offset(figureX, groundY - size.height * 0.12f))
            drawRoundRect(
                color = Color(0xFF050710),
                topLeft = Offset(figureX - size.width * 0.018f, groundY - size.height * 0.105f),
                size = Size(size.width * 0.036f, size.height * 0.13f),
            )
            val reflection = Path().apply {
                moveTo(figureX, groundY + size.height * 0.02f)
                lineTo(figureX - size.width * 0.025f, size.height * 0.84f)
                lineTo(figureX + size.width * 0.012f, size.height * 0.84f)
                close()
            }
            drawPath(reflection, Color.Black.copy(alpha = 0.26f))
            drawRect(
                Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.26f))),
                topLeft = Offset.Zero,
                size = size,
            )
        }
    }
}

private const val ArtworkLoadingSpinnerDelayMs = 180L

@Composable
private fun ArtworkLoadingSlot(
    modifier: Modifier = Modifier,
    radius: Dp = 10.dp,
    shape: Shape = RoundedCornerShape(radius),
    elevated: Boolean = true,
) {
    val borderTrackColor = Color.White.copy(alpha = 0.05f)
    val borderProgressColor = PhoebeUi.accentLight.copy(alpha = 0.86f)
    val slotModifier = when {
        !elevated || prefersReducedArtworkEffects() -> modifier.clip(shape)
        else -> modifier
            .shadow(18.dp, shape, ambientColor = Color.Black.copy(alpha = 0.24f))
            .clip(shape)
    }
    // Avoid spinning up an infinite animation + PathEffect on every row that decodes from
    // local disk cache in ~10-30ms while fast-scrolling; show the animated border only for
    // genuinely slow network loads.
    var showAnimatedBorder by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(ArtworkLoadingSpinnerDelayMs)
        showAnimatedBorder = true
    }
    Box(
        slotModifier
            .background(
                Brush.verticalGradient(
                    listOf(
                        PhoebeUi.panel.copy(alpha = 0.82f),
                        PhoebeUi.canvasBackground.copy(alpha = 0.72f),
                    ),
                ),
            )
            .border(BorderStroke(1.dp, PhoebeUi.border.copy(alpha = 0.42f)), shape),
    ) {
        if (showAnimatedBorder) {
            PhoebeLoadingBorder(
                modifier = Modifier.fillMaxSize(),
                radius = radius,
                trackColor = borderTrackColor,
                progressColor = borderProgressColor,
                label = "artwork-loading-border",
            )
        }
    }
}

/**
 * Rebuilding a sampled ~40-point polyline every frame (the previous implementation)
 * meant this tiny loading spinner cost a Kotlin-side path walk on every redraw of
 * every loading tile on screen. Building the round-rect [Path] once per size via
 * [drawWithCache] and animating a native dash phase instead pushes that work to
 * Skia, which is what it's for. Also frozen entirely when [LocalContinuousMotionEnabled]
 * is off (window unfocused/minimized) so background windows don't keep animating it.
 */
@Composable
fun PhoebeLoadingBorder(
    modifier: Modifier = Modifier,
    radius: Dp = 10.dp,
    trackColor: Color = Color.White.copy(alpha = 0.05f),
    progressColor: Color = PhoebeUi.accentLight.copy(alpha = 0.86f),
    strokeWidth: Dp = 2.dp,
    label: String = "loading-border",
) {
    // Keep the State (no `by`) so frame ticks invalidate draw only. Reading the
    // value in composition would recompose every frame and rebuild the cached path.
    val motionEnabled = LocalContinuousMotionEnabled.current
    val animatedProgress = if (motionEnabled) {
        rememberInfiniteTransition(label = label).animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1500, easing = LinearEasing),
            ),
            label = "$label-progress",
        )
    } else {
        null
    }
    Spacer(
        modifier.drawWithCache {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val pathWidth = (size.width - strokePx).coerceAtLeast(0f)
            val pathHeight = (size.height - strokePx).coerceAtLeast(0f)
            val cornerRadiusPx = radius.toPx().coerceIn(0f, minOf(pathWidth, pathHeight) / 2f)
            val path = Path().apply {
                addRoundRect(
                    RoundRect(
                        left = inset,
                        top = inset,
                        right = inset + pathWidth,
                        bottom = inset + pathHeight,
                        cornerRadius = CornerRadius(cornerRadiusPx, cornerRadiusPx),
                    ),
                )
            }
            val trackStroke = Stroke(width = strokePx)
            val perimeter = roundedRectPerimeter(pathWidth, pathHeight, cornerRadiusPx)
            val segmentLength = perimeter * 0.28f
            val gapLength = (perimeter - segmentLength).coerceAtLeast(0f)
            onDrawBehind {
                val progress = animatedProgress?.value ?: 0f
                drawPath(path, trackColor, style = trackStroke)
                if (perimeter > 0f) {
                    drawPath(
                        path = path,
                        color = progressColor,
                        style = Stroke(
                            width = strokePx,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                            pathEffect = PathEffect.dashPathEffect(
                                intervals = floatArrayOf(segmentLength, gapLength),
                                phase = progress * perimeter,
                            ),
                        ),
                    )
                }
            }
        },
    )
}

private fun roundedRectPerimeter(width: Float, height: Float, cornerRadius: Float): Float {
    val horizontal = (width - cornerRadius * 2f).coerceAtLeast(0f)
    val vertical = (height - cornerRadius * 2f).coerceAtLeast(0f)
    return (horizontal + vertical) * 2f + (PI.toFloat() * cornerRadius * 2f)
}


fun ArtworkBrush(seed: String): Brush {
    val hash = seed.fold(0) { acc, char -> acc * 31 + char.code }
    val palettes = listOf(
        listOf(Color(0xFF123969), Color(0xFFB97596), Color(0xFF061323)),
        listOf(Color(0xFF1B234F), Color(0xFFED704C), Color(0xFF111827)),
        listOf(Color(0xFF14395B), Color(0xFF5C8F55), Color(0xFF10151F)),
        listOf(Color(0xFF11243A), Color(0xFF9B4DFF), Color(0xFF0A0D14)),
    )
    return Brush.linearGradient(palettes[kotlin.math.abs(hash) % palettes.size])
}

fun formatDuration(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "$minutes:${seconds.toString().padStart(2, '0')}"
}
