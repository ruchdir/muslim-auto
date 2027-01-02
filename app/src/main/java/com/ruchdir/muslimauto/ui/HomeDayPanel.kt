package com.ruchdir.muslimauto.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ruchdir.muslimauto.home.AmbientDashboardRepository
import com.ruchdir.muslimauto.home.AmbientDashboardState
import com.ruchdir.muslimauto.home.DayDial
import com.ruchdir.muslimauto.home.LocationSourceKind
import com.ruchdir.muslimauto.home.PrayerTimeEntry
import com.ruchdir.muslimauto.state.AppStrings
import com.ruchdir.muslimauto.ui.theme.CormorantFontFamily
import com.ruchdir.muslimauto.ui.theme.MuslimAutoColors
import com.ruchdir.muslimauto.ui.theme.TavirajFontFamily
import java.time.LocalTime
import java.util.Locale
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Where this is and what day it is. */
@Composable
internal fun HomeHeader(
    ambient: AmbientDashboardState,
    strings: AppStrings,
    isThai: Boolean,
    dateText: String,
    onLocationClick: () -> Unit,
    onRefreshClick: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clickable(
                        role = Role.Button,
                        onClickLabel = if (isThai) "ใช้ตำแหน่งปัจจุบัน" else "Use current location",
                        onClick = onLocationClick
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.LocationOn,
                    contentDescription = null,
                    tint = if (ambient.locationSource == LocationSourceKind.GPS) {
                        MuslimAutoColors.StatusGreen
                    } else {
                        MuslimAutoColors.TextSecondary
                    },
                    modifier = Modifier.size(18.dp)
                )
                Column {
                    val temperature = ambient.temperatureC?.let { " ${it.roundToInt()}°" }.orEmpty()
                    Text(
                        text = ambient.locationLabel + temperature,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MuslimAutoColors.TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val sub = when {
                        !ambient.hasLocationPermission -> strings.enableGpsHint
                        else -> ambient.locationSubLabel
                    }
                    if (sub.isNotBlank()) {
                        Text(
                            text = sub,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (ambient.hasLocationPermission) {
                                MuslimAutoColors.TextSecondary
                            } else {
                                MuslimAutoColors.AccentCyan
                            },
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    // Under the place, on the same edge as its name.
                    Text(
                        text = listOf(dateText, ambient.hijriDate(isThai)).filter { it.isNotBlank() }.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MuslimAutoColors.TextSecondary
                    )
                }
            }
            IconButton(onClick = onRefreshClick, modifier = Modifier.size(48.dp)) {
                if (ambient.isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MuslimAutoColors.AccentCyan
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = strings.reloadLabel,
                        tint = MuslimAutoColors.AccentCyan
                    )
                }
            }
        }
    }
}

/**
 * The 24-hour prayer dial with the next prayer in its middle, and the five times under it. With
 * large text the words move out of the ring, which would not hold them.
 */
@Composable
internal fun PrayerDialPanel(
    ambient: AmbientDashboardState,
    strings: AppStrings,
    isThai: Boolean,
    currentTime: LocalTime
) {
    val next = AmbientDashboardRepository.findNextPrayer(ambient.prayerTimes, currentTime)
    val largeText = LocalDensity.current.fontScale > 1.3f
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                heading()
                contentDescription = strings.prayerTimesTitle
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        val words: @Composable () -> Unit = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (next == null) {
                    Text(
                        text = if (ambient.isLoading) strings.refreshingLabel else "--:--",
                        style = MaterialTheme.typography.titleMedium,
                        color = MuslimAutoColors.TextSecondary,
                        textAlign = TextAlign.Center
                    )
                } else {
                    val (entry, minutesLeft) = next
                    Text(
                        text = if (isThai) entry.key.thLabel else entry.key.enLabel,
                        style = TextStyle(
                            fontFamily = TavirajFontFamily,
                            fontWeight = FontWeight.ExtraLight,
                            fontSize = 34.sp,
                            lineHeight = 48.sp
                        ),
                        color = MuslimAutoColors.TextPrimary
                    )
                    Text(
                        text = entry.timeText,
                        style = TextStyle(
                            fontFamily = CormorantFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 60.sp,
                            lineHeight = 66.sp,
                            fontFeatureSettings = "lnum"
                        ),
                        color = MuslimAutoColors.TextPrimary
                    )
                    Text(
                        text = if (minutesLeft >= 60) {
                            strings.countdownHrMinFmt(minutesLeft / 60, minutesLeft % 60)
                        } else {
                            strings.countdownMinFmt(minutesLeft)
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = MuslimAutoColors.AccentCyan,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .widthIn(max = 340.dp)
                .fillMaxWidth()
                .aspectRatio(1f),
            contentAlignment = Alignment.Center
        ) {
            DialRing(
                entries = ambient.prayerTimes,
                next = next?.first,
                nowMinutes = currentTime.hour * 60 + currentTime.minute
            )
            if (!largeText) words()
        }
        if (largeText) words()
        PrayerTimesStrip(ambient.prayerTimes, next?.first, isThai, stacked = largeText)
    }
}

@Composable
private fun DialRing(entries: List<PrayerTimeEntry>, next: PrayerTimeEntry?, nowMinutes: Int) {
    val brass = MuslimAutoColors.AccentCyan
    val minor = MuslimAutoColors.Outline
    val track = MuslimAutoColors.BorderSubtle
    val mark = MuslimAutoColors.TextPrimary
    val hollow = MuslimAutoColors.Canvas
    Canvas(modifier = Modifier.fillMaxSize()) {
        val r = size.minDimension / 2f - 2.dp.toPx()
        if (r <= 0f) return@Canvas
        val inner = r * 0.9f
        fun at(degrees: Float, radius: Float): Offset {
            val radians = Math.toRadians(degrees.toDouble())
            return Offset(center.x + radius * cos(radians).toFloat(), center.y + radius * sin(radians).toFloat())
        }

        // Every quarter hour on the rim, the hours longer and in brass.
        for (quarter in 0 until 96) {
            val hour = quarter % 4 == 0
            drawLine(
                color = if (hour) brass else minor,
                start = at(quarter * 3.75f, r - r * if (hour) 0.062f else 0.034f),
                end = at(quarter * 3.75f, r),
                strokeWidth = r * 0.006f
            )
        }
        drawCircle(color = track, radius = inner, style = Stroke(1.dp.toPx()))

        fun arc(color: Color, from: Float, sweep: Float, width: Float) = drawArc(
            color = color,
            startAngle = from,
            sweepAngle = sweep,
            useCenter = false,
            topLeft = Offset(center.x - inner, center.y - inner),
            size = Size(inner * 2, inner * 2),
            style = Stroke(width)
        )
        val period = DayDial.period(entries, nowMinutes) ?: return@Canvas
        val start = DayDial.angle(period.fromMinutes)
        arc(brass.copy(alpha = 0.55f), start, DayDial.sweep(period.fromMinutes, period.toMinutes), r * 0.011f)
        arc(brass, start, DayDial.sweep(period.fromMinutes, nowMinutes), r * 0.024f)

        DayDial.prayers(entries).forEach { entry ->
            val isNext = entry.key == next?.key
            val point = at(DayDial.angle(entry.minutesOfDay), inner)
            val half = r * if (isNext) 0.045f else 0.03f
            val diamond = Path().apply {
                moveTo(point.x, point.y - half)
                lineTo(point.x + half, point.y)
                lineTo(point.x, point.y + half)
                lineTo(point.x - half, point.y)
                close()
            }
            // The next one is told apart by shape: larger and hollow.
            drawPath(diamond, color = if (isNext) hollow else mark)
            if (isNext) drawPath(diamond, color = mark, style = Stroke(2.dp.toPx()))
        }
        drawCircle(color = brass, radius = r * 0.052f, center = at(DayDial.angle(nowMinutes), inner))
    }
}

@Composable
private fun PrayerTimesStrip(
    entries: List<PrayerTimeEntry>,
    next: PrayerTimeEntry?,
    isThai: Boolean,
    stacked: Boolean
) {
    val prayers = DayDial.prayers(entries)
    if (stacked) {
        Column(modifier = Modifier.fillMaxWidth()) {
            prayers.forEach { entry ->
                val color = prayerColor(entry, next)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics(mergeDescendants = true) {}
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (isThai) entry.key.thLabel else entry.key.enLabel,
                        style = MaterialTheme.typography.bodyLarge,
                        color = color
                    )
                    Text(text = entry.timeText, style = MaterialTheme.typography.titleMedium, color = color)
                }
            }
        }
    } else {
        Row(modifier = Modifier.fillMaxWidth()) {
            prayers.forEach { entry ->
                val color = prayerColor(entry, next)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .semantics(mergeDescendants = true) {},
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (isThai) entry.key.thLabel else entry.key.enLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = color,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(text = entry.timeText, style = MaterialTheme.typography.titleMedium, color = color)
                    // A rule under the next one, so it does not rest on colour alone.
                    Box(
                        modifier = Modifier
                            .width(28.dp)
                            .height(2.dp)
                            .background(if (entry.key == next?.key) color else Color.Transparent)
                    )
                }
            }
        }
    }
}

@Composable
private fun prayerColor(entry: PrayerTimeEntry, next: PrayerTimeEntry?): Color =
    if (entry.key == next?.key) MuslimAutoColors.AccentCyan else MuslimAutoColors.TextPrimary

/** The way to Mecca, which opens the compass. */
@Composable
internal fun QiblaRow(ambient: AmbientDashboardState, isThai: Boolean, onClick: () -> Unit) {
    val degrees = AmbientDashboardRepository.computeQiblaBearingDegrees(ambient.latitude, ambient.longitude)
    val label = AmbientDashboardRepository.formatQiblaLabel(ambient.latitude, ambient.longitude, isThai)
    Column {
        HorizontalDivider(color = MuslimAutoColors.BorderSubtle)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(role = Role.Button, onClick = onClick),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Explore,
                contentDescription = null,
                tint = MuslimAutoColors.AccentCyan,
                modifier = Modifier
                    .size(20.dp)
                    .rotate((degrees - 45).toFloat())
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MuslimAutoColors.TextPrimary
                )
                Text(
                    text = if (isThai) "แตะดูมุมจากหน้ารถ" else "View Compass",
                    style = MaterialTheme.typography.bodySmall,
                    color = MuslimAutoColors.TextSecondary
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MuslimAutoColors.TextSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/** The weather and the air, as plain lines. */
@Composable
internal fun WeatherPanel(ambient: AmbientDashboardState, strings: AppStrings, isThai: Boolean) {
    val level = ambient.airQualityLevel()
    val feels = ambient.feelsLikeC?.roundToInt()
    val high = ambient.tempHighC?.roundToInt()
    val low = ambient.tempLowC?.roundToInt()
    val range = when {
        high != null && low != null -> strings.hiLoFmt(high, low)
        else -> ""
    }
    val temperature = ambient.temperatureC?.let { "${it.roundToInt()}°C" } ?: "--°"
    val lines = listOf(
        listOf("$temperature ${AmbientDashboardRepository.weatherConditionLabel(ambient.weatherCode, isThai)}"),
        listOf(feels?.let { strings.feelsLikeFmt(it) }.orEmpty(), range),
        listOf(
            "PM2.5 ${ambient.pm25?.let { String.format(Locale.US, "%.1f", it) } ?: "--"} " +
                if (isThai) level.thLabel else level.enLabel,
            ambient.usAqi?.let { "AQI $it" }.orEmpty()
        ),
        listOf(
            "${strings.humidityLabel} ${ambient.humidityPercent?.let { "$it%" } ?: "--"}",
            "${strings.windLabel} ${ambient.windKmh?.let { "${it.roundToInt()} km/h" } ?: "--"}"
        )
    )
    HomeSection(title = if (isThai) "อากาศตอนนี้" else "Weather now") {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            lines.map { parts -> parts.filter { it.isNotBlank() }.joinToString("   ") }
                .filter { it.isNotBlank() }
                .forEachIndexed { index, line ->
                    Text(
                        text = line,
                        style = if (index == 0) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodyMedium,
                        color = if (index == 0) MuslimAutoColors.TextPrimary else MuslimAutoColors.TextSecondary
                    )
                }
        }
    }
}
