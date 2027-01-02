package com.ruchdir.muslimauto.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ruchdir.muslimauto.home.AmbientDashboardRepository
import com.ruchdir.muslimauto.home.HeadingSource
import com.ruchdir.muslimauto.home.QiblaHeadingTracker
import com.ruchdir.muslimauto.state.AppStrings
import com.ruchdir.muslimauto.ui.theme.CormorantFontFamily
import com.ruchdir.muslimauto.ui.theme.MuslimAutoColors
import com.ruchdir.muslimauto.ui.theme.TavirajFontFamily
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** Within this many degrees the phone counts as facing the Qibla. */
private const val ALIGNED_DEGREES = 8

/** The Qibla tab: which way to turn, on a compass that keeps the top of the phone at the top. */
@Composable
internal fun QiblaWorkspace(
    strings: AppStrings,
    isThai: Boolean,
    onLocationClick: () -> Unit,
    onRefreshClick: () -> Unit,
    topBarEnd: @Composable () -> Unit
) {
    val context = LocalContext.current
    val ambient by AmbientDashboardRepository.state.collectAsStateWithLifecycle()
    val heading by QiblaHeadingTracker.state.collectAsStateWithLifecycle()

    // The sensor and GPS run only while this tab is in front.
    LifecycleResumeEffect(Unit) {
        QiblaHeadingTracker.start(context)
        onPauseOrDispose { QiblaHeadingTracker.stop() }
    }

    val bearing = remember(ambient.latitude, ambient.longitude) {
        AmbientDashboardRepository.computeQiblaBearingDegrees(ambient.latitude, ambient.longitude)
    }
    val distanceKm = remember(ambient.latitude, ambient.longitude) {
        QiblaHeadingTracker.distanceToKaabaKm(ambient.latitude, ambient.longitude)
    }
    val turn = QiblaHeadingTracker.signedTurnAngle(bearing, heading.headingDegrees)
    val aligned = abs(turn) <= ALIGNED_DEGREES
    val guidance = when {
        aligned -> if (isThai) "ตรงทิศกิบลัตแล้ว" else "Facing the Qibla"
        turn < 0 -> if (isThai) "หมุนไปทางซ้าย ${abs(turn)}°" else "Turn left ${abs(turn)}°"
        else -> if (isThai) "หมุนไปทางขวา $turn°" else "Turn right $turn°"
    }

    Column(modifier = Modifier.fillMaxSize()) {
        PhoneTopBar(title = if (isThai) "กิบลัต" else "Qibla", actions = topBarEnd)
        Column(
            modifier = Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PlaceLine(ambient, strings, isThai, onLocationClick, onRefreshClick)
            Text(
                text = guidance,
                // Said aloud when the Qibla is reached, not at every degree on the way.
                modifier = Modifier.semantics { if (aligned) liveRegion = LiveRegionMode.Polite },
                style = TextStyle(
                    fontFamily = TavirajFontFamily,
                    fontWeight = FontWeight.Light,
                    fontSize = 24.sp,
                    lineHeight = 36.sp
                ),
                color = if (aligned) MuslimAutoColors.StatusGreen else MuslimAutoColors.AccentCyan,
                textAlign = TextAlign.Center
            )
            CompassRose(
                heading = heading.headingDegrees,
                turn = turn,
                aligned = aligned,
                isThai = isThai,
                modifier = Modifier.widthIn(max = 340.dp).fillMaxWidth().aspectRatio(1f)
            )
            Text(
                text = "$bearing°",
                style = TextStyle(
                    fontFamily = CormorantFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 52.sp,
                    lineHeight = 56.sp,
                    fontFeatureSettings = "lnum"
                ),
                color = MuslimAutoColors.TextPrimary
            )
            val distance = String.format(Locale.US, "%,d", distanceKm)
            Note(if (isThai) "จากทิศเหนือ · ห่างมักกะฮ์ประมาณ $distance กม." else "From north · about $distance km to Makkah")
            Note(
                when {
                    heading.source == HeadingSource.MANUAL_CAR_HEADING ->
                        if (isThai) "กำลังใช้ทิศที่เลือกเอง" else "Using the direction you chose"
                    heading.source == HeadingSource.GPS_CAR_COURSE ->
                        if (isThai) "อ้างอิงจากทิศที่รถวิ่ง (GPS)" else "Following the car's course (GPS)"
                    !heading.hasCompassSensor ->
                        if (isThai) "มือถือนี้ไม่มีเข็มทิศ เลือกทิศที่หันอยู่ด้านล่าง"
                        else "This phone has no compass. Choose the way you face below."
                    else ->
                        if (isThai) "ถือมือถือราบกับพื้น ให้ห่างจากโลหะและแม่เหล็ก"
                        else "Hold the phone flat, away from metal and magnets"
                }
            )
            // For a parked car, whose steel can mislead the compass.
            Note(if (isThai) "เข็มทิศเพี้ยน? บอกทิศที่ด้านบนมือถือหันอยู่" else "Compass wrong? Say which way the top of the phone faces")
            UnderlinedChoices(
                choices = listOf(null, 0f, 90f, 180f, 270f),
                selected = heading.manualHeadingDegrees,
                label = { degrees ->
                    when (degrees) {
                        null -> if (isThai) "อัตโนมัติ" else "Auto"
                        0f -> if (isThai) "เหนือ" else "North"
                        90f -> if (isThai) "ตะวันออก" else "East"
                        180f -> if (isThai) "ใต้" else "South"
                        else -> if (isThai) "ตะวันตก" else "West"
                    }
                },
                onSelect = QiblaHeadingTracker::setManualHeading
            )
            Row {
                listOf(-15f, 15f).forEach { step ->
                    val spoken = if (step < 0) {
                        if (isThai) "ปรับซ้าย 15 องศา" else "Adjust 15 degrees left"
                    } else {
                        if (isThai) "ปรับขวา 15 องศา" else "Adjust 15 degrees right"
                    }
                    TextButton(
                        onClick = { QiblaHeadingTracker.nudgeManualHeading(step) },
                        modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = spoken }
                    ) { Text(if (step < 0) "-15°" else "+15°") }
                }
            }
        }
    }
}

@Composable
private fun Note(text: String) {
    Text(
        text = text,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        style = MaterialTheme.typography.bodySmall,
        color = MuslimAutoColors.TextSecondary,
        textAlign = TextAlign.Center
    )
}

/** The four points turn under a fixed pointer; the Kaaba sits where the Qibla is from here. */
@Composable
private fun CompassRose(heading: Float, turn: Int, aligned: Boolean, isThai: Boolean, modifier: Modifier) {
    val brass = MuslimAutoColors.AccentCyan
    val reached = MuslimAutoColors.StatusGreen
    val minor = MuslimAutoColors.Outline
    val track = MuslimAutoColors.BorderSubtle
    val mark = MuslimAutoColors.TextPrimary
    val canvasColor = MuslimAutoColors.Canvas
    val labelStyle = MaterialTheme.typography.bodyMedium.copy(color = MuslimAutoColors.TextSecondary)
    val measurer = rememberTextMeasurer()
    val points = if (isThai) listOf("เหนือ", "ออก", "ใต้", "ตก") else listOf("N", "E", "S", "W")

    // The words above say which way to turn, so the drawing is not read out.
    Canvas(modifier = modifier.clearAndSetSemantics {}) {
        val r = size.minDimension / 2f - 36.dp.toPx()
        if (r <= 0f) return@Canvas
        fun at(degrees: Float, radius: Float): Offset {
            val radians = Math.toRadians(degrees - 90.0)
            return Offset(center.x + radius * cos(radians).toFloat(), center.y + radius * sin(radians).toFloat())
        }
        drawCircle(color = track, radius = r, style = Stroke(1.dp.toPx()))
        for (step in 0 until 72) {
            val degrees = step * 5f - heading
            val quarter = step % 18 == 0
            val sixth = step % 6 == 0
            val length = when {
                quarter -> 16.dp
                sixth -> 10.dp
                else -> 6.dp
            }.toPx()
            drawLine(
                color = if (sixth) brass else minor,
                start = at(degrees, r - length),
                end = at(degrees, r),
                strokeWidth = (if (quarter) 2.dp else 1.dp).toPx()
            )
        }
        points.forEachIndexed { index, point ->
            val text = measurer.measure(point, labelStyle)
            val where = at(index * 90f - heading, r - 34.dp.toPx())
            drawText(text, topLeft = Offset(where.x - text.size.width / 2f, where.y - text.size.height / 2f))
        }
        // Where the top of the phone points.
        val tip = at(0f, r + 4.dp.toPx())
        drawPath(
            Path().apply {
                moveTo(tip.x, tip.y)
                lineTo(tip.x - 9.dp.toPx(), tip.y - 16.dp.toPx())
                lineTo(tip.x + 9.dp.toPx(), tip.y - 16.dp.toPx())
                close()
            },
            color = mark
        )
        val qibla = if (aligned) reached else brass
        val angle = turn.toFloat()
        drawLine(qibla, center, at(angle, r - 2.dp.toPx()), strokeWidth = 4.dp.toPx(), cap = StrokeCap.Round)
        // The Kaaba with its band, outside the ring; on the line, and clear of the pointer.
        val kaaba = at(angle, r + 22.dp.toPx())
        val half = 12.dp.toPx()
        drawRect(qibla, Offset(kaaba.x - half, kaaba.y - half), Size(half * 2, half * 2))
        drawRect(canvasColor, Offset(kaaba.x - half, kaaba.y - half * 0.45f), Size(half * 2, 2.5.dp.toPx()))
        drawCircle(color = mark, radius = 7.dp.toPx())
    }
}
