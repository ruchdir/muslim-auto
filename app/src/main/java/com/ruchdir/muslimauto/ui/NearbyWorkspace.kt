package com.ruchdir.muslimauto.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ruchdir.muslimauto.home.AmbientDashboardRepository
import com.ruchdir.muslimauto.home.NearbyPlaceCategory
import com.ruchdir.muslimauto.home.NearbyPlaceItem
import com.ruchdir.muslimauto.home.NearbyPlacesRepository
import com.ruchdir.muslimauto.home.nearbySearchFailed
import com.ruchdir.muslimauto.state.AppStrings
import com.ruchdir.muslimauto.ui.theme.MuslimAutoColors
import kotlinx.coroutines.launch

/** The nearby tab: mosques or halal food around where this is, nearest first. */
@Composable
internal fun NearbyWorkspace(
    strings: AppStrings,
    isThai: Boolean,
    onLocationClick: () -> Unit,
    onRefreshClick: () -> Unit,
    topBarEnd: @Composable () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ambient by AmbientDashboardRepository.state.collectAsStateWithLifecycle()
    val nearby by NearbyPlacesRepository.state.collectAsStateWithLifecycle()
    val category = nearby.activeCategory
    val items = nearby.activeItems

    // Search as the tab opens, and again for another kind or another place.
    LaunchedEffect(category, ambient.latitude, ambient.longitude) {
        NearbyPlacesRepository.searchNearby(category, ambient.latitude, ambient.longitude)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        PhoneTopBar(title = if (isThai) "สถานที่ใกล้ตัว" else "Nearby places", actions = topBarEnd)
        PlaceLine(ambient, strings, isThai, onLocationClick, onRefreshClick)
        CategoryChoice(
            selected = category,
            isThai = isThai,
            onSelect = NearbyPlacesRepository::selectCategory
        )
        LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f)) {
            if (items.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val failed = !nearby.errorMessage.isNullOrBlank()
                        if (nearby.isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                strokeWidth = 2.dp,
                                color = MuslimAutoColors.AccentCyan
                            )
                        }
                        Text(
                            text = when {
                                nearby.isLoading -> if (isThai) "กำลังค้นหาใกล้ตำแหน่งนี้" else "Searching around here"
                                failed -> nearbySearchFailed(isThai)
                                isThai -> "ไม่พบในรัศมีใกล้เคียง ลองค้นใน Google Maps"
                                else -> "Nothing found nearby. Try Google Maps."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MuslimAutoColors.TextSecondary,
                            textAlign = TextAlign.Center
                        )
                        if (failed && !nearby.isLoading) {
                            TextButton(
                                onClick = {
                                    scope.launch {
                                        NearbyPlacesRepository.searchNearby(
                                            category,
                                            ambient.latitude,
                                            ambient.longitude,
                                            forceRefresh = true
                                        )
                                    }
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) { Text(if (isThai) "ลองใหม่" else "Try again") }
                        }
                    }
                }
            }
            items(items, key = { it.id }) { place ->
                PlaceRow(place, isThai) { NearbyPlacesRepository.launchPhoneNavigation(context, place) }
            }
            item {
                OutlinedButton(
                    onClick = { NearbyPlacesRepository.launchPhoneQuickSearch(context, category, isThai) },
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, MuslimAutoColors.AccentCyan),
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp).heightIn(min = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Map,
                        contentDescription = null,
                        tint = MuslimAutoColors.AccentCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isThai) "ค้นใน Google Maps" else "Search in Google Maps",
                        color = MuslimAutoColors.AccentCyan
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryChoice(
    selected: NearbyPlaceCategory,
    isThai: Boolean,
    onSelect: (NearbyPlaceCategory) -> Unit
) {
    val shape = RoundedCornerShape(8.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .clip(shape)
            .border(1.dp, MuslimAutoColors.Outline, shape)
            .selectableGroup()
    ) {
        NearbyPlaceCategory.entries.forEach { category ->
            val isSelected = category == selected
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .background(if (isSelected) MuslimAutoColors.AccentCyan else Color.Transparent)
                    .selectable(selected = isSelected, role = Role.Tab, onClick = { onSelect(category) })
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = when (category) {
                        NearbyPlaceCategory.MOSQUE -> if (isThai) "มัสยิด" else "Mosques"
                        NearbyPlaceCategory.HALAL_FOOD -> if (isThai) "อาหารฮาลาล" else "Halal food"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isSelected) MuslimAutoColors.OnAccent else MuslimAutoColors.TextSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun PlaceRow(place: NearbyPlaceItem, isThai: Boolean, onNavigate: () -> Unit) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 72.dp)
                .clickable(
                    role = Role.Button,
                    onClickLabel = if (isThai) "นำทาง" else "Navigate",
                    onClick = onNavigate
                )
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = place.formattedDistance(isThai),
                modifier = Modifier.widthIn(min = 60.dp),
                style = MaterialTheme.typography.titleSmall,
                color = MuslimAutoColors.AccentCyan
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = place.name,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MuslimAutoColors.TextPrimary
                )
                if (place.subtitle.isNotBlank()) {
                    Text(
                        text = place.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MuslimAutoColors.TextSecondary
                    )
                }
            }
            Icon(
                imageVector = Icons.Rounded.Navigation,
                contentDescription = null,
                tint = MuslimAutoColors.AccentCyan,
                modifier = Modifier.size(22.dp)
            )
        }
        HorizontalDivider(color = MuslimAutoColors.BorderSubtle)
    }
}
