package com.ruchdir.muslimauto.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ruchdir.muslimauto.home.AmbientDashboardRepository
import com.ruchdir.muslimauto.home.AmbientDashboardState
import com.ruchdir.muslimauto.home.Pollutant
import com.ruchdir.muslimauto.home.usAqiFromPm25
import com.ruchdir.muslimauto.ui.theme.MuslimAutoColors
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/** One line of the page: what it is, and what it reads. */
internal data class Reading(val label: String, val value: String)

internal fun weatherReadings(ambient: AmbientDashboardState, isThai: Boolean): List<Reading> {
    fun t(th: String, en: String) = if (isThai) th else en
    fun degrees(value: Double) = "${value.roundToInt()}°C"
    fun speed(value: Double) = "${value.roundToInt()} ${t("กม./ชม.", "km/h")}"
    val detail = ambient.weatherDetail
    val temperature = ambient.temperatureC ?: return emptyList()
    return listOfNotNull(
        Reading(t("สภาพอากาศ", "Conditions"), AmbientDashboardRepository.weatherConditionLabel(ambient.weatherCode, isThai)),
        Reading(t("อุณหภูมิ", "Temperature"), degrees(temperature)),
        ambient.feelsLikeC?.let { Reading(t("รู้สึกเหมือน", "Feels like"), degrees(it)) },
        ambient.tempHighC?.let { Reading(t("สูงสุดวันนี้", "High today"), degrees(it)) },
        ambient.tempLowC?.let { Reading(t("ต่ำสุดวันนี้", "Low today"), degrees(it)) },
        ambient.humidityPercent?.let { Reading(t("ความชื้น", "Humidity"), "$it%") },
        detail?.dewPointC?.let { Reading(t("จุดน้ำค้าง", "Dew point"), degrees(it)) },
        ambient.windKmh?.let { wind ->
            val from = detail?.windDirectionDeg?.let { " ${t("จากทิศ", "from the ")}${compassName(it, isThai)}" }.orEmpty()
            Reading(t("ลม", "Wind"), speed(wind) + from)
        },
        detail?.gustKmh?.let { Reading(t("ลมกระโชก", "Gusts"), speed(it)) },
        detail?.rainMm?.let { Reading(t("ฝนตอนนี้", "Rain now"), "${trim(it)} ${t("มม.", "mm")}") },
        detail?.rainChancePercent?.let { Reading(t("โอกาสฝนวันนี้", "Chance of rain today"), "$it%") },
        detail?.uvMax?.let { Reading(t("ดัชนี UV สูงสุดวันนี้", "Highest UV index today"), "${it.roundToInt()} ${uvWord(it, isThai)}") },
        detail?.pressureHpa?.let { Reading(t("ความกดอากาศ", "Pressure"), "${it.roundToInt()} hPa") },
        detail?.cloudPercent?.let { Reading(t("เมฆ", "Cloud cover"), "$it%") },
        detail?.visibilityM?.let { Reading(t("ทัศนวิสัย", "Visibility"), "${(it / 1000).roundToInt()} ${t("กม.", "km")}") }
    )
}

/** What the nearest station measured; empty where there is none. */
internal fun stationReadings(ambient: AmbientDashboardState, isThai: Boolean): List<Reading> {
    fun t(th: String, en: String) = if (isThai) th else en
    val station = ambient.airStation ?: return emptyList()
    val latest = ambient.pm25?.takeIf { !station.isDayMean }
    return listOfNotNull(
        latest?.let { Reading(t("PM2.5 ชั่วโมงล่าสุด", "PM2.5, latest hour"), "${it.roundToInt()} µg/m³") },
        station.dayMean?.let { Reading(t("PM2.5 เฉลี่ย 24 ชม.", "PM2.5, 24 h average"), "${it.roundToInt()} µg/m³") },
        latest?.let {
            Reading(t("US AQI (ชั่วโมงล่าสุด)", "US AQI (latest hour)"), usAqiFromPm25(it).toString())
        },
        station.thaiAqi?.let { Reading(t("AQI ไทย", "Thai AQI"), it.toString()) }
    ) + Pollutant.entries.mapNotNull { gas ->
        station.gases[gas]?.let { Reading(if (isThai) gas.thName else gas.enName, "${trim(it)} ${gas.stationUnit}") }
    }
}

/** The model's estimates for whatever no station has measured. */
internal fun modelReadings(ambient: AmbientDashboardState, isThai: Boolean): List<Reading> {
    val station = ambient.airStation
    val dust = if (station != null) emptyList() else listOfNotNull(
        ambient.pm25?.let { Reading("PM2.5", "${it.roundToInt()} µg/m³") },
        ambient.usAqi?.let { Reading("US AQI", it.toString()) }
    )
    return dust + Pollutant.entries.filter { it !in station?.gases.orEmpty() }.mapNotNull { gas ->
        ambient.modelGases[gas]?.let { Reading(if (isThai) gas.thName else gas.enName, "${trim(it)} µg/m³") }
    }
}

private fun trim(value: Double): String =
    if (value >= 10 || value == value.roundToInt().toDouble()) value.roundToInt().toString()
    else String.format(Locale.US, "%.1f", value)

internal fun compassName(degrees: Double, isThai: Boolean): String {
    val th = listOf("เหนือ", "ตะวันออกเฉียงเหนือ", "ตะวันออก", "ตะวันออกเฉียงใต้", "ใต้", "ตะวันตกเฉียงใต้", "ตะวันตก", "ตะวันตกเฉียงเหนือ")
    val en = listOf("north", "north-east", "east", "south-east", "south", "south-west", "west", "north-west")
    val index = ((degrees / 45).roundToInt() % 8 + 8) % 8
    return (if (isThai) th else en)[index]
}

private fun uvWord(uv: Double, isThai: Boolean): String = when (uv.roundToInt()) {
    in 0..2 -> if (isThai) "ต่ำ" else "low"
    in 3..5 -> if (isThai) "ปานกลาง" else "moderate"
    in 6..7 -> if (isThai) "สูง" else "high"
    in 8..10 -> if (isThai) "สูงมาก" else "very high"
    else -> if (isThai) "อันตราย" else "extreme"
}

@Composable
internal fun AirWeatherPage(ambient: AmbientDashboardState, isThai: Boolean, onClose: () -> Unit) {
    fun t(th: String, en: String) = if (isThai) th else en
    Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = t("กลับ", "Back"),
                    tint = MuslimAutoColors.TextPrimary
                )
            }
            Text(
                text = t("อากาศและฝุ่น", "Weather and air"),
                modifier = Modifier.weight(1f).semantics { heading() }.padding(vertical = 12.dp, horizontal = 4.dp),
                style = MaterialTheme.typography.titleLarge,
                color = MuslimAutoColors.TextPrimary
            )
        }
        HorizontalDivider(color = MuslimAutoColors.BorderSubtle)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Note(ambient.locationLabel)

            val weather = weatherReadings(ambient, isThai)
            HomeSection(title = t("อากาศตอนนี้", "Weather now")) {
                if (weather.isEmpty()) {
                    Note(t("ยังไม่มีข้อมูล", "No data yet"))
                } else {
                    weather.forEach { ReadingLine(it) }
                    Note(t("ค่าจากแบบจำลองของ Open-Meteo", "From Open-Meteo's model"))
                }
            }

            ambient.airStation?.let { station ->
                HomeSection(title = t("วัดจากสถานี", "Measured at a station")) {
                    val away = station.distanceKm?.let {
                        t("ห่าง ${String.format(Locale.US, "%.1f", it)} กม. ", "${String.format(Locale.US, "%.1f", it)} km away, ")
                    }.orEmpty()
                    val time = station.time.format(DateTimeFormatter.ofPattern("HH:mm", Locale.US))
                    Note(if (isThai) station.nameTh else station.nameEn)
                    Note(away + t("วัดเมื่อ $time น.", "measured at $time"))
                    stationReadings(ambient, isThai).forEach { ReadingLine(it) }
                    Note(t("ข้อมูลจาก Air4Thai กรมควบคุมมลพิษ", "Data from Air4Thai, Pollution Control Department"))
                }
            }

            val model = modelReadings(ambient, isThai)
            if (model.isNotEmpty()) {
                HomeSection(title = t("ค่าประมาณ", "Estimates")) {
                    model.forEach { ReadingLine(it) }
                    Note(t("ไม่ได้วัดจริง เป็นแบบจำลอง CAMS จาก Open-Meteo", "Not measured: the CAMS model, from Open-Meteo"))
                }
            }
        }
    }
}

@Composable
private fun ReadingLine(reading: Reading) {
    Row(
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = reading.label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            color = MuslimAutoColors.TextSecondary
        )
        Text(
            text = reading.value,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            color = MuslimAutoColors.TextPrimary,
            textAlign = TextAlign.End
        )
    }
}

@Composable
private fun Note(text: String) {
    Text(
        text = text,
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        style = MaterialTheme.typography.bodySmall,
        color = MuslimAutoColors.TextSecondary
    )
}
