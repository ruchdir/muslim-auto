package com.ruchdir.muslimauto.ui

import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ruchdir.muslimauto.home.AirQualityLevel
import com.ruchdir.muslimauto.home.AmbientDashboardRepository
import com.ruchdir.muslimauto.home.AmbientDashboardState
import com.ruchdir.muslimauto.home.DayDial
import com.ruchdir.muslimauto.home.LocationSourceKind
import com.ruchdir.muslimauto.home.PrayerTimeEntry
import com.ruchdir.muslimauto.home.RamadanStatus
import com.ruchdir.muslimauto.state.AppStrings
import com.ruchdir.muslimauto.ui.theme.CormorantFontFamily
import com.ruchdir.muslimauto.ui.theme.MuslimAutoColors
import com.ruchdir.muslimauto.ui.theme.TavirajFontFamily
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/** Large numbers: the clock, the weather and the days left. */
private fun figureStyle(size: Int) = TextStyle(
    fontFamily = CormorantFontFamily,
    fontWeight = FontWeight.Medium,
    fontSize = size.sp,
    lineHeight = (size + 4).sp,
    fontFeatureSettings = "lnum"
)

/**
 * The time and both dates under the arc of the day, which shows where among the prayers the
 * present moment falls. With large text the words move below the arc, which would not hold them.
 */
@Composable
internal fun DayDome(
    ambient: AmbientDashboardState,
    isThai: Boolean,
    currentTime: LocalTime,
    dateText: String
) {
    val largeText = LocalDensity.current.fontScale > 1.3f
    val words: @Composable () -> Unit = {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = currentTime.format(DateTimeFormatter.ofPattern("HH:mm", Locale.US)),
                style = figureStyle(58),
                color = MuslimAutoColors.TextPrimary
            )
            val hijri = ambient.hijriDate(isThai)
            if (hijri.isNotBlank()) {
                Text(
                    text = hijri,
                    style = TextStyle(
                        fontFamily = TavirajFontFamily,
                        fontWeight = FontWeight.Light,
                        fontSize = 18.sp,
                        lineHeight = 28.sp
                    ),
                    color = MuslimAutoColors.AccentCyan,
                    textAlign = TextAlign.Center
                )
            }
            Text(
                text = dateText,
                style = MaterialTheme.typography.bodyMedium,
                color = MuslimAutoColors.TextSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
    if (largeText) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            DayArc(ambient.prayerTimes, currentTime, Modifier.widthIn(max = 420.dp).fillMaxWidth().height(96.dp))
            words()
        }
    } else {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            Box(modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth().heightIn(min = 178.dp)) {
                DayArc(ambient.prayerTimes, currentTime, Modifier.matchParentSize())
                Box(modifier = Modifier.padding(top = 46.dp)) { words() }
            }
        }
    }
}

@Composable
private fun DayArc(entries: List<PrayerTimeEntry>, currentTime: LocalTime, modifier: Modifier) {
    val brass = MuslimAutoColors.AccentCyan
    val track = MuslimAutoColors.BorderSubtle
    val mark = MuslimAutoColors.TextPrimary
    val hollow = MuslimAutoColors.Canvas
    val next = AmbientDashboardRepository.findNextPrayer(entries, currentTime)?.first
    val nowMinutes = currentTime.hour * 60 + currentTime.minute
    // Decoration: the times and the countdown below say the same in words.
    Canvas(modifier = modifier.clearAndSetSemantics {}) {
        val pad = 14.dp.toPx()
        val top = 12.dp.toPx()
        // Above the words in the tall dome; near the foot of the low one.
        val base = minOf(size.height - 10.dp.toPx(), 132.dp.toPx())
        fun at(f: Float) = Offset(
            pad + f * (size.width - 2 * pad),
            base - sin(PI * f.coerceIn(0f, 1f)).toFloat() * (base - top)
        )
        fun arc(color: Color, from: Float, to: Float, width: Float) {
            if (to <= from) return
            val path = Path()
            for (i in 0..60) {
                val point = at(from + (to - from) * i / 60f)
                if (i == 0) path.moveTo(point.x, point.y) else path.lineTo(point.x, point.y)
            }
            drawPath(path, color = color, style = Stroke(width, cap = StrokeCap.Round))
        }
        arc(track, 0f, 1f, 1.5.dp.toPx())

        val prayers = DayDial.prayers(entries)
        if (prayers.size < 2) return@Canvas
        val fajr = prayers.first().minutesOfDay
        val isha = prayers.last().minutesOfDay
        fun along(minutes: Int) = DayDial.along(minutes, fajr, isha)
        val now = along(nowMinutes)
        val last = prayers.lastOrNull { it.minutesOfDay <= nowMinutes }
        if (last != null) arc(brass, along(last.minutesOfDay), minOf(now, 1f), 3.5.dp.toPx())

        prayers.forEach { entry ->
            val isNext = entry.key == next?.key
            val point = at(along(entry.minutesOfDay))
            val half = (if (isNext) 6.dp else 4.dp).toPx()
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
        // The sun, while it is within the day the arc shows.
        if (now in 0f..1f) drawCircle(color = brass, radius = 7.dp.toPx(), center = at(now))
    }
}

/** All five times with the next one marked, and how long until it. */
@Composable
internal fun PrayerTimes(
    ambient: AmbientDashboardState,
    strings: AppStrings,
    isThai: Boolean,
    currentTime: LocalTime
) {
    val next = AmbientDashboardRepository.findNextPrayer(ambient.prayerTimes, currentTime)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = strings.prayerTimesTitle },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        PrayerTimesStrip(
            ambient.prayerTimes,
            next?.first,
            isThai,
            stacked = LocalDensity.current.fontScale > 1.3f
        )
        Text(
            text = if (next == null) {
                if (ambient.isLoading) strings.refreshingLabel else "--:--"
            } else {
                val (entry, minutesLeft) = next
                val left = if (minutesLeft >= 60) {
                    strings.countdownHrMinFmt(minutesLeft / 60, minutesLeft % 60)
                } else {
                    strings.countdownMinFmt(minutesLeft)
                }
                "${if (isThai) entry.key.thLabel else entry.key.enLabel} $left"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MuslimAutoColors.AccentCyan,
            textAlign = TextAlign.Center
        )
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

/** Temperature, dust and humidity side by side. */
@Composable
internal fun WeatherCells(ambient: AmbientDashboardState, strings: AppStrings, isThai: Boolean) {
    val level = ambient.airQualityLevel()
    val dust = when (level) {
        AirQualityLevel.GOOD -> MuslimAutoColors.StatusGreen
        AirQualityLevel.MODERATE -> MuslimAutoColors.StatusAmber
        AirQualityLevel.UNKNOWN -> MuslimAutoColors.TextSecondary
        else -> MuslimAutoColors.StatusRed
    }
    val temperature = ambient.temperatureC?.let { "${it.roundToInt()}°" } ?: "--°"
    val condition = AmbientDashboardRepository.weatherConditionLabel(ambient.weatherCode, isThai)
    val dustValue = ambient.pm25?.roundToInt()?.toString() ?: "--"
    // Where it was measured is on the page of all readings; only an estimate is marked here.
    val estimate = ambient.pm25 != null && ambient.airStation == null
    // The level is written as well as coloured, on its own line: the longer ones do not fit beside the dot.
    val dustLevel = (if (isThai) level.thLabel else level.enLabel) +
        if (estimate) { if (isThai) " (ประมาณ)" else " (estimate)" } else ""
    val humidity = ambient.humidityPercent?.let { "$it%" } ?: "--"

    Column {
        HorizontalDivider(color = MuslimAutoColors.BorderSubtle)
        // A third of the width breaks words once the text is large, so they stand one under another.
        if (LocalDensity.current.fontScale > 1.3f) {
            WeatherCell(temperature, condition, Modifier.fillMaxWidth())
            WeatherCell(dustValue, "PM2.5", Modifier.fillMaxWidth(), dot = dust, unit = DUST_UNIT, detail = dustLevel)
            WeatherCell(humidity, strings.humidityLabel, Modifier.fillMaxWidth())
        } else {
            Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                val third = Modifier.weight(1f).fillMaxHeight()
                WeatherCell(temperature, condition, third)
                VerticalDivider(color = MuslimAutoColors.BorderSubtle)
                WeatherCell(dustValue, "PM2.5", third, dot = dust, unit = DUST_UNIT, detail = dustLevel)
                VerticalDivider(color = MuslimAutoColors.BorderSubtle)
                WeatherCell(humidity, strings.humidityLabel, third)
            }
        }
        HorizontalDivider(color = MuslimAutoColors.BorderSubtle)
    }
}

private const val DUST_UNIT = "µg/m³"

@Composable
private fun WeatherCell(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    dot: Color? = null,
    unit: String? = null,
    detail: String? = null
) {
    Column(
        modifier = modifier
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = value,
                modifier = Modifier.alignByBaseline(),
                style = figureStyle(28),
                color = MuslimAutoColors.TextPrimary
            )
            // Beside the figure, so that it is not taken for an air quality index.
            if (unit != null) {
                Text(
                    text = unit,
                    modifier = Modifier.alignByBaseline(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MuslimAutoColors.TextSecondary
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (dot != null) {
                Canvas(modifier = Modifier.size(8.dp)) { drawCircle(dot) }
            }
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MuslimAutoColors.TextSecondary,
                textAlign = TextAlign.Center
            )
        }
        if (detail != null) {
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = MuslimAutoColors.TextSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * Where the times, the weather and the searches are for. Pressing the place finds it again.
 * Home passes [onMoreClick] and shares the line with the way to all the readings.
 */
@Composable
internal fun PlaceLine(
    ambient: AmbientDashboardState,
    strings: AppStrings,
    isThai: Boolean,
    onLocationClick: () -> Unit,
    onRefreshClick: () -> Unit,
    onMoreClick: (() -> Unit)? = null
) {
    val compact = onMoreClick != null
    // Large text leaves no room beside the place, so the button goes under it.
    val below = LocalDensity.current.fontScale > 1.3f
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (compact) Arrangement.Start else Arrangement.Center
            ) {
                PlaceName(ambient, strings, isThai, compact, Modifier.weight(1f, fill = false), onLocationClick)
                RefreshPlaceButton(ambient.isLoading, strings.reloadLabel, onRefreshClick)
            }
            if (onMoreClick != null && !below) MoreReadingsButton(isThai, onMoreClick)
        }
        if (onMoreClick != null && below) {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                MoreReadingsButton(isThai, onMoreClick)
            }
        }
    }
}

@Composable
private fun PlaceName(
    ambient: AmbientDashboardState,
    strings: AppStrings,
    isThai: Boolean,
    compact: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clickable(
                role = Role.Button,
                onClickLabel = if (isThai) "ใช้ตำแหน่งปัจจุบัน" else "Use current location",
                onClick = onClick
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        val isGps = ambient.locationSource == LocationSourceKind.GPS
        Icon(
            imageVector = Icons.Rounded.LocationOn,
            contentDescription = null,
            tint = if (isGps) MuslimAutoColors.StatusGreen else MuslimAutoColors.TextSecondary,
            modifier = Modifier.size(16.dp)
        )
        Column(modifier = Modifier.weight(1f, fill = false)) {
            Text(
                text = ambient.locationLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = MuslimAutoColors.TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            val sub = when {
                !ambient.hasLocationPermission -> strings.enableGpsHint
                // On one line with the button, a found position needs no second line.
                compact && isGps -> ""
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
        }
    }
}

@Composable
private fun RefreshPlaceButton(isLoading: Boolean, label: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(48.dp)) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = MuslimAutoColors.AccentCyan
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = label,
                tint = MuslimAutoColors.AccentCyan,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun MoreReadingsButton(isThai: Boolean, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        modifier = Modifier.heightIn(min = 48.dp),
        contentPadding = PaddingValues(start = 8.dp)
    ) {
        Text(
            text = if (isThai) "อากาศทั้งหมด" else "All readings",
            style = MaterialTheme.typography.bodyMedium,
            color = MuslimAutoColors.AccentCyan
        )
        Icon(
            Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = MuslimAutoColors.AccentCyan,
            modifier = Modifier.size(20.dp)
        )
    }
}

/** The days left until Ramadan, or which day of it this is. */
@Composable
internal fun RamadanRow(status: RamadanStatus, isThai: Boolean) {
    val figure: Int
    val title: String
    val detail: String
    when (status) {
        is RamadanStatus.Ahead -> {
            figure = status.days
            title = if (isThai) "วัน ถึงเดือนเราะมะฎอน" else if (status.days == 1) "day to Ramadan" else "days to Ramadan"
            val locale = if (isThai) Locale.forLanguageTag("th-TH") else Locale.ENGLISH
            val start = status.startsOn.format(DateTimeFormatter.ofPattern("EEE d MMM yyyy", locale))
            detail = if (isThai) {
                "คาดว่าเริ่ม $start ขึ้นกับการดูดวงจันทร์"
            } else {
                "Expected $start, subject to the moon sighting"
            }
        }
        is RamadanStatus.During -> {
            figure = status.day
            title = if (isThai) "เราะมะฎอน วันนี้เป็นวันที่ ${status.day}" else "Day ${status.day} of Ramadan"
            detail = if (isThai) {
                "อีกประมาณ ${status.daysToEid} วันถึงวันอีด"
            } else {
                "About ${status.daysToEid} days to Eid"
            }
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            // Read as one sentence, the figure first.
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(text = "$figure", style = figureStyle(40), color = MuslimAutoColors.AccentCyan)
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, color = MuslimAutoColors.TextPrimary)
            Text(text = detail, style = MaterialTheme.typography.bodySmall, color = MuslimAutoColors.TextSecondary)
        }
    }
}
