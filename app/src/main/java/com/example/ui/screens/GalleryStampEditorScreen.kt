package com.example.ui.screens

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Search
import androidx.compose.ui.res.painterResource
import com.example.R
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.GeocodedPlace
import com.example.model.CoordFormat
import com.example.model.DateFormatOption
import com.example.model.GpsTelemetry
import com.example.model.MapSize
import com.example.model.MapStyle
import com.example.model.StampColorOption
import com.example.model.StampConfig
import com.example.model.WatermarkBackdrop
import com.example.model.WatermarkPosition
import com.example.ui.GalleryEditorState
import com.example.ui.components.WatermarkOverlay
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.SlateOutline
import com.example.ui.theme.SlateSurfaceVariant
import com.example.ui.theme.SoftGray
import com.example.ui.theme.WatermarkFontOption
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun GalleryStampEditorScreen(
    editorState: GalleryEditorState,
    onBack: () -> Unit,
    onUpdateTimestamp: (Long) -> Unit,
    onUpdateConfig: ((StampConfig) -> StampConfig) -> Unit,
    onUpdateTelemetry: ((GpsTelemetry) -> GpsTelemetry) -> Unit,
    onApplyManualCoords: (Double, Double) -> Unit,
    onSearchPlaces: (String) -> Unit,
    onSelectPlace: (GeocodedPlace) -> Unit,
    onUseCurrentGps: () -> Unit,
    onSave: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }

    BackHandler(onBack = onBack)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        // Top Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("editor_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Kembali",
                    tint = Color.White
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Stamp Foto Galeri",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
                Text(
                    text = "Atur waktu, lokasi, peta & font",
                    style = MaterialTheme.typography.bodySmall,
                    color = SoftGray
                )
            }
            Button(
                onClick = onSave,
                enabled = !editorState.isSaving && editorState.sourceFile != null,
                colors = ButtonDefaults.buttonColors(
                    containerColor = AmberGold,
                    contentColor = ObsidianBg
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier
                    .height(48.dp)
                    .padding(end = 6.dp)
                    .testTag("save_stamped_photo_button")
            ) {
                if (editorState.isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = ObsidianBg
                    )
                } else {
                    Icon(painterResource(R.drawable.ic_save), contentDescription = null, modifier = Modifier.size(17.dp))
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text("Simpan", fontWeight = FontWeight.Bold)
            }
        }

        // Live Stamped Photo Preview
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.46f)
                .background(Color(0xFF070A0F))
                .padding(horizontal = 12.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .aspectRatio(editorState.imageAspectRatio)
                    .clip(RoundedCornerShape(10.dp))
                    .background(CharcoalSurface)
            ) {
                editorState.sourceFile?.let { file ->
                    AsyncImage(
                        model = file,
                        contentDescription = "Pratinjau foto dari galeri",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                WatermarkOverlay(
                    config = editorState.editorConfig,
                    telemetry = editorState.customTelemetry,
                    mapBitmap = editorState.editorMapBitmap,
                    isLoadingMap = editorState.isLoadingEditorMap,
                    timestampMillis = editorState.customTimestampMillis,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Editor Panel
        Surface(
            color = CharcoalSurface,
            shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.54f)
        ) {
            Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
                val tabs = listOf(
                    Triple("Waktu", R.drawable.ic_schedule, 0),
                    Triple("Lokasi", -1, 1),
                    Triple("Font & Gaya", R.drawable.ic_palette, 2)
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
                            text = { Text(title, fontSize = 12.sp, maxLines = 1) },
                            icon = {
                                if (iconRes != -1) {
                                    Icon(painterResource(iconRes), contentDescription = null, modifier = Modifier.size(18.dp))
                                } else {
                                    Icon(Icons.Filled.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                            },
                            selectedContentColor = AmberGold,
                            unselectedContentColor = SoftGray,
                            modifier = Modifier.testTag("editor_tab_$idx")
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when (selectedTab) {
                        0 -> item {
                            TimeEditorTab(
                                timestampMillis = editorState.customTimestampMillis,
                                originalExifMillis = editorState.originalExifDateMillis,
                                config = editorState.editorConfig,
                                onUpdateTimestamp = onUpdateTimestamp,
                                onUpdateConfig = onUpdateConfig
                            )
                        }
                        1 -> item {
                            LocationEditorTab(
                                editorState = editorState,
                                onUpdateTelemetry = onUpdateTelemetry,
                                onUpdateConfig = onUpdateConfig,
                                onApplyManualCoords = onApplyManualCoords,
                                onSearchPlaces = onSearchPlaces,
                                onSelectPlace = onSelectPlace,
                                onUseCurrentGps = onUseCurrentGps
                            )
                        }
                        2 -> item {
                            StyleEditorTab(
                                config = editorState.editorConfig,
                                onUpdateConfig = onUpdateConfig
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TimeEditorTab(
    timestampMillis: Long,
    originalExifMillis: Long?,
    config: StampConfig,
    onUpdateTimestamp: (Long) -> Unit,
    onUpdateConfig: ((StampConfig) -> StampConfig) -> Unit
) {
    val context = LocalContext.current
    val cal = remember(timestampMillis) {
        Calendar.getInstance().apply { timeInMillis = timestampMillis }
    }
    val dateLabel = remember(timestampMillis) {
        SimpleDateFormat("EEEE, dd MMM yyyy", Locale("id", "ID")).format(Date(timestampMillis))
    }
    val timeLabel = remember(timestampMillis) {
        SimpleDateFormat("HH:mm:ss", Locale("id", "ID")).format(Date(timestampMillis))
    }
    var secondsInput by remember(timestampMillis) {
        mutableStateOf(cal.get(Calendar.SECOND).toString().padStart(2, '0'))
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = {
                    DatePickerDialog(
                        context,
                        { _, year, month, day ->
                            val next = Calendar.getInstance().apply {
                                timeInMillis = timestampMillis
                                set(Calendar.YEAR, year)
                                set(Calendar.MONTH, month)
                                set(Calendar.DAY_OF_MONTH, day)
                            }
                            onUpdateTimestamp(next.timeInMillis)
                        },
                        cal.get(Calendar.YEAR),
                        cal.get(Calendar.MONTH),
                        cal.get(Calendar.DAY_OF_MONTH)
                    ).show()
                },
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("pick_date_button")
            ) {
                Icon(painterResource(R.drawable.ic_calendar), contentDescription = null, tint = AmberGold, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(dateLabel, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp)
            }

            OutlinedButton(
                onClick = {
                    TimePickerDialog(
                        context,
                        { _, hour, minute ->
                            val next = Calendar.getInstance().apply {
                                timeInMillis = timestampMillis
                                set(Calendar.HOUR_OF_DAY, hour)
                                set(Calendar.MINUTE, minute)
                            }
                            onUpdateTimestamp(next.timeInMillis)
                        },
                        cal.get(Calendar.HOUR_OF_DAY),
                        cal.get(Calendar.MINUTE),
                        true
                    ).show()
                },
                modifier = Modifier
                    .height(50.dp)
                    .testTag("pick_time_button")
            ) {
                Icon(painterResource(R.drawable.ic_schedule), contentDescription = null, tint = SkyCyan, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(timeLabel, color = Color.White, fontSize = 13.sp)
            }
        }

        // Seconds quick editor + presets
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = secondsInput,
                onValueChange = { txt ->
                    val clean = txt.filter(Char::isDigit).take(2)
                    secondsInput = clean
                    val sec = clean.toIntOrNull()
                    if (sec != null && sec in 0..59) {
                        val next = Calendar.getInstance().apply {
                            timeInMillis = timestampMillis
                            set(Calendar.SECOND, sec)
                        }
                        onUpdateTimestamp(next.timeInMillis)
                    }
                },
                label = { Text("Detik (00-59)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.width(126.dp)
            )
            FilterChip(
                selected = false,
                onClick = { onUpdateTimestamp(System.currentTimeMillis()) },
                label = { Text("Sekarang") }
            )
            if (originalExifMillis != null) {
                FilterChip(
                    selected = false,
                    onClick = { onUpdateTimestamp(originalExifMillis) },
                    label = { Text("Asli Foto") }
                )
            }
        }

        Text("Format Tanggal", style = MaterialTheme.typography.titleSmall, color = SoftGray)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(DateFormatOption.entries) { fmt ->
                FilterChip(
                    selected = config.dateFormat == fmt,
                    onClick = { onUpdateConfig { it.copy(dateFormat = fmt) } },
                    label = { Text(fmt.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AmberGold.copy(alpha = 0.2f),
                        selectedLabelColor = AmberGold
                    )
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = config.nextIndexNumber.toString(),
                onValueChange = { txt ->
                    val num = txt.filter(Char::isDigit).toIntOrNull()
                    if (num != null && num >= 1) {
                        onUpdateConfig { it.copy(nextIndexNumber = num) }
                    }
                },
                label = { Text("Index Number") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = config.customNote,
                onValueChange = { txt -> onUpdateConfig { it.copy(customNote = txt.take(60)) } },
                label = { Text("Catatan") },
                singleLine = true,
                modifier = Modifier.weight(1.6f)
            )
        }
    }
}

@Composable
private fun LocationEditorTab(
    editorState: GalleryEditorState,
    onUpdateTelemetry: ((GpsTelemetry) -> GpsTelemetry) -> Unit,
    onUpdateConfig: ((StampConfig) -> StampConfig) -> Unit,
    onApplyManualCoords: (Double, Double) -> Unit,
    onSearchPlaces: (String) -> Unit,
    onSelectPlace: (GeocodedPlace) -> Unit,
    onUseCurrentGps: () -> Unit
) {
    val tel = editorState.customTelemetry
    var searchQuery by remember { mutableStateOf("") }
    var latText by remember { mutableStateOf(tel.latitude?.let { String.format(Locale.US, "%.6f", it) } ?: "") }
    var lonText by remember { mutableStateOf(tel.longitude?.let { String.format(Locale.US, "%.6f", it) } ?: "") }
    var addressText by remember {
        mutableStateOf(
            if (tel.addressLines.isNotEmpty()) tel.addressLines.joinToString("\n")
            else tel.addressLine
        )
    }
    var altText by remember { mutableStateOf(tel.altitudeMeters?.let { String.format(Locale.US, "%.1f", it) } ?: "") }
    var headingText by remember { mutableStateOf(tel.headingDegrees.roundToInt().toString()) }

    LaunchedEffect(tel.latitude, tel.longitude) {
        latText = tel.latitude?.let { String.format(Locale.US, "%.6f", it) } ?: ""
        lonText = tel.longitude?.let { String.format(Locale.US, "%.6f", it) } ?: ""
    }
    LaunchedEffect(tel.addressLines, tel.addressLine) {
        val joined = if (tel.addressLines.isNotEmpty()) tel.addressLines.joinToString("\n") else tel.addressLine
        if (joined != addressText) addressText = joined
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Search location bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Cari lokasi / nama jalan") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearchPlaces(searchQuery) }),
                modifier = Modifier
                    .weight(1f)
                    .testTag("editor_location_search_input")
            )
            Surface(
                onClick = { onSearchPlaces(searchQuery) },
                shape = RoundedCornerShape(12.dp),
                color = AmberGold,
                modifier = Modifier
                    .size(52.dp)
                    .testTag("editor_search_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (editorState.isSearchingPlaces) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = ObsidianBg)
                    } else {
                        Icon(Icons.Filled.Search, contentDescription = "Cari lokasi", tint = ObsidianBg)
                    }
                }
            }
        }

        // Search results
        if (editorState.searchResults.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = SlateSurfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    editorState.searchResults.forEach { place ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onSelectPlace(place) }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.LocationOn, contentDescription = null, tint = SkyCyan, modifier = Modifier.size(18.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(place.displayTitle, color = Color.White, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(place.addressLine, color = SoftGray, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }

        // Quick GPS & coordinate format row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = false,
                onClick = onUseCurrentGps,
                leadingIcon = { Icon(painterResource(R.drawable.ic_my_location), contentDescription = null, modifier = Modifier.size(15.dp)) },
                label = { Text("GPS Saat Ini") },
                modifier = Modifier.testTag("editor_use_current_gps")
            )
            CoordFormat.entries.forEach { fmt ->
                FilterChip(
                    selected = editorState.editorConfig.coordFormat == fmt,
                    onClick = { onUpdateConfig { it.copy(coordFormat = fmt) } },
                    label = { Text(fmt.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AmberGold.copy(alpha = 0.2f),
                        selectedLabelColor = AmberGold
                    )
                )
            }
        }

        // Manual Latitude / Longitude
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = latText,
                onValueChange = { latText = it },
                label = { Text("Latitude") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = lonText,
                onValueChange = { lonText = it },
                label = { Text("Longitude") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = {
                    val lat = latText.replace(',', '.').toDoubleOrNull()
                    val lon = lonText.replace(',', '.').toDoubleOrNull()
                    if (lat != null && lon != null) {
                        onApplyManualCoords(lat, lon)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = SkyCyan, contentColor = ObsidianBg),
                contentPadding = PaddingValues(horizontal = 10.dp),
                modifier = Modifier.height(50.dp)
            ) {
                Text("Peta", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }

        // Editable stacked address lines
        OutlinedTextField(
            value = addressText,
            onValueChange = { txt ->
                addressText = txt
                val lines = txt.lines().map { it.trim() }.filter { it.isNotBlank() }
                onUpdateTelemetry {
                    it.copy(
                        addressLines = lines,
                        addressLine = lines.joinToString(", ")
                    )
                }
            },
            label = { Text("Alamat (1 baris per tingkat)") },
            minLines = 3,
            maxLines = 5,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("editor_address_input")
        )

        // Altitude & Compass Heading
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = altText,
                onValueChange = { txt ->
                    altText = txt
                    val parsed = txt.replace(',', '.').toDoubleOrNull()
                    onUpdateTelemetry { it.copy(altitudeMeters = parsed) }
                },
                label = { Text("Altitude (m)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = headingText,
                onValueChange = { txt ->
                    val clean = txt.filter(Char::isDigit).take(3)
                    headingText = clean
                    val deg = clean.toFloatOrNull()
                    if (deg != null) {
                        onUpdateTelemetry { it.copy(headingDegrees = deg % 360f) }
                    }
                },
                label = { Text("Kompas (°)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun StyleEditorTab(
    config: StampConfig,
    onUpdateConfig: ((StampConfig) -> StampConfig) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Font Watermark", style = MaterialTheme.typography.titleSmall, color = SoftGray)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(WatermarkFontOption.entries) { fontOption ->
                val selected = config.font == fontOption
                Surface(
                    onClick = { onUpdateConfig { it.copy(font = fontOption) } },
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) AmberGold.copy(alpha = 0.16f) else SlateSurfaceVariant,
                    border = androidx.compose.foundation.BorderStroke(
                        if (selected) 1.5.dp else 1.dp,
                        if (selected) AmberGold else SlateOutline
                    )
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        Text(
                            text = "25 Des 09.20",
                            style = TextStyle(
                                fontFamily = fontOption.composeFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = if (selected) AmberGold else Color.White
                            )
                        )
                        Text(fontOption.label, style = MaterialTheme.typography.labelSmall, color = Color.White)
                    }
                }
            }
        }

        Column {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Ukuran Teks", style = MaterialTheme.typography.titleSmall, color = SoftGray)
                Text("${(config.fontSizeScale * 100).roundToInt()}%", color = AmberGold, style = MaterialTheme.typography.labelMedium)
            }
            Slider(
                value = config.fontSizeScale,
                onValueChange = { v -> onUpdateConfig { it.copy(fontSizeScale = v) } },
                valueRange = 0.75f..1.40f,
                colors = SliderDefaults.colors(thumbColor = AmberGold, activeTrackColor = AmberGold)
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StampColorOption.entries.forEach { colorOpt ->
                val selected = config.textColor == colorOpt
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable { onUpdateConfig { it.copy(textColor = colorOpt) } },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(colorOpt.composeColor)
                            .border(
                                if (selected) 2.5.dp else 1.dp,
                                if (selected) AmberGold else Color.White.copy(alpha = 0.35f),
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) {
                            Icon(
                                Icons.Filled.Check,
                                contentDescription = colorOpt.label,
                                tint = if (colorOpt == StampColorOption.DARK) Color.White else ObsidianBg,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(MapStyle.entries) { style ->
                FilterChip(
                    selected = config.mapStyle == style,
                    onClick = { onUpdateConfig { it.copy(mapStyle = style) } },
                    label = { Text(style.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AmberGold.copy(alpha = 0.2f),
                        selectedLabelColor = AmberGold
                    )
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MapSize.entries.forEach { size ->
                FilterChip(
                    selected = config.mapSize == size,
                    onClick = { onUpdateConfig { it.copy(mapSize = size) } },
                    label = { Text(size.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AmberGold.copy(alpha = 0.2f),
                        selectedLabelColor = AmberGold
                    )
                )
            }
        }

        if (config.mapSize != MapSize.HIDDEN) {
            Column {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Transparansi Peta", style = MaterialTheme.typography.titleSmall, color = SoftGray)
                    Text("${(config.mapAlpha * 100).roundToInt()}%", color = AmberGold, style = MaterialTheme.typography.labelMedium)
                }
                Slider(
                    value = config.mapAlpha,
                    onValueChange = { a -> onUpdateConfig { it.copy(mapAlpha = a) } },
                    valueRange = 0.35f..1.0f,
                    colors = SliderDefaults.colors(thumbColor = AmberGold, activeTrackColor = AmberGold)
                )
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(WatermarkBackdrop.entries) { style ->
                FilterChip(
                    selected = config.backdrop == style,
                    onClick = { onUpdateConfig { it.copy(backdrop = style) } },
                    label = { Text(style.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AmberGold.copy(alpha = 0.2f),
                        selectedLabelColor = AmberGold
                    )
                )
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(WatermarkPosition.entries) { pos ->
                FilterChip(
                    selected = config.position == pos,
                    onClick = { onUpdateConfig { it.copy(position = pos) } },
                    label = { Text(pos.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AmberGold.copy(alpha = 0.2f),
                        selectedLabelColor = AmberGold
                    )
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onUpdateConfig { it.copy(showCompassDial = !it.showCompassDial) } },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Kompas Bulat Atas", color = Color.White, style = MaterialTheme.typography.bodyLarge)
            Switch(
                checked = config.showCompassDial,
                onCheckedChange = { v -> onUpdateConfig { it.copy(showCompassDial = v) } },
                colors = SwitchDefaults.colors(checkedThumbColor = ObsidianBg, checkedTrackColor = AmberGold)
            )
        }
    }
}
