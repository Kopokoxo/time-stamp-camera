package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.res.painterResource
import com.example.R
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CameraAspectRatio
import com.example.model.CoordFormat
import com.example.model.DateFormatOption
import com.example.model.FlashOption
import com.example.model.GpsTelemetry
import com.example.model.MapSize
import com.example.model.MapStyle
import com.example.model.StampColorOption
import com.example.model.StampConfig
import com.example.model.WatermarkBackdrop
import com.example.model.WatermarkPosition
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.SlateOutline
import com.example.ui.theme.SlateSurfaceVariant
import com.example.ui.theme.SoftGray
import com.example.ui.theme.WatermarkFontOption
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomizeSheet(
    config: StampConfig,
    flashOption: FlashOption,
    telemetry: GpsTelemetry,
    mapBitmap: Bitmap?,
    isLoadingMap: Boolean,
    timestampMillis: Long,
    initialTab: Int,
    onConfigChange: ((StampConfig) -> StampConfig) -> Unit,
    onCycleFlash: () -> Unit,
    onOpenLocationDetail: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CharcoalSurface,
        contentColor = Color.White,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 6.dp)
                    .size(width = 40.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(SlateOutline)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Pengaturan",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White
                    )
                    Text(
                        text = "Kamera, font watermark, peta, kompas & index",
                        style = MaterialTheme.typography.bodySmall,
                        color = SoftGray
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_customize_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Tutup pengaturan",
                        tint = Color.White
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Live mini preview matching viewfinder
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF334155), Color(0xFF1E293B), Color(0xFF0F172A))
                        )
                    )
                    .border(1.dp, SlateOutline, RoundedCornerShape(16.dp))
                    .padding(8.dp)
            ) {
                WatermarkOverlay(
                    config = config,
                    telemetry = telemetry,
                    mapBitmap = mapBitmap,
                    isLoadingMap = isLoadingMap,
                    timestampMillis = timestampMillis,
                    compactPreview = true
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            val tabs = listOf(
                Triple("Font & Gaya", R.drawable.ic_font_download, 0),
                Triple("Peta & GPS", R.drawable.ic_map, 1),
                Triple("Kamera & Data", -1, 2)
            )
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = CharcoalSurface,
                contentColor = AmberGold,
                indicator = { tabPositions ->
                    if (selectedTab < tabPositions.size) {
                        TabRowDefaults.SecondaryIndicator(
                            modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                            color = AmberGold,
                            height = 2.5.dp
                        )
                    }
                }
            ) {
                tabs.forEach { (title, iconRes, idx) ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = {
                            Text(
                                text = title,
                                fontSize = 12.sp,
                                fontWeight = if (selectedTab == idx) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        icon = {
                            if (iconRes != -1) {
                                Icon(painterResource(iconRes), contentDescription = null, modifier = Modifier.size(18.dp))
                            } else {
                                Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                        },
                        selectedContentColor = AmberGold,
                        unselectedContentColor = SoftGray,
                        modifier = Modifier.testTag("customize_tab_$idx")
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(350.dp),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                when (selectedTab) {
                    0 -> item { FontAndStyleTab(config = config, onConfigChange = onConfigChange) }
                    1 -> item {
                        MapAndGpsTab(
                            config = config,
                            onConfigChange = onConfigChange,
                            onOpenLocationDetail = {
                                onDismiss()
                                onOpenLocationDetail()
                            }
                        )
                    }
                    2 -> item {
                        CameraAndDataTab(
                            config = config,
                            flashOption = flashOption,
                            onConfigChange = onConfigChange,
                            onCycleFlash = onCycleFlash
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FontAndStyleTab(
    config: StampConfig,
    onConfigChange: ((StampConfig) -> StampConfig) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SectionLabel("Pilih Font Watermark")
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(WatermarkFontOption.entries) { fontOption ->
                val selected = config.font == fontOption
                Surface(
                    onClick = { onConfigChange { it.copy(font = fontOption) } },
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) AmberGold.copy(alpha = 0.16f) else SlateSurfaceVariant,
                    border = androidx.compose.foundation.BorderStroke(
                        width = if (selected) 1.6.dp else 1.dp,
                        color = if (selected) AmberGold else SlateOutline
                    ),
                    modifier = Modifier.testTag("font_option_${fontOption.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "25 Des 09.20",
                            style = TextStyle(
                                fontFamily = fontOption.composeFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = if (selected) AmberGold else Color.White
                            )
                        )
                        Text(text = fontOption.label, style = MaterialTheme.typography.labelMedium, color = Color.White)
                        Text(text = fontOption.sampleTag, style = MaterialTheme.typography.bodySmall, color = SoftGray)
                    }
                }
            }
        }

        Column {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                SectionLabel("Ukuran Teks")
                Text("${(config.fontSizeScale * 100).roundToInt()}%", color = AmberGold, style = MaterialTheme.typography.labelMedium)
            }
            Slider(
                value = config.fontSizeScale,
                onValueChange = { v -> onConfigChange { it.copy(fontSizeScale = v) } },
                valueRange = 0.75f..1.40f,
                colors = SliderDefaults.colors(
                    thumbColor = AmberGold,
                    activeTrackColor = AmberGold,
                    inactiveTrackColor = SlateOutline
                ),
                modifier = Modifier.testTag("font_size_slider")
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SectionLabel("Warna Teks")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StampColorOption.entries.forEach { colorOpt ->
                    val selected = config.textColor == colorOpt
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { onConfigChange { it.copy(textColor = colorOpt) } }
                            .testTag("color_swatch_${colorOpt.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(colorOpt.composeColor)
                                .border(
                                    width = if (selected) 2.5.dp else 1.2.dp,
                                    color = if (selected) AmberGold else Color.White.copy(alpha = 0.35f),
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = colorOpt.label,
                                    tint = if (colorOpt == StampColorOption.DARK) Color.White else ObsidianBg,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SectionLabel("Gaya Latar Teks")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(WatermarkBackdrop.entries) { style ->
                    FilterChip(
                        selected = config.backdrop == style,
                        onClick = { onConfigChange { it.copy(backdrop = style) } },
                        label = { Text(style.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AmberGold.copy(alpha = 0.2f),
                            selectedLabelColor = AmberGold
                        )
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SectionLabel("Posisi Teks")
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WatermarkPosition.entries.take(2).forEach { pos ->
                    FilterChip(
                        selected = config.position == pos,
                        onClick = { onConfigChange { it.copy(position = pos) } },
                        label = { Text(pos.label, maxLines = 1) },
                        modifier = Modifier.weight(1f),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AmberGold.copy(alpha = 0.2f),
                            selectedLabelColor = AmberGold
                        )
                    )
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WatermarkPosition.entries.drop(2).forEach { pos ->
                    FilterChip(
                        selected = config.position == pos,
                        onClick = { onConfigChange { it.copy(position = pos) } },
                        label = { Text(pos.label, maxLines = 1) },
                        modifier = Modifier.weight(1f),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AmberGold.copy(alpha = 0.2f),
                            selectedLabelColor = AmberGold
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun MapAndGpsTab(
    config: StampConfig,
    onConfigChange: ((StampConfig) -> StampConfig) -> Unit,
    onOpenLocationDetail: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedButton(
            onClick = onOpenLocationDetail,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("open_location_from_settings")
        ) {
            Icon(painterResource(R.drawable.ic_my_location), contentDescription = null, tint = SkyCyan, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.size(8.dp))
            Text("Detail GPS & Buka Google Street View", color = Color.White)
        }

        ToggleRow("Kompas Bulat Atas", config.showCompassDial) { v ->
            onConfigChange { it.copy(showCompassDial = v) }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SectionLabel("Gaya Peta Mini")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(MapStyle.entries) { style ->
                    FilterChip(
                        selected = config.mapStyle == style,
                        onClick = { onConfigChange { it.copy(mapStyle = style) } },
                        label = { Text(style.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AmberGold.copy(alpha = 0.2f),
                            selectedLabelColor = AmberGold
                        )
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SectionLabel("Ukuran Peta")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MapSize.entries.forEach { size ->
                    FilterChip(
                        selected = config.mapSize == size,
                        onClick = { onConfigChange { it.copy(mapSize = size) } },
                        label = { Text(size.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AmberGold.copy(alpha = 0.2f),
                            selectedLabelColor = AmberGold
                        )
                    )
                }
            }
        }

        if (config.mapSize != MapSize.HIDDEN) {
            Column {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    SectionLabel("Transparansi Peta")
                    Text("${(config.mapAlpha * 100).roundToInt()}%", color = AmberGold, style = MaterialTheme.typography.labelMedium)
                }
                Slider(
                    value = config.mapAlpha,
                    onValueChange = { a -> onConfigChange { it.copy(mapAlpha = a) } },
                    valueRange = 0.35f..1.0f,
                    colors = SliderDefaults.colors(
                        thumbColor = AmberGold,
                        activeTrackColor = AmberGold,
                        inactiveTrackColor = SlateOutline
                    )
                )
            }
            Column {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    SectionLabel("Zoom Peta")
                    Text("z${config.mapZoom}", color = AmberGold, style = MaterialTheme.typography.labelMedium)
                }
                Slider(
                    value = config.mapZoom.toFloat(),
                    onValueChange = { z -> onConfigChange { it.copy(mapZoom = z.roundToInt()) } },
                    valueRange = 13f..18f,
                    steps = 4,
                    colors = SliderDefaults.colors(
                        thumbColor = AmberGold,
                        activeTrackColor = AmberGold,
                        inactiveTrackColor = SlateOutline
                    )
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SectionLabel("Format Koordinat")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CoordFormat.entries.forEach { fmt ->
                    FilterChip(
                        selected = config.coordFormat == fmt,
                        onClick = { onConfigChange { it.copy(coordFormat = fmt) } },
                        label = { Text(fmt.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AmberGold.copy(alpha = 0.2f),
                            selectedLabelColor = AmberGold
                        )
                    )
                }
            }
        }

        ToggleRow("Koordinat GPS", config.showCoordinates) { v -> onConfigChange { it.copy(showCoordinates = v) } }
        ToggleRow("Arah Derajat Kompas", config.showCompass) { v -> onConfigChange { it.copy(showCompass = v) } }
        ToggleRow("Alamat Lengkap Bertingkat", config.showAddress) { v -> onConfigChange { it.copy(showAddress = v) } }
        ToggleRow("Ketinggian (Altitude)", config.showAltitude) { v -> onConfigChange { it.copy(showAltitude = v) } }
        ToggleRow("Kecepatan (Speed)", config.showSpeed) { v -> onConfigChange { it.copy(showSpeed = v) } }
        ToggleRow("Akurasi (± meter)", config.showAccuracy) { v -> onConfigChange { it.copy(showAccuracy = v) } }
    }
}

@Composable
private fun CameraAndDataTab(
    config: StampConfig,
    flashOption: FlashOption,
    onConfigChange: ((StampConfig) -> StampConfig) -> Unit,
    onCycleFlash: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Camera Flash
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SectionLabel("Flash Kamera")
            FilterChip(
                selected = flashOption != FlashOption.OFF,
                onClick = onCycleFlash,
                label = { Text("Flash: ${flashOption.label}") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = AmberGold.copy(alpha = 0.2f),
                    selectedLabelColor = AmberGold
                ),
                modifier = Modifier.testTag("settings_flash_chip")
            )
        }

        // Aspect Ratio
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SectionLabel("Rasio Foto")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CameraAspectRatio.entries.forEach { ratio ->
                    FilterChip(
                        selected = config.aspectRatio == ratio,
                        onClick = { onConfigChange { it.copy(aspectRatio = ratio) } },
                        label = { Text(ratio.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AmberGold.copy(alpha = 0.2f),
                            selectedLabelColor = AmberGold
                        )
                    )
                }
            }
        }

        ToggleRow("Garis Grid Kamera", config.showGrid) { v -> onConfigChange { it.copy(showGrid = v) } }
        ToggleRow("Tanggal & Waktu", config.showTimestamp) { v -> onConfigChange { it.copy(showTimestamp = v) } }
        ToggleRow("Tampilkan Detik", config.showSeconds) { v -> onConfigChange { it.copy(showSeconds = v) } }
        ToggleRow("Index Number Otomatis", config.showIndexNumber) { v -> onConfigChange { it.copy(showIndexNumber = v) } }

        if (config.showIndexNumber) {
            OutlinedTextField(
                value = config.nextIndexNumber.toString(),
                onValueChange = { txt ->
                    val parsed = txt.filter(Char::isDigit).toIntOrNull()
                    if (parsed != null && parsed >= 1) {
                        onConfigChange { it.copy(nextIndexNumber = parsed) }
                    }
                },
                label = { Text("Nomor Index Berikutnya") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SectionLabel("Format Tanggal")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(DateFormatOption.entries) { fmt ->
                    FilterChip(
                        selected = config.dateFormat == fmt,
                        onClick = { onConfigChange { it.copy(dateFormat = fmt) } },
                        label = { Text(fmt.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AmberGold.copy(alpha = 0.2f),
                            selectedLabelColor = AmberGold
                        )
                    )
                }
            }
        }

        OutlinedTextField(
            value = config.customNote,
            onValueChange = { txt -> onConfigChange { it.copy(customNote = txt.take(60)) } },
            label = { Text("Catatan Khusus (Opsional)") },
            placeholder = { Text("Contoh: Survei Lapangan Proyek A", color = SoftGray.copy(alpha = 0.6f)) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("custom_note_input")
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = SoftGray
    )
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyLarge, color = Color.White)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ObsidianBg,
                checkedTrackColor = AmberGold
            )
        )
    }
}
