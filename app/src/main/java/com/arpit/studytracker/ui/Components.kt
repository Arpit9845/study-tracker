package com.arpit.studytracker.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arpit.studytracker.R

fun subjectIconRes(iconKey: String): Int = when (iconKey) {
    "heart" -> R.drawable.ic_heart
    "science" -> R.drawable.ic_science
    "school" -> R.drawable.ic_school
    "eye" -> R.drawable.ic_eye
    "medical" -> R.drawable.ic_medical
    "bolt" -> R.drawable.ic_bolt
    "shield" -> R.drawable.ic_shield
    "star" -> R.drawable.ic_star
    "palette" -> R.drawable.ic_palette
    "face" -> R.drawable.ic_face
    "hearing" -> R.drawable.ic_hearing
    "bone" -> R.drawable.ic_bone
    "donut" -> R.drawable.ic_donut
    else -> R.drawable.ic_book
}

@Composable
fun SubjectIconTile(iconKey: String, colorArgb: Long, size: Int = 44) {
    val color = Color(colorArgb)
    Box(
        modifier = Modifier
            .size(size.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(color.copy(alpha = 0.22f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(subjectIconRes(iconKey)),
            contentDescription = null,
            tint = color,
            modifier = Modifier.size((size * 0.55).toInt().dp)
        )
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        modifier = modifier.padding(top = 20.dp, bottom = 10.dp)
    )
}

/** Stat card like the top cards in Arpit's reference screenshot. */
@Composable
fun StatCard(
    iconRes: Int,
    value: String,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    Card(
        modifier = modifier.then(
            if (onClick != null) Modifier.clickable { onClick() } else Modifier
        ),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = accent.copy(alpha = 0.18f)
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.height(10.dp))
            AnimatedContent(
                targetState = value,
                transitionSpec = {
                    (fadeIn(tween(250)) + slideInVertically(tween(250)) { it / 2 }) togetherWith
                        (fadeOut(tween(200)) + slideOutVertically(tween(200)) { -it / 2 })
                },
                label = "statValue"
            ) { animatedValue ->
                Text(
                    text = animatedValue,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun SubjectProgressBar(fraction: Float, colorArgb: Long, modifier: Modifier = Modifier) {
    val animatedFraction by animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        animationSpec = tween(600),
        label = "subjectProgress"
    )
    LinearProgressIndicator(
        progress = { animatedFraction },
        modifier = modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(4.dp)),
        color = Color(colorArgb),
        trackColor = MaterialTheme.colorScheme.surfaceVariant
    )
}

@Composable
fun DuePill(text: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.2f))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            color = color,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false
        )
    }
}

/** Colour for a topic-card badge tone (v1.3). */
@Composable
fun badgeToneColor(tone: com.arpit.studytracker.util.TopicFilterLogic.BadgeTone): Color =
    when (tone) {
        com.arpit.studytracker.util.TopicFilterLogic.BadgeTone.POSITIVE -> Color(0xFF66BB6A)
        com.arpit.studytracker.util.TopicFilterLogic.BadgeTone.IN_PROGRESS -> Color(0xFF42A5F5)
        com.arpit.studytracker.util.TopicFilterLogic.BadgeTone.WEAK -> Color(0xFFEF5350)
        com.arpit.studytracker.util.TopicFilterLogic.BadgeTone.AVERAGE -> Color(0xFFFFA726)
        com.arpit.studytracker.util.TopicFilterLogic.BadgeTone.STRONG -> Color(0xFF66BB6A)
        com.arpit.studytracker.util.TopicFilterLogic.BadgeTone.NEUTRAL ->
            MaterialTheme.colorScheme.onSurfaceVariant
    }

/**
 * Top-right topic-card pill (v1.3). Shows the active filter
 * dimension's value; confidence badges carry their coloured dot.
 */
@Composable
fun TopicBadgePill(badge: com.arpit.studytracker.util.TopicFilterLogic.Badge) {
    val color = badgeToneColor(badge.tone)
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.2f))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (badge.showConfidenceDot) {
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(color)
                )
                Spacer(Modifier.width(5.dp))
            }
            Text(
                text = badge.text,
                color = color,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

/** Confidence colours (v1.2): Weak red, Average orange, Strong green. */
fun confidenceColor(confidence: String?): Color = when (confidence) {
    "Weak" -> Color(0xFFEF5350)
    "Average" -> Color(0xFFFFA726)
    "Strong" -> Color(0xFF66BB6A)
    else -> Color(0xFF78909C)
}

@Composable
fun ConfidenceDot(confidence: String?, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(12.dp)
            .clip(CircleShape)
            .background(confidenceColor(confidence))
    )
}

/**
 * Weak / Average / Strong selector chips with coloured dots.
 * Tapping the selected chip again clears back to not-rated (null).
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun ConfidenceSelector(
    selected: String?,
    onSelect: (String?) -> Unit
) {
    androidx.compose.foundation.layout.FlowRow(
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
    ) {
        listOf("Weak", "Average", "Strong").forEach { level ->
            androidx.compose.material3.FilterChip(
                selected = selected == level,
                onClick = { onSelect(if (selected == level) null else level) },
                label = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ConfidenceDot(level)
                        Spacer(Modifier.width(6.dp))
                        Text(level, fontSize = 12.sp, maxLines = 1, softWrap = false)
                    }
                }
            )
        }
        if (selected == null) {
            Text(
                "Not rated",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}

/** One target progress row: label, achieved/target, animated bar, %. */
@Composable
fun TargetProgressRow(
    label: String,
    achievedText: String,
    targetText: String,
    percent: Int,
    color: Color,
    modifier: Modifier = Modifier
) {
    val animatedFraction by animateFloatAsState(
        targetValue = (percent.coerceIn(0, 100)) / 100f,
        animationSpec = tween(600),
        label = "targetProgress"
    )
    Column(modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "$achievedText / $targetText · $percent%",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false
            )
        }
        Spacer(Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = { animatedFraction },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = color,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )
    }
}

@Composable
fun ColorDot(colorArgb: Long, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(12.dp)
            .clip(CircleShape)
            .background(Color(colorArgb))
    )
}

@Composable
fun EmptyState(title: String, message: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_book),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(36.dp)
            )
            Spacer(Modifier.height(10.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(
                message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun LabelValueRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(150.dp)
        )
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}
