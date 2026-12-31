package com.torbox.manager.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.torbox.manager.data.api.DownloadItem
import com.torbox.manager.ui.theme.TorboxColors
import com.torbox.manager.util.cleanTitle
import com.torbox.manager.util.extractQuality
import com.torbox.manager.util.extractYear
import com.torbox.manager.util.formatBytes
import com.torbox.manager.util.formatEta
import com.torbox.manager.util.formatSpeed
import com.torbox.manager.util.isTvShow
import com.torbox.manager.util.prettyState
import kotlin.math.abs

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
                        TorboxColors.Secondary.copy(alpha = 0.10f)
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
        .background(scheme.surfaceVariant)
        .border(1.dp, scheme.outline.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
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
            containerColor = TorboxColors.Primary,
            contentColor = Color(0xFF032117),
            disabledContainerColor = TorboxColors.Primary.copy(alpha = 0.35f)
        )
    ) {
        if (loading) {
            CircularProgressIndicator(
                Modifier.size(20.dp), color = Color(0xFF032117), strokeWidth = 2.5.dp
            )
            Spacer(Modifier.width(10.dp))
        } else if (icon != null) {
            Icon(icon, contentDescription = null, Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge)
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
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun SectionHeader(title: String, actionText: String? = null, onAction: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        if (actionText != null && onAction != null) {
            Text(
                actionText,
                color = TorboxColors.Primary,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onAction() }
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
fun Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) TorboxColors.Primary else scheme.surfaceVariant)
            .border(
                1.dp,
                if (selected) TorboxColors.Primary else scheme.outline.copy(alpha = 0.6f),
                RoundedCornerShape(50)
            )
            .clickable { onClick() }
            .padding(horizontal = 15.dp, vertical = 9.dp)
    ) {
        Text(
            text,
            color = if (selected) Color(0xFF032117) else scheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelLarge
        )
    }
}

@Composable
fun StatusPill(item: DownloadItem) {
    val (label, color) = when {
        item.isCompleted -> "Completed" to TorboxColors.Primary
        item.state.lowercase() == "paused" -> "Paused" to TorboxColors.Warning
        item.state.lowercase() in setOf("error", "failed") -> "Error" to TorboxColors.Danger
        item.isDownloading -> prettyState(item.state) to TorboxColors.Info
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

private val coverPalettes = listOf(
    listOf(Color(0xFF00D68F), Color(0xFF065F46)),
    listOf(Color(0xFF22C55E), Color(0xFF14532D)),
    listOf(Color(0xFF2DD4BF), Color(0xFF134E4A)),
    listOf(Color(0xFF84CC16), Color(0xFF365314)),
    listOf(Color(0xFF10B981), Color(0xFF064E3B)),
    listOf(Color(0xFF34D399), Color(0xFF1E3A2F))
)

/** Generated cover art (TorBox provides no poster metadata API). */
@Composable
fun CoverArt(item: DownloadItem, modifier: Modifier = Modifier) {
    val palette = coverPalettes[abs(item.name.hashCode()) % coverPalettes.size]
    val title = cleanTitle(item.name)
    Box(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.linearGradient(palette))
            .padding(10.dp)
    ) {
        Icon(
            if (isTvShow(item.name)) Icons.Filled.Tv else Icons.Filled.Movie,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.35f),
            modifier = Modifier.size(26.dp).align(Alignment.TopEnd)
        )
        Text(
            title.take(2).uppercase(),
            color = Color.White.copy(alpha = 0.92f),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Black,
            modifier = Modifier.align(Alignment.BottomStart)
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
            CoverArt(item, Modifier.size(width = 58.dp, height = 76.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    cleanTitle(item.name),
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
                                tint = TorboxColors.Warning, modifier = Modifier.size(15.dp)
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
        Text(title, style = MaterialTheme.typography.titleLarge)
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
            Text(value, style = MaterialTheme.typography.titleLarge, maxLines = 1)
            Spacer(Modifier.height(2.dp))
            Text(
                label,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}
