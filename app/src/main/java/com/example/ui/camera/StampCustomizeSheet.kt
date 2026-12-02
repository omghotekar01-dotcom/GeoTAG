package com.example.ui.camera

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.CoordFormat
import com.example.model.MapTileStyle
import com.example.model.StampConfig
import com.example.model.StampPosition
import com.example.model.StampStyle
import com.example.ui.components.TerraStampLogo
import com.example.ui.theme.AmberSignal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StampCustomizeSheet(
    stampConfig: StampConfig,
    onDismiss: () -> Unit,
    onUpdateConfig: ((StampConfig) -> StampConfig) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var tagDraft by remember(stampConfig.groupTag) { mutableStateOf(stampConfig.groupTag) }
    var noteDraft by remember(stampConfig.customNote) { mutableStateOf(stampConfig.customNote) }
    val presetTags = listOf("Field Log", "Site Survey", "Travel", "Delivery", "Inspection")

    ModalBottomSheet(
        onDismissRequest = {
            onUpdateConfig { it.copy(groupTag = tagDraft.trim(), customNote = noteDraft.trim()) }
            onDismiss()
        },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "GPS Stamp Studio",
                    style = MaterialTheme.typography.titleLarge
                )
                TerraStampLogo(subtitle = null, compact = true, darkSurface = false)
            }

            // Stamp Template Style Picker (including Map + Scene PiP)
            Text("Stamp Layout Template", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StampStyle.entries.forEach { style ->
                    FilterChip(
                        selected = stampConfig.stampStyle == style,
                        onClick = { onUpdateConfig { it.copy(stampStyle = style) } },
                        label = { Text(style.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }
            }

            // Map Tile Visual Style Picker
            Text("Map Tile Style", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MapTileStyle.entries.forEach { tileStyle ->
                    FilterChip(
                        selected = stampConfig.mapTileStyle == tileStyle,
                        onClick = { onUpdateConfig { it.copy(mapTileStyle = tileStyle) } },
                        label = { Text(tileStyle.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.secondary
                        )
                    )
                }
            }

            // Position + Coordinate Format
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Position", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StampPosition.entries.forEach { pos ->
                            FilterChip(
                                selected = stampConfig.stampPosition == pos,
                                onClick = { onUpdateConfig { it.copy(stampPosition = pos) } },
                                label = { Text(pos.label) }
                            )
                        }
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Coord Format", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CoordFormat.entries.forEach { fmt ->
                            FilterChip(
                                selected = stampConfig.coordFormat == fmt,
                                onClick = { onUpdateConfig { it.copy(coordFormat = fmt) } },
                                label = { Text(fmt.label) }
                            )
                        }
                    }
                }
            }

            // Stamp Card Opacity
            Column {
                Text(
                    text = "Stamp Opacity (${(stampConfig.stampAlpha * 100).toInt()}%)",
                    style = MaterialTheme.typography.labelLarge
                )
                Slider(
                    value = stampConfig.stampAlpha,
                    onValueChange = { alpha -> onUpdateConfig { it.copy(stampAlpha = alpha) } },
                    valueRange = 0.45f..0.95f,
                    colors = SliderDefaults.colors(thumbColor = AmberSignal, activeTrackColor = AmberSignal)
                )
            }

            OutlinedTextField(
                value = tagDraft,
                onValueChange = {
                    tagDraft = it
                    onUpdateConfig { cfg -> cfg.copy(groupTag = it) }
                },
                label = { Text("Project / Group Tag") },
                placeholder = { Text("e.g., Site Survey, Field Team A") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("group_tag_input")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                presetTags.forEach { preset ->
                    val selected = tagDraft.equals(preset, ignoreCase = true)
                    FilterChip(
                        selected = selected,
                        onClick = {
                            val next = if (selected) "" else preset
                            tagDraft = next
                            onUpdateConfig { it.copy(groupTag = next) }
                        },
                        label = { Text(preset) }
                    )
                }
            }

            OutlinedTextField(
                value = noteDraft,
                onValueChange = {
                    noteDraft = it
                    onUpdateConfig { cfg -> cfg.copy(customNote = it) }
                },
                label = { Text("Custom Stamp Note / Caption") },
                placeholder = { Text("e.g., North Gate Pillar #3") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("custom_note_input")
            )

            StampToggleRow("Show GPS Overlay on Photos", stampConfig.overlayEnabled) { checked ->
                onUpdateConfig { it.copy(overlayEnabled = checked) }
            }
            StampToggleRow("Show TerraStamp Logo", stampConfig.showBrandLogo) { checked ->
                onUpdateConfig { it.copy(showBrandLogo = checked) }
            }
            StampToggleRow("Mini Map Tile", stampConfig.showMiniMap) { checked ->
                onUpdateConfig { it.copy(showMiniMap = checked) }
            }
            StampToggleRow("Street Address", stampConfig.showAddress) { checked ->
                onUpdateConfig { it.copy(showAddress = checked) }
            }
            StampToggleRow("Latitude & Longitude", stampConfig.showCoordinates) { checked ->
                onUpdateConfig { it.copy(showCoordinates = checked) }
            }
            StampToggleRow("Altitude & Accuracy", stampConfig.showAltitudeAccuracy) { checked ->
                onUpdateConfig { it.copy(showAltitudeAccuracy = checked) }
            }
            StampToggleRow("Compass Heading", stampConfig.showCompass) { checked ->
                onUpdateConfig { it.copy(showCompass = checked) }
            }
            StampToggleRow("Date & Timestamp", stampConfig.showTimestamp) { checked ->
                onUpdateConfig { it.copy(showTimestamp = checked) }
            }
        }
    }
}

@Composable
private fun StampToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 6.dp, horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyLarge)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedTrackColor = AmberSignal)
        )
    }
}
