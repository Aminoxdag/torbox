package com.torbox.manager.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.torbox.manager.data.Posters
import com.torbox.manager.data.api.DownloadItem
import com.torbox.manager.ui.theme.TorboxColors
import com.torbox.manager.util.displayTitle
import com.torbox.manager.util.extractQuality
import com.torbox.manager.util.extractYear
import com.torbox.manager.util.formatBytes
import com.torbox.manager.util.formatEta
import com.torbox.manager.util.formatSpeed
import com.torbox.manager.util.prettyState

@Composable
fun GradientBackground(content: @Composable () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(
                        scheme.background,
                        scheme.background,
                        TorboxColors.Secondary.copy(alpha = 0.05f)
                    )
                )
            )
    ) { content() }
}

@Composable
fun PremiumCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    var boxModifier = modifier
        .clip(RoundedCornerShape(22.dp))
        .background(scheme.surface)
        .border(1.dp, scheme.outline.copy(alpha = 0.8f), RoundedCornerShape(22.dp))
    if (onClick != null) boxModifier = boxModifier.clickable { onClick() }
    Box(boxModifier) { content() }
}

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    loading: Boolean = false,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        modifier = modifier.height(54.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color(0xFF124333),
            contentColor = Color(0xFFE6F4EC),
            disabledContainerColor = Color(0xFF124333).copy(alpha = 0.45f)
        )
    ) {
        if (loading) {
            CircularProgressIndicator(
                Modifier.size(20.dp), color = Color(0xFFE6F4EC), strokeWidth = 2.5.dp
            )
            Spacer(Modifier.width(10.dp))
        } else if (icon != null) {
            Icon(icon, contentDescription = null, Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

@Composable
fun GhostButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    danger: Boolean = false
) {
    val color = if (danger) TorboxColors.Danger else MaterialTheme.colorScheme.onSurface
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.height(50.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = color)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, Modifier.size(19.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

@Composable
fun SectionHeader(title: String, actionText: String? = null, onAction: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .width(4.dp)
                .height(22.dp)
                .clip(RoundedCornerShape(50))
                .background(TorboxColors.Primary)
        )
        Spacer(Modifier.width(10.dp))
        Text(
            title,
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
            modifier = Modifier.weight(1f)
        )
        if (actionText != null && onAction != null) {
            Text(
                actionText,
                color = TorboxColors.Primary,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onAction() }
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 8.dp, vertical = 12.dp)
            )
        }
    }
}

@Composable
fun Chip(text: String, selected: Boolean, count: Int? = null, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) Color(0xFF0C3B2A) else scheme.surfaceVariant)
            .border(
                1.dp,
                if (selected) TorboxColors.Primary.copy(alpha = 0.55f) else scheme.outline,
                RoundedCornerShape(50)
            )
            .clickable { onClick() }
            .heightIn(min = 48.dp)
            .padding(horizontal = 15.dp, vertical = 13.dp)
    ) {
        Text(
            if (count != null) "$text  $count" else text,
            color = if (selected) Color(0xFFA7D8C2) else scheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelLarge
        )
    }
}

@Composable
fun StatusPill(item: DownloadItem) {
    val strings = LocalStrings.current
    val (label, color) = when {
        item.isCompleted -> strings.completed to TorboxColors.Primary
        item.state.lowercase() == "paused" -> strings.paused to TorboxColors.Warning
        item.state.lowercase() in setOf("error", "failed") -> strings.error to TorboxColors.Danger
        item.isDownloading -> strings.downloading to TorboxColors.Info
        item.state.lowercase() in setOf("seeding", "uploading") -> strings.seeding to TorboxColors.Primary
        item.state.lowercase() == "queued" -> strings.queued to TorboxColors.Warning
        else -> prettyState(item.state) to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(6.dp))
        Text(label, color = color, style = MaterialTheme.typography.labelSmall)
    }
}

/**
 * Card cover: a real Cinemeta poster when one confidently matches (loaded
 * lazily per visible card via [Posters]), otherwise a rich generated cover
 * — deterministic dark gradient per title, big initial letter, title at
 * the bottom — so unmatched titles still look designed, never empty.
 *
 * Airlock items glow: bright emerald border with an outer glow shadow,
 * a dark-green "saved forever" strip across the top and a glowing lock
 * medallion below it. Quality badge stays bottom-start; no overlaps.
 */
@Composable
fun CoverArt(item: DownloadItem, modifier: Modifier = Modifier) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    val title = displayTitle(item)
    val quality = extractQuality(item.name) ?: extractQuality(item.mainVideoFile?.displayName ?: "")

    var posterUrl by remember(item.key) { mutableStateOf(Posters.peek(item)) }
    LaunchedEffect(item.key) {
        posterUrl = Posters.posterFor(context, item)
    }

    val palettes = listOf(
        listOf(Color(0xFF123B33), Color(0xFF0A2420), Color(0xFF051210)), // deep teal
        listOf(Color(0xFF33204A), Color(0xFF1E1233), Color(0xFF0E0819)), // plum
        listOf(Color(0xFF4A1F24), Color(0xFF2E1216), Color(0xFF17080A)), // burgundy
        listOf(Color(0xFF1D2A4A), Color(0xFF121B33), Color(0xFF080D1A)), // navy
        listOf(Color(0xFF1E3A24), Color(0xFF122417), Color(0xFF08120B)), // forest
        listOf(Color(0xFF4A3418), Color(0xFF2E2010), Color(0xFF171006)), // amber brown
        listOf(Color(0xFF2C3542), Color(0xFF1B212B), Color(0xFF0D1016)), // slate
        listOf(Color(0xFF40202E), Color(0xFF28141E), Color(0xFF140A0F))  // maroon rose
    )
    val gradientColors = if (item.airlocked) {
        listOf(Color(0xFF0C3B2A), Color(0xFF07271B), Color(0xFF03130D))
    } else {
        palettes[(title.hashCode() and Int.MAX_VALUE) % palettes.size]
    }
    val glow = Color(0xFF00E68C) // bright emerald, Airlock only
    val strip = Color(0xFF052E1F)

    BoxWithConstraints(
        modifier
            .then(
                if (item.airlocked) Modifier.shadow(
                    elevation = 14.dp,
                    shape = RoundedCornerShape(14.dp),
                    ambientColor = glow,
                    spotColor = glow
                ) else Modifier
            )
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.linearGradient(gradientColors))
    ) {
        val wide = maxWidth >= 72.dp
        // Generated cover underneath: shows while the poster loads and
        // stays as the final cover when there is no confident match.
        Box(
            Modifier.fillMaxSize().background(
                Brush.linearGradient(
                    listOf(Color.White.copy(alpha = 0.07f), Color.Transparent)
                )
            )
        )
        Text(
            title.firstOrNull { it.isLetter() }?.uppercase() ?: "T",
            color = if (item.airlocked) glow.copy(alpha = 0.45f)
            else Color.White.copy(alpha = 0.22f),
            fontSize = if (wide) 64.sp else 34.sp,
            fontWeight = FontWeight.Black,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(bottom = if (wide) 26.dp else 0.dp)
        )
        if (posterUrl == null && wide) {
            Text(
                title,
                color = Color.White.copy(alpha = 0.92f),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 10.dp, end = 10.dp, bottom = if (quality != null) 30.dp else 10.dp)
            )
        }
        if (posterUrl != null) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(posterUrl)
                    .crossfade(300)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            // Bottom scrim so the quality badge stays readable on bright art.
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        0.55f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.55f)
                    )
                )
            )
            if (item.airlocked) {
                // Green wash keeps Airlock distinct even over a real poster.
                Box(Modifier.fillMaxSize().background(glow.copy(alpha = 0.10f)))
            }
        }
        if (item.airlocked) {
            if (wide) {
                Row(
                    Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .background(strip.copy(alpha = 0.94f))
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        Icons.Filled.Lock, contentDescription = null,
                        tint = glow, modifier = Modifier.size(11.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        strings.savedAlways,
                        color = glow,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(
                        end = 6.dp,
                        top = if (wide) 28.dp else 6.dp
                    )
                    .size(if (wide) 28.dp else 20.dp)
                    .clip(CircleShape)
                    .background(glow),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.Lock, contentDescription = "Airlocked",
                    tint = strip,
                    modifier = Modifier.size(if (wide) 16.dp else 12.dp)
                )
            }
        }
        if (quality != null) {
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .padding(7.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFFF5B83D))
                    .padding(horizontal = 7.dp, vertical = 2.dp)
            ) {
                Text(
                    quality,
                    color = Color(0xFF1A1200),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        // Border last, as an overlay, so the poster image cannot cover it.
        Box(
            Modifier.fillMaxSize().border(
                if (item.airlocked) 2.5.dp else 1.dp,
                if (item.airlocked) glow else Color.White.copy(alpha = 0.08f),
                RoundedCornerShape(14.dp)
            )
        )
    }
}

@Composable
fun ItemCard(
    item: DownloadItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null
) {
    PremiumCard(modifier.fillMaxWidth(), onClick = onClick) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            CoverArt(item, Modifier.size(width = 62.dp, height = 86.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    displayTitle(item),
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                val meta = listOfNotNull(
                    extractYear(item.name),
                    extractQuality(item.name)?.uppercase(),
                    item.type.label,
                    formatBytes(item.size)
                ).joinToString("  ·  ")
                Text(
                    meta,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(8.dp))
                if (item.isDownloading || (!item.isCompleted && item.progress > 0)) {
                    AnimatedProgress(item.progress.toFloat())
                    Spacer(Modifier.height(5.dp))
                    Text(
                        "${(item.progress * 100).toInt()}%  ·  ${formatSpeed(item.downloadSpeed)}  ·  ETA ${formatEta(item.eta)}",
                        color = TorboxColors.Info,
                        style = MaterialTheme.typography.bodySmall
                    )
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StatusPill(item)
                        if (item.cached) {
                            Icon(
                                Icons.Filled.CloudDone, contentDescription = "Cached",
                                tint = TorboxColors.Primary, modifier = Modifier.size(16.dp)
                            )
                        }
                        if (item.airlocked) {
                            Icon(
                                Icons.Filled.Lock, contentDescription = "Airlocked",
                                tint = Color(0xFF00E68C), modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }
            trailing?.invoke()
        }
    }
}

@Composable
fun AnimatedProgress(progress: Float, modifier: Modifier = Modifier) {
    val animated by animateFloatAsState(progress.coerceIn(0f, 1f), label = "progress")
    LinearProgressIndicator(
        progress = { animated },
        modifier = modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(50)),
        color = TorboxColors.Primary,
        trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
        strokeCap = StrokeCap.Round
    )
}

@Composable
fun EmptyState(icon: ImageVector, title: String, body: String) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.size(84.dp).clip(CircleShape)
                .background(TorboxColors.Primary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = TorboxColors.Primary, modifier = Modifier.size(38.dp))
        }
        Spacer(Modifier.height(18.dp))
        Text(title, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(6.dp))
        Text(
            body,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
fun StatCard(
    label: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    accent: Color = TorboxColors.Primary
) {
    PremiumCard(modifier) {
        Column(Modifier.padding(16.dp)) {
            Box(
                Modifier.size(38.dp).clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.height(12.dp))
            Text(value, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleLarge, maxLines = 1)
            Spacer(Modifier.height(2.dp))
            Text(
                label,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}


/** Poster card: 2:3 cover, title + year/quality below. No overlays. */
@Composable
fun PosterCard(
    item: DownloadItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier.clickable { onClick() }) {
        CoverArt(
            item,
            Modifier.fillMaxWidth().aspectRatio(2f / 3f)
        )
        Spacer(Modifier.height(8.dp))
        Text(
            displayTitle(item),
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        val meta = listOfNotNull(
            extractYear(item.name),
            extractQuality(item.name)?.uppercase()
        ).joinToString("  ·  ")
        if (meta.isNotEmpty()) {
            Spacer(Modifier.height(2.dp))
            Text(
                meta,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1
            )
        }
    }
}

/** Compact download row used inside one card on Home and as Downloads cards. */
@Composable
fun DownloadRow(
    item: DownloadItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(
        modifier.clickable { onClick() }.padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CoverArt(item, Modifier.size(width = 46.dp, height = 62.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                displayTitle(item),
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                listOfNotNull(
                    extractQuality(item.name)?.uppercase(),
                    item.type.label,
                    formatBytes(item.size),
                    if (item.downloadSpeed > 0) formatSpeed(item.downloadSpeed) else null
                ).joinToString("  ·  "),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(7.dp))
            if (item.isDownloading || (!item.isCompleted && item.progress > 0)) {
                AnimatedProgress(item.progress.toFloat())
                Spacer(Modifier.height(4.dp))
                Text(
                    "${(item.progress * 100).toInt()}%  ·  ETA ${formatEta(item.eta)}",
                    color = TorboxColors.Primary,
                    style = MaterialTheme.typography.labelSmall
                )
            } else {
                StatusPill(item)
            }
        }
        trailing?.invoke()
    }
}
