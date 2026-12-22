package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.FinancialMilestone
import com.example.data.MilestoneId
import com.example.data.MilestonesSummary
import com.example.ui.theme.LocalVadeColors
import java.util.Locale

@Composable
fun FinancialMilestonesCard(
    summary: MilestonesSummary,
    modifier: Modifier = Modifier,
) {
    val vade = LocalVadeColors.current
    val motionPrefs = LocalMotionPrefs.current
    val targetFraction = if (summary.totalCount > 0) {
        (summary.unlockedCount.toFloat() / summary.totalCount.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val animatedProgress by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = if (motionPrefs.animationsEnabled) {
            tween(durationMillis = 520, easing = FastOutSlowInEasing)
        } else {
            tween(durationMillis = 0)
        },
        label = "milestonesProgress",
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("financial_milestones_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                    shape = MaterialTheme.shapes.large,
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(vade.dueSoonContainer.copy(alpha = 0.85f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.EmojiEvents,
                            contentDescription = null,
                            tint = vade.dueSoon,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column {
                        Text(
                            text = "Finansal Rozetler",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${summary.unlockedCount}/${summary.totalCount} rozet kazanıldı",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ) {
                    Text(
                        text = summary.levelTitleTr,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }

            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape),
                color = if (summary.unlockedCount >= summary.totalCount && summary.totalCount > 0) {
                    vade.paid
                } else {
                    MaterialTheme.colorScheme.primary
                },
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                strokeCap = StrokeCap.Round,
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                summary.items.chunked(2).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        rowItems.forEach { milestone ->
                            MilestoneBadgeTile(
                                milestone = milestone,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (rowItems.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MilestoneBadgeTile(
    milestone: FinancialMilestone,
    modifier: Modifier = Modifier,
) {
    val vade = LocalVadeColors.current
    val motionPrefs = LocalMotionPrefs.current
    val unlocked = milestone.unlocked
    val containerColor = if (unlocked) {
        vade.paidContainer.copy(alpha = 0.55f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    }
    val borderColor = if (unlocked) {
        vade.paid.copy(alpha = 0.55f)
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }
    val iconTint = if (unlocked) vade.paid else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
    val animatedTileProgress by animateFloatAsState(
        targetValue = milestone.progressFraction.coerceIn(0f, 1f),
        animationSpec = if (motionPrefs.animationsEnabled) {
            tween(durationMillis = 420, easing = FastOutSlowInEasing)
        } else {
            tween(durationMillis = 0)
        },
        label = "tileProgress_${milestone.id.name}",
    )

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(containerColor)
            .border(
                width = 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(14.dp),
            )
            .padding(10.dp)
            .testTag("milestone_badge_${milestone.id.name.lowercase(Locale.US)}"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(
                        if (unlocked) vade.paid.copy(alpha = 0.16f)
                        else MaterialTheme.colorScheme.surfaceVariant,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = milestone.id.badgeIcon(),
                    contentDescription = milestone.titleTr,
                    tint = iconTint,
                    modifier = Modifier.size(17.dp),
                )
            }
            if (unlocked) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "Kazanıldı",
                    tint = vade.paid,
                    modifier = Modifier.size(17.dp),
                )
            } else {
                Text(
                    text = "${(milestone.progressFraction.coerceIn(0f, 1f) * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = milestone.titleTr,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (unlocked) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (unlocked) milestone.subtitleTr else milestone.progressLabelTr,
                style = MaterialTheme.typography.labelSmall,
                color = if (unlocked) vade.paid else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (!unlocked) {
            LinearProgressIndicator(
                progress = { animatedTileProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.75f),
                trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                strokeCap = StrokeCap.Round,
            )
        }
    }
}

private fun MilestoneId.badgeIcon(): ImageVector = when (this) {
    MilestoneId.FIRST_STEP -> Icons.Filled.Flag
    MilestoneId.ZERO_OVERDUE -> Icons.Filled.VerifiedUser
    MilestoneId.STREAK_MASTER -> Icons.Filled.LocalFireDepartment
    MilestoneId.DEBT_HUNTER -> Icons.Filled.MilitaryTech
    MilestoneId.POSITIVE_CASHFLOW -> Icons.AutoMirrored.Filled.TrendingUp
    MilestoneId.INVESTOR_VISION -> Icons.Filled.Savings
    MilestoneId.GOLDEN_SHIELD -> Icons.Filled.Shield
    MilestoneId.DEBT_FREE_FREEDOM -> Icons.Filled.Celebration
}
