package com.torbox.manager.ui.screens

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.util.Rational
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.foundation.layout.fillMaxHeight
import android.content.Context
import android.media.AudioManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.torbox.manager.data.ClipExporter
import com.torbox.manager.ui.AppLanguage
import com.torbox.manager.ui.GhostButton
import com.torbox.manager.ui.LocalAppLanguage
import com.torbox.manager.ui.theme.TorboxColors
import kotlinx.coroutines.delay

/**
 * In-app fullscreen player with auto-hiding controls like the reference
 * player: title bar disappears, double-tap seeks ±10s, PiP, aspect-ratio
 * modes, portrait/landscape toggle, lock, and a ⋮ menu (speed, repeat).
 */
@OptIn(ExperimentalMaterial3Api::class, UnstableApi::class)
@Composable
fun PlayerScreen(
    streamUrl: String,
    title: String,
    fileName: String = "",
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val arabic = LocalAppLanguage.current == AppLanguage.ARABIC
    var buffering by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var retryKey by remember { mutableIntStateOf(0) }
    var controlsVisible by remember { mutableStateOf(true) }
    var locked by remember { mutableStateOf(false) }
    var playing by remember { mutableStateOf(true) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var scrubbing by remember { mutableStateOf(false) }
    var scrubValue by remember { mutableFloatStateOf(0f) }
    var resizeMode by remember { mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }
    var portrait by remember { mutableStateOf(false) }
    var speed by remember { mutableFloatStateOf(1f) }
    var repeatOne by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var seekHint by remember { mutableStateOf<String?>(null) }
    var seekHintKey by remember { mutableIntStateOf(0) }
    var lastInteraction by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var dragSide by remember { mutableStateOf<Boolean?>(null) } // true=right volume, false=left brightness
    var dragStartValue by remember { mutableFloatStateOf(0f) }
    var dragTotal by remember { mutableFloatStateOf(0f) }
    var levelValue by remember { mutableStateOf<Float?>(null) }
    var levelIsVolume by remember { mutableStateOf(true) }
    var scrubStartMs by remember { mutableLongStateOf(0L) }
    var scrubTotalX by remember { mutableFloatStateOf(0f) }
    var scrubTargetMs by remember { mutableStateOf<Long?>(null) }
    var clipSheetOpen by remember { mutableStateOf(false) }
    var clipPanelOffsetX by remember { mutableFloatStateOf(0f) }
    var clipPanelOffsetY by remember { mutableFloatStateOf(0f) }
    var clipStartText by remember { mutableStateOf("") }
    var clipEndText by remember { mutableStateOf("") }
    var clipError by remember { mutableStateOf<String?>(null) }
    var exportingClip by remember { mutableStateOf(false) }
    var exportProgress by remember { mutableIntStateOf(0) }
    var exportResultMessage by remember { mutableStateOf<String?>(null) }
    val clipExporter = remember { ClipExporter(context) }

    fun poke() {
        lastInteraction = System.currentTimeMillis()
        if (!locked) controlsVisible = true
    }

    val player = remember(streamUrl, retryKey) {
        val renderersFactory = androidx.media3.exoplayer.DefaultRenderersFactory(context)
            .setExtensionRendererMode(
                androidx.media3.exoplayer.DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
            )
            .setEnableDecoderFallback(true)
        val httpFactory = androidx.media3.datasource.DefaultHttpDataSource.Factory()
            .setUserAgent("TorboxManager/1.8.3 (Android)")
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(20_000)
            .setReadTimeoutMs(30_000)
        val mediaSourceFactory =
            androidx.media3.exoplayer.source.DefaultMediaSourceFactory(context)
                .setDataSourceFactory(
                    androidx.media3.datasource.DefaultDataSource.Factory(context, httpFactory)
                )
        val loadControl = androidx.media3.exoplayer.DefaultLoadControl.Builder()
            .setBufferDurationsMs(30_000, 120_000, 2_500, 5_000)
            .build()
        val mime = when (fileName.substringAfterLast('.', "").lowercase()) {
            "mp4", "m4v" -> androidx.media3.common.MimeTypes.VIDEO_MP4
            "mkv" -> androidx.media3.common.MimeTypes.VIDEO_MATROSKA
            "webm" -> androidx.media3.common.MimeTypes.VIDEO_WEBM
            "mov" -> "video/quicktime"
            "ts" -> androidx.media3.common.MimeTypes.VIDEO_MP2T
            else -> null
        }
        val mediaItem = MediaItem.Builder()
            .setUri(streamUrl)
            .apply { if (mime != null && !streamUrl.contains(".m3u8")) setMimeType(mime) }
            .build()
        ExoPlayer.Builder(context, renderersFactory)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(loadControl)
            .build().apply {
                setMediaItem(mediaItem)
                playWhenReady = true
                prepare()
            }
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                buffering = state == Player.STATE_BUFFERING
            }
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                playing = isPlaying
            }
            override fun onPlayerError(e: PlaybackException) {
                buffering = false
                error = e.message ?: "Playback error"
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    DisposableEffect(clipExporter) {
        onDispose { clipExporter.cancel() }
    }

    LaunchedEffect(player) {
        while (true) {
            if (!scrubbing) positionMs = player.currentPosition.coerceAtLeast(0)
            val d = player.duration
            if (d > 0) durationMs = d
            delay(500)
        }
    }

    LaunchedEffect(lastInteraction, controlsVisible, playing, locked, menuOpen, clipSheetOpen, exportingClip) {
        if (controlsVisible && playing && !locked && !menuOpen && !clipSheetOpen && !exportingClip) {
            delay(3_000)
            if (System.currentTimeMillis() - lastInteraction >= 2_900) {
                controlsVisible = false
            }
        }
    }

    LaunchedEffect(seekHintKey) {
        if (seekHint != null) {
            delay(700)
            seekHint = null
        }
    }

    DisposableEffect(Unit) {
        val activity = context as? Activity
        val previousOrientation = activity?.requestedOrientation
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val controller = activity?.window?.let {
            WindowCompat.getInsetsController(it, it.decorView)
        }
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        controller?.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        onDispose {
            activity?.requestedOrientation =
                previousOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            activity?.window?.let { window ->
                val attrs = window.attributes
                attrs.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                window.attributes = attrs
            }
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    LaunchedEffect(portrait) {
        (context as? Activity)?.requestedOrientation =
            if (portrait) ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            else ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    }

    BackHandler {
        when {
            clipSheetOpen -> clipSheetOpen = false
            exportingClip -> Unit // use the dialog's cancel button
            exportResultMessage != null -> exportResultMessage = null
            else -> onBack()
        }
    }

    fun seekBy(deltaMs: Long) {
        val target = (player.currentPosition + deltaMs).coerceIn(0, durationMs.coerceAtLeast(0))
        player.seekTo(target)
        positionMs = target
        seekHint = if (deltaMs > 0) "+10" else "−10"
        seekHintKey++
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(locked) {
                detectTapGestures(
                    onTap = {
                        if (locked) {
                            controlsVisible = !controlsVisible
                            lastInteraction = System.currentTimeMillis()
                        } else if (controlsVisible) {
                            controlsVisible = false
                        } else poke()
                    },
                    onDoubleTap = { offset ->
                        if (!locked) {
                            if (offset.x < size.width / 2f) seekBy(-10_000)
                            else seekBy(10_000)
                            poke()
                        }
                    }
                )
            }
            .pointerInput(locked) {
                if (locked) return@pointerInput
                val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                detectVerticalDragGestures(
                    onDragStart = { offset ->
                        dragSide = offset.x > size.width / 2f
                        dragTotal = 0f
                        dragStartValue = if (dragSide == true) {
                            val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                            if (max > 0) audio.getStreamVolume(AudioManager.STREAM_MUSIC)
                                .toFloat() / max else 0f
                        } else {
                            val current = (context as? Activity)?.window?.attributes
                                ?.screenBrightness ?: -1f
                            if (current in 0f..1f) current else 0.5f
                        }
                    },
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        dragTotal += dragAmount
                        // Full-height swipe = full range; up increases.
                        val delta = -dragTotal / size.height.toFloat()
                        val value = (dragStartValue + delta).coerceIn(0f, 1f)
                        if (dragSide == true) {
                            val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                            audio.setStreamVolume(
                                AudioManager.STREAM_MUSIC,
                                (value * max).toInt().coerceIn(0, max),
                                0
                            )
                            levelIsVolume = true
                            levelValue = value
                        } else {
                            (context as? Activity)?.window?.let { window ->
                                val attrs = window.attributes
                                attrs.screenBrightness = value.coerceIn(0.01f, 1f)
                                window.attributes = attrs
                            }
                            levelIsVolume = false
                            levelValue = value
                        }
                    },
                    onDragEnd = { dragSide = null; levelValue = null },
                    onDragCancel = { dragSide = null; levelValue = null }
                )
            }
            .pointerInput(locked, durationMs) {
                if (locked || durationMs <= 0) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = {
                        scrubStartMs = player.currentPosition
                        scrubTotalX = 0f
                        scrubTargetMs = scrubStartMs
                        controlsVisible = true
                        lastInteraction = System.currentTimeMillis()
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        scrubTotalX += dragAmount
                        // Full-width swipe scrubs 3 minutes.
                        val deltaMs = (scrubTotalX / size.width.toFloat() * 180_000f).toLong()
                        val target = (scrubStartMs + deltaMs).coerceIn(0, durationMs)
                        scrubTargetMs = target
                        scrubbing = true
                        scrubValue = target.toFloat() / durationMs
                        positionMs = target
                    },
                    onDragEnd = {
                        scrubTargetMs?.let { player.seekTo(it) }
                        scrubTargetMs = null
                        scrubbing = false
                        poke()
                    },
                    onDragCancel = {
                        scrubTargetMs = null
                        scrubbing = false
                    }
                )
            }
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    this.player = player
                    useController = false
                    setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            update = {
                it.player = player
                it.resizeMode = resizeMode
            },
            modifier = Modifier.fillMaxSize()
        )

        if (buffering && error == null) {
            CircularProgressIndicator(
                color = TorboxColors.Primary,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        // Elegant level bar on the dragged side: thin track, emerald fill,
        // volume/brightness icon inside. No emoji, no percentage.
        levelValue?.let { level ->
            Box(
                Modifier
                    .align(
                        if (levelIsVolume) AbsoluteAlignment.CenterRight
                        else AbsoluteAlignment.CenterLeft
                    )
                    .padding(horizontal = 14.dp)
                    .width(44.dp)
                    .height(220.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.45f))
            ) {
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .fillMaxHeight(level.coerceIn(0f, 1f))
                        .background(
                            Brush.verticalGradient(
                                listOf(TorboxColors.Primary, Color(0xFF087F5B))
                            )
                        )
                )
                Icon(
                    if (levelIsVolume) Icons.Filled.VolumeUp
                    else Icons.Filled.BrightnessHigh,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 12.dp)
                        .size(22.dp)
                )
            }
        }

        // Horizontal scrub: small time label just above the bottom bar,
        // moving smoothly with the bar position as the user drags.
        scrubTargetMs?.let { target ->
            // Physical left + absoluteOffset: the label travels with the
            // LTR progress bar, not mirrored by Arabic RTL.
            BoxWithConstraints(
                Modifier
                    .align(AbsoluteAlignment.BottomLeft)
                    .fillMaxWidth()
                    .padding(bottom = 92.dp)
            ) {
                val fraction = if (durationMs > 0)
                    target.toFloat() / durationMs else 0f
                val labelWidth = 92.dp
                val x = (maxWidth - labelWidth - 32.dp) * fraction + 16.dp
                Box(
                    Modifier
                        .align(AbsoluteAlignment.TopLeft)
                        .absoluteOffset(x = x)
                        .width(labelWidth)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black.copy(alpha = 0.6f))
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        formatTime(target),
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
        }


        seekHint?.let { hint ->
            Box(
                Modifier
                    .align(
                        when {
                            hint.contains("%") -> Alignment.Center
                            hint.startsWith("+") -> AbsoluteAlignment.CenterRight
                            else -> AbsoluteAlignment.CenterLeft
                        }
                    )
                    .padding(horizontal = 48.dp)
                    .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                    .padding(horizontal = 18.dp, vertical = 12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!hint.contains("%")) {
                        Icon(
                            if (hint.startsWith("+")) Icons.Filled.FastForward
                            else Icons.Filled.FastRewind,
                            contentDescription = null,
                            tint = Color.White
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(hint, color = Color.White, style = MaterialTheme.typography.titleMedium)
                }
            }
        }

        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(Modifier.fillMaxSize()) {
                if (!locked) {
                    Row(
                        Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent)
                                )
                            )
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = Color.White
                            )
                        }
                        Text(
                            title,
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { menuOpen = true; poke() }) {
                            Icon(
                                Icons.Filled.MoreVert,
                                contentDescription = "More",
                                tint = Color.White
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            if (player.isPlaying) player.pause() else player.play()
                            poke()
                        },
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(72.dp)
                            .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                    ) {
                        Icon(
                            if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (playing) "Pause" else "Play",
                            tint = Color.White,
                            modifier = Modifier.size(44.dp)
                        )
                    }

                    Column(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.7f))
                                )
                            )
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        val progress = when {
                            scrubbing -> scrubValue
                            durationMs > 0 -> positionMs.toFloat() / durationMs
                            else -> 0f
                        }
                        CompositionLocalProvider(
                            LocalLayoutDirection provides LayoutDirection.Ltr
                        ) {
                        Column {
                        Slider(
                            value = progress.coerceIn(0f, 1f),
                            onValueChange = {
                                scrubbing = true
                                scrubValue = it
                                poke()
                            },
                            onValueChangeFinished = {
                                if (durationMs > 0) {
                                    val target = (scrubValue * durationMs).toLong()
                                    player.seekTo(target)
                                    positionMs = target
                                }
                                scrubbing = false
                                poke()
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = Color.White,
                                activeTrackColor = TorboxColors.Primary,
                                inactiveTrackColor = Color.White.copy(alpha = 0.35f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "${formatTime(if (scrubbing) (scrubValue * durationMs).toLong() else positionMs)} / ${formatTime(durationMs)}",
                                color = Color.White,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Row {
                                IconButton(onClick = {
                                    poke()
                                    player.pause()
                                    val start = player.currentPosition.coerceAtLeast(0)
                                    val dur = if (durationMs > 0) durationMs
                                        else player.duration.coerceAtLeast(0)
                                    if (dur > 0) durationMs = dur
                                    clipStartText = formatClipTime(start)
                                    clipEndText = formatClipTime(
                                        if (dur > 0) minOf(start + 10_000, dur)
                                        else start + 10_000
                                    )
                                    clipError = null
                                    clipSheetOpen = true
                                }) {
                                    Icon(
                                        Icons.Filled.ContentCut,
                                        contentDescription =
                                            if (arabic) "إنشاء مقطع" else "Create clip",
                                        tint = Color.White
                                    )
                                }
                                IconButton(onClick = {
                                    poke()
                                    runCatching {
                                        val activity = context as Activity
                                        val params = PictureInPictureParams.Builder()
                                            .setAspectRatio(Rational(16, 9))
                                            .build()
                                        activity.enterPictureInPictureMode(params)
                                    }
                                }) {
                                    Icon(
                                        Icons.Filled.PictureInPictureAlt,
                                        contentDescription = "Picture in picture",
                                        tint = Color.White
                                    )
                                }
                                IconButton(onClick = {
                                    resizeMode = when (resizeMode) {
                                        AspectRatioFrameLayout.RESIZE_MODE_FIT ->
                                            AspectRatioFrameLayout.RESIZE_MODE_FILL
                                        AspectRatioFrameLayout.RESIZE_MODE_FILL ->
                                            AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                        else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                                    }
                                    seekHint = when (resizeMode) {
                                        AspectRatioFrameLayout.RESIZE_MODE_FILL ->
                                            if (arabic) "ملء" else "Fill"
                                        AspectRatioFrameLayout.RESIZE_MODE_ZOOM ->
                                            if (arabic) "تكبير" else "Zoom"
                                        else -> if (arabic) "احتواء" else "Fit"
                                    }
                                    seekHintKey++
                                    poke()
                                }) {
                                    Icon(
                                        Icons.Filled.AspectRatio,
                                        contentDescription = "Aspect ratio",
                                        tint = Color.White
                                    )
                                }
                                IconButton(onClick = {
                                    portrait = !portrait
                                    poke()
                                }) {
                                    Icon(
                                        Icons.Filled.ScreenRotation,
                                        contentDescription = "Rotate",
                                        tint = Color.White
                                    )
                                }
                            }
                        }
                        }
                        }
                    }
                }

                IconButton(
                    onClick = {
                        locked = !locked
                        controlsVisible = true
                        lastInteraction = System.currentTimeMillis()
                    },
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 10.dp)
                        .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                ) {
                    Icon(
                        if (locked) Icons.Filled.Lock else Icons.Filled.LockOpen,
                        contentDescription = "Lock controls",
                        tint = Color.White
                    )
                }
            }
        }

        if (menuOpen) {
            ModalBottomSheet(
                onDismissRequest = { menuOpen = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = Color(0xFF0C1A12),
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
            ) {
                Column(Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) {
                    Text(
                        if (arabic) "إعدادات المشغّل" else "Player settings",
                        color = Color.White,
                        style = MaterialTheme.typography.titleLarge
                    )
                    Spacer(Modifier.height(20.dp))
                    Text(
                        if (arabic) "سرعة التشغيل" else "Playback speed",
                        color = Color.White.copy(alpha = 0.7f),
                        style = MaterialTheme.typography.labelLarge
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f).forEach { sp ->
                            val selected = speed == sp
                            Box(
                                Modifier
                                    .background(
                                        if (selected) TorboxColors.Primary
                                        else Color.White.copy(alpha = 0.08f),
                                        RoundedCornerShape(50)
                                    )
                                    .clickable {
                                        speed = sp
                                        player.setPlaybackSpeed(sp)
                                        poke()
                                    }
                                    .padding(horizontal = 14.dp, vertical = 9.dp)
                            ) {
                                Text(
                                    if (sp == 1f) "1x" else "${sp}x",
                                    color = if (selected) Color(0xFF042012) else Color.White,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(22.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            if (repeatOne) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                            contentDescription = null,
                            tint = TorboxColors.Primary
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (arabic) "إعادة الفيديو" else "Repeat video",
                                color = Color.White,
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Text(
                                if (arabic) "يبدأ من جديد عند الانتهاء"
                                else "Restart when it ends",
                                color = Color.White.copy(alpha = 0.6f),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Switch(
                            checked = repeatOne,
                            onCheckedChange = {
                                repeatOne = it
                                player.repeatMode =
                                    if (it) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                                poke()
                            }
                        )
                    }
                    Spacer(Modifier.height(18.dp))
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .background(
                                Color.White.copy(alpha = 0.06f),
                                RoundedCornerShape(18.dp)
                            )
                            .clickable {
                                menuOpen = false
                                runCatching {
                                    val intent = Intent(Intent.ACTION_VIEW).apply {
                                        setDataAndType(Uri.parse(streamUrl), "video/*")
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(
                                        Intent.createChooser(
                                            intent,
                                            if (arabic) "مشغّل خارجي" else "External player"
                                        )
                                    )
                                }
                            }
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            tint = TorboxColors.Primary
                        )
                        Spacer(Modifier.width(14.dp))
                        Text(
                            if (arabic) "فتح بمشغّل خارجي" else "Open in external player",
                            color = Color.White,
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                    Spacer(Modifier.height(28.dp))
                }
            }
        }

        if (clipSheetOpen) {
            val parsedStart = parseClipTime(clipStartText)
            val parsedEnd = parseClipTime(clipEndText)
            // Small draggable frosted panel on the physical left, above the
            // seek bar — not a bottom sheet. Drag by its header.
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val density = LocalDensity.current
                val panelWidthDp = 292.dp
                val maxOffsetX = with(density) {
                    (maxWidth - panelWidthDp - 24.dp).toPx().coerceAtLeast(0f)
                }
                val minOffsetY = with(density) {
                    -(maxHeight - 340.dp).toPx().coerceAtLeast(0f)
                }
                val maxOffsetY = with(density) { 72.dp.toPx() }
                Column(
                    Modifier
                        .align(AbsoluteAlignment.BottomLeft)
                        .padding(start = 12.dp, bottom = 96.dp)
                        .offset {
                            IntOffset(
                                clipPanelOffsetX.roundToInt(),
                                clipPanelOffsetY.roundToInt()
                            )
                        }
                        .width(panelWidthDp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFF0B120E).copy(alpha = 0.82f))
                        .border(
                            1.dp,
                            Color.White.copy(alpha = 0.16f),
                            RoundedCornerShape(20.dp)
                        )
                        .pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) {
                                    awaitPointerEvent().changes.forEach { it.consume() }
                                }
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    // Drag header: grab here to move the panel anywhere.
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .pointerInput(maxOffsetX, minOffsetY, maxOffsetY) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    clipPanelOffsetX = (clipPanelOffsetX + dragAmount.x)
                                        .coerceIn(0f, maxOffsetX)
                                    clipPanelOffsetY = (clipPanelOffsetY + dragAmount.y)
                                        .coerceIn(minOffsetY, maxOffsetY)
                                }
                            }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.ContentCut,
                            contentDescription = null,
                            tint = TorboxColors.Primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(
                            if (arabic) "إنشاء مقطع" else "Create clip",
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            Modifier
                                .width(34.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.35f))
                        )
                        Spacer(Modifier.width(6.dp))
                        IconButton(
                            onClick = { clipSheetOpen = false },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = if (arabic) "إغلاق" else "Close",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    CompositionLocalProvider(
                        LocalLayoutDirection provides LayoutDirection.Ltr
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = clipStartText,
                                onValueChange = { clipStartText = it; clipError = null },
                                label = { Text(if (arabic) "البداية" else "Start") },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Text
                                ),
                                colors = clipFieldColors(),
                                modifier = Modifier.weight(1f).heightIn(min = 52.dp)
                            )
                            OutlinedTextField(
                                value = clipEndText,
                                onValueChange = { clipEndText = it; clipError = null },
                                label = { Text(if (arabic) "النهاية" else "End") },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Text
                                ),
                                colors = clipFieldColors(),
                                modifier = Modifier.weight(1f).heightIn(min = 52.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    // Each button sets its boundary to the current position.
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                clipStartText = formatClipTime(
                                    player.currentPosition.coerceAtLeast(0)
                                )
                                clipError = null
                            },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.weight(1f).heightIn(min = 40.dp)
                        ) {
                            Text(
                                if (arabic) "البداية" else "Start",
                                color = Color.White,
                                maxLines = 1
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                clipEndText = formatClipTime(
                                    player.currentPosition.coerceAtLeast(0)
                                )
                                clipError = null
                            },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.weight(1f).heightIn(min = 40.dp)
                        ) {
                            Text(
                                if (arabic) "النهاية" else "End",
                                color = Color.White,
                                maxLines = 1
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            (if (arabic) "المدة: " else "Duration: ") +
                                if (parsedStart != null && parsedEnd != null &&
                                    parsedEnd > parsedStart
                                ) formatClipTime(parsedEnd - parsedStart) else "—",
                            color = Color.White,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            Icons.Filled.AspectRatio,
                            contentDescription = null,
                            tint = TorboxColors.Primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            if (arabic) "الإطار الكامل" else "Full frame",
                            color = Color.White.copy(alpha = 0.75f),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    clipError?.let { message ->
                        Spacer(Modifier.height(6.dp))
                        Text(
                            message,
                            color = TorboxColors.Danger,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = { clipSheetOpen = false },
                            modifier = Modifier.weight(1f).heightIn(min = 42.dp)
                        ) {
                            Text(
                                if (arabic) "إلغاء" else "Cancel",
                                color = Color.White
                            )
                        }
                        Button(
                            onClick = {
                                val start = parsedStart
                                val end = parsedEnd
                                clipError = when {
                                    start == null || end == null ->
                                        if (arabic)
                                            "صيغة الوقت غير صحيحة. استخدم mm:ss.mmm"
                                        else
                                            "Invalid time format. Use mm:ss.mmm"
                                    durationMs <= 0 ->
                                        if (arabic)
                                            "مدة الفيديو غير معروفة بعد، انتظر قليلًا"
                                        else
                                            "Video duration not known yet, please wait"
                                    start < 0 || end > durationMs ->
                                        if (arabic)
                                            "الوقت خارج مدة الفيديو (${formatClipTime(durationMs)})"
                                        else
                                            "Time is outside the video duration (${formatClipTime(durationMs)})"
                                    end <= start ->
                                        if (arabic)
                                            "يجب أن تكون النهاية بعد البداية"
                                        else
                                            "End must be after start"
                                    end - start > 300_000 ->
                                        if (arabic)
                                            "أقصى مدة للمقطع 5 دقائق"
                                        else
                                            "Maximum clip length is 5 minutes"
                                    else -> null
                                }
                                if (clipError == null && start != null && end != null) {
                                    clipSheetOpen = false
                                    exportingClip = true
                                    exportProgress = 0
                                    clipExporter.export(
                                        url = streamUrl,
                                        title = title.ifBlank { fileName },
                                        startMs = start,
                                        endMs = end,
                                        onProgress = { exportProgress = it },
                                        onSuccess = { destination ->
                                            exportingClip = false
                                            exportResultMessage =
                                                if (arabic)
                                                    "تم حفظ المقطع في $destination"
                                                else
                                                    "Clip saved to $destination"
                                        },
                                        onError = { message ->
                                            exportingClip = false
                                            exportResultMessage =
                                                (if (arabic)
                                                    "فشل حفظ المقطع: "
                                                else
                                                    "Failed to save clip: ") + message
                                        }
                                    )
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = TorboxColors.Primary,
                                contentColor = Color(0xFF042012)
                            ),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.weight(1f).heightIn(min = 42.dp)
                        ) {
                            Text(if (arabic) "حفظ المقطع" else "Save clip")
                        }
                    }
                }
            }
        }

        if (exportingClip) {
            AlertDialog(
                onDismissRequest = {},
                containerColor = Color(0xFF0C1A12),
                title = {
                    Text(
                        if (arabic) "جارٍ حفظ المقطع…" else "Saving clip…",
                        color = Color.White
                    )
                },
                text = {
                    Column {
                        LinearProgressIndicator(
                            progress = { exportProgress / 100f },
                            color = TorboxColors.Primary,
                            trackColor = Color.White.copy(alpha = 0.15f),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "$exportProgress%",
                            color = Color.White.copy(alpha = 0.8f)
                        )
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = {
                        clipExporter.cancel()
                        exportingClip = false
                        exportResultMessage =
                            if (arabic) "تم إلغاء حفظ المقطع" else "Clip export cancelled"
                    }) {
                        Text(if (arabic) "إلغاء" else "Cancel", color = Color.White)
                    }
                }
            )
        }

        exportResultMessage?.let { message ->
            AlertDialog(
                onDismissRequest = { exportResultMessage = null },
                containerColor = Color(0xFF0C1A12),
                text = { Text(message, color = Color.White) },
                confirmButton = {
                    TextButton(onClick = { exportResultMessage = null }) {
                        Text(
                            if (arabic) "حسنًا" else "OK",
                            color = TorboxColors.Primary
                        )
                    }
                }
            )
        }

        error?.let { message ->
            Column(
                Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    if (arabic) "تعذّر التشغيل داخل التطبيق" else "In-app playback failed",
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    message,
                    color = Color.White.copy(alpha = 0.8f),
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.height(16.dp))
                GhostButton(
                    if (arabic) "فتح بمشغّل خارجي" else "Open in external player",
                    onClick = {
                        runCatching {
                            val intent = Intent(Intent.ACTION_VIEW).apply {
                                setDataAndType(Uri.parse(streamUrl), "video/*")
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(
                                Intent.createChooser(
                                    intent,
                                    if (arabic) "مشغّل خارجي" else "External player"
                                )
                            )
                        }
                    }
                )
                Spacer(Modifier.height(8.dp))
                GhostButton(
                    if (arabic) "إعادة المحاولة" else "Retry",
                    onClick = {
                        error = null
                        buffering = true
                        retryKey++
                    }
                )
            }
        }
    }
}

private fun formatTime(ms: Long): String {
    if (ms <= 0) return "00:00"
    val totalSeconds = ms / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, seconds)
    else "%02d:%02d".format(minutes, seconds)
}

@Composable
private fun clipFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    focusedBorderColor = TorboxColors.Primary,
    unfocusedBorderColor = Color.White.copy(alpha = 0.35f),
    focusedLabelColor = TorboxColors.Primary,
    unfocusedLabelColor = Color.White.copy(alpha = 0.6f),
    cursorColor = TorboxColors.Primary
)

/** Formats as mm:ss.mmm (h:mm:ss.mmm past one hour). */
private fun formatClipTime(ms: Long): String {
    val safe = ms.coerceAtLeast(0)
    val millis = safe % 1000
    val totalSeconds = safe / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0)
        "%d:%02d:%02d.%03d".format(hours, minutes, seconds, millis)
    else
        "%02d:%02d.%03d".format(minutes, seconds, millis)
}

/**
 * Parses mm:ss.mmm (also h:mm:ss.mmm, mm:ss, or plain seconds like 83.5).
 * Returns null on any malformed or out-of-range component.
 */
private fun parseClipTime(text: String): Long? {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return null
    val parts = trimmed.split(":")
    if (parts.size > 3) return null
    val secondsPart = parts.last()
    val secPieces = secondsPart.split(".")
    if (secPieces.size > 2) return null
    val seconds = secPieces[0].toLongOrNull() ?: return null
    if (seconds < 0 || (parts.size > 1 && seconds > 59)) return null
    val millis = if (secPieces.size == 2) {
        val frac = secPieces[1]
        if (frac.isEmpty() || frac.length > 3 || !frac.all { it.isDigit() }) return null
        frac.padEnd(3, '0').toLong()
    } else 0L
    var totalSeconds = seconds
    if (parts.size >= 2) {
        val minutes = parts[parts.size - 2].toLongOrNull() ?: return null
        if (minutes < 0 || (parts.size == 3 && minutes > 59)) return null
        totalSeconds += minutes * 60
    }
    if (parts.size == 3) {
        val hours = parts[0].toLongOrNull() ?: return null
        if (hours < 0) return null
        totalSeconds += hours * 3600
    }
    // Reject signs / stray characters that toLongOrNull would accept ("-5", "+5").
    if (!trimmed.all { it.isDigit() || it == ':' || it == '.' }) return null
    return totalSeconds * 1000 + millis
}
