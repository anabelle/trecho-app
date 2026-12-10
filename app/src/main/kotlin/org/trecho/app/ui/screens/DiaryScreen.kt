package org.trecho.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import org.trecho.app.R
import org.trecho.app.domain.DailySceneEngine
import org.trecho.app.domain.TrechoState
import org.trecho.app.ui.components.AbetoInk
import org.trecho.app.ui.components.ArrowBackIcon
import org.trecho.app.ui.components.CheckStrokeIcon
import org.trecho.app.ui.components.CrescentMoonIcon
import org.trecho.app.ui.components.formatNumber
import org.trecho.app.ui.components.worldColorFilter
import org.trecho.app.ui.components.worldDrawableRes
import org.trecho.app.ui.theme.NewsreaderFamily
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun DiaryScreen(
    state: TrechoState,
    onBack: () -> Unit
) {
    var expandedIndex by remember { mutableIntStateOf(0) }
    val records = state.history
    val metCount = records.count { it.isMet }

    val appLocale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    val dateFormatter = remember(appLocale) {
        DateTimeFormatter.ofPattern("EEEE d MMM", appLocale)
    }
    val timeFormatter = remember(appLocale) {
        DateTimeFormatter.ofPattern("HH:mm", appLocale)
    }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = onBack) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ArrowBackIcon(size = 18.dp, tint = MaterialTheme.colorScheme.primary)
                        Text(stringResource(R.string.back))
                    }
                }
                Text(
                    text = stringResource(R.string.diary_title),
                    style = MaterialTheme.typography.headlineLarge
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = pluralStringResource(
                        R.plurals.diary_summary,
                        records.size.coerceAtLeast(1),
                        metCount,
                        records.size.coerceAtLeast(1)
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
            }

            itemsIndexed(records, key = { _, rec -> rec.logicalDate.toString() }) { index, record ->
                val hasMoments = record.emergencies.isNotEmpty()
                val isExpanded = expandedIndex == index && hasMoments
                val dateLabel = when (record.logicalDate) {
                    state.logicalDate -> stringResource(R.string.diary_today)
                    state.logicalDate.minusDays(1) -> stringResource(R.string.diary_yesterday)
                    else -> record.logicalDate.format(dateFormatter).replaceFirstChar {
                        if (it.isLowerCase()) it.titlecase(appLocale) else it.toString()
                    }
                }

                Surface(
                    onClick = {
                        if (hasMoments) {
                            expandedIndex = if (expandedIndex == index) -1 else index
                        }
                    },
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val dayScene = remember(record.logicalDate) {
                            DailySceneEngine.composeForDate(record.logicalDate)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // 30-day visual album postcard thumbnail of that day's deterministic landscape
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(1.dp, AbetoInk.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                            ) {
                                Image(
                                    painter = painterResource(dayScene.biome.worldDrawableRes(isWide = true)),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    colorFilter = dayScene.worldColorFilter(),
                                    modifier = Modifier.fillMaxSize()
                                )
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(text = dateLabel, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = when {
                                        record.isRestDay -> stringResource(R.string.diary_rest_day)
                                        record.isMet -> stringResource(R.string.diary_goal_reached)
                                        else -> stringResource(R.string.diary_in_progress)
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (record.isMet) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                when {
                                    record.isRestDay -> {
                                        CrescentMoonIcon(
                                            size = 14.dp,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = stringResource(R.string.diary_rest_day),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    record.isMet -> {
                                        Text(
                                            text = formatNumber(record.steps),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        CheckStrokeIcon(
                                            size = 14.dp,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    else -> {
                                        Text(
                                            text = "${formatNumber(record.steps)} / ${formatNumber(record.goal)}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        if (record.wentBackCount > 0) {
                            Text(
                                text = pluralStringResource(
                                    R.plurals.diary_went_back_count,
                                    record.wentBackCount,
                                    record.wentBackCount
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        if (hasMoments) {
                            val momentCount = record.emergencies.size
                            val countText = pluralStringResource(R.plurals.diary_moment_count, momentCount, momentCount)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = countText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                                Text(
                                    text = if (isExpanded) "▴" else "▾",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                            }
                        }

                        if (isExpanded) {
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = MaterialTheme.colorScheme.outlineVariant
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                record.emergencies.forEach { entry ->
                                    val timeStr = Instant.ofEpochMilli(entry.startedAtMs)
                                        .atZone(ZoneId.systemDefault())
                                        .format(timeFormatter)
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = "$timeStr · ${entry.appLabel} · ${entry.durationMinutes} min",
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                        Text(
                                            text = entry.note?.let { "«$it»" } ?: stringResource(R.string.diary_no_note),
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontFamily = NewsreaderFamily,
                                                fontStyle = FontStyle.Italic
                                            ),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}
