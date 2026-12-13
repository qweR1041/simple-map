package com.simplemap.china.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.RoundaboutLeft
import androidx.compose.material.icons.rounded.TurnLeft
import androidx.compose.material.icons.rounded.TurnRight
import androidx.compose.material.icons.rounded.TurnSharpLeft
import androidx.compose.material.icons.rounded.TurnSharpRight
import androidx.compose.material.icons.rounded.TurnSlightLeft
import androidx.compose.material.icons.rounded.TurnSlightRight
import androidx.compose.material.icons.rounded.UTurnLeft
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.simplemap.china.data.ChinaBounds
import com.simplemap.china.data.ManeuverIconType
import com.simplemap.china.data.NavigationProgress
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun NavigationTopBanner(
    progress: NavigationProgress,
    isSimulating: Boolean,
    modifier: Modifier = Modifier
) {
    val activeStep = if (progress.arrived) progress.currentStep else (progress.nextStep ?: progress.currentStep)

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color(0xFF0F172A).copy(alpha = 0.95f),
        contentColor = Color.White,
        shadowElevation = 10.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = maneuverIcon(activeStep.iconType),
                    contentDescription = null,
                    tint = Color(0xFF60A5FA),
                    modifier = Modifier.size(38.dp)
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    val distHeader = when {
                        progress.arrived -> "已到达目的地"
                        progress.offRoute -> "已偏航，重新规划中..."
                        else -> "${ChinaBounds.formatShortStepDistance(progress.distanceToManeuverMeters)}后"
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = distHeader,
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        if (isSimulating) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color(0xFF2563EB).copy(alpha = 0.3f)
                            ) {
                                Text(
                                    text = "模拟",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFF93C5FD),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = activeStep.instruction,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFE2E8F0),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun NavigationBottomHud(
    progress: NavigationProgress,
    isVoiceMuted: Boolean,
    onToggleMute: () -> Unit,
    onExitNavigation: () -> Unit,
    modifier: Modifier = Modifier
) {
    val etaText = remember(progress.remainingDurationSeconds) {
        val etaMillis = System.currentTimeMillis() + (progress.remainingDurationSeconds * 1000).toLong()
        SimpleDateFormat("HH:mm", Locale.CHINA).format(Date(etaMillis))
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        shadowElevation = 10.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (progress.arrived) "已到达" else ChinaBounds.formatDuration(progress.remainingDurationSeconds),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (progress.arrived) {
                        "本次导航已完成"
                    } else {
                        "剩余 ${ChinaBounds.formatDistance(progress.remainingDistanceMeters)} · 预计 $etaText 到达"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(onClick = onToggleMute) {
                Icon(
                    imageVector = if (isVoiceMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = if (isVoiceMuted) "开启语音" else "静音",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }

            Spacer(modifier = Modifier.width(6.dp))

            Button(
                onClick = onExitNavigation,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = Color.White
                )
            ) {
                Text("退出")
            }
        }
    }
}

private fun maneuverIcon(type: ManeuverIconType): ImageVector = when (type) {
    ManeuverIconType.STRAIGHT, ManeuverIconType.DEPART -> Icons.Rounded.ArrowUpward
    ManeuverIconType.SLIGHT_LEFT -> Icons.Rounded.TurnSlightLeft
    ManeuverIconType.LEFT -> Icons.Rounded.TurnLeft
    ManeuverIconType.SHARP_LEFT -> Icons.Rounded.TurnSharpLeft
    ManeuverIconType.SLIGHT_RIGHT -> Icons.Rounded.TurnSlightRight
    ManeuverIconType.RIGHT -> Icons.Rounded.TurnRight
    ManeuverIconType.SHARP_RIGHT -> Icons.Rounded.TurnSharpRight
    ManeuverIconType.UTURN -> Icons.Rounded.UTurnLeft
    ManeuverIconType.ROUNDABOUT -> Icons.Rounded.RoundaboutLeft
    ManeuverIconType.ARRIVE -> Icons.Rounded.Flag
}
