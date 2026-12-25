package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Streetview
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.CoordFormat
import com.example.model.GpsTelemetry
import com.example.model.MapStyle
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.EmeraldGps
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SkyCyan
import com.example.ui.theme.SlateOutline
import com.example.ui.theme.SlateSurfaceVariant
import com.example.ui.theme.SoftGray

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocationDetailSheet(
    telemetry: GpsTelemetry,
    mapBitmap: Bitmap?,
    mapStyle: MapStyle,
    coordFormat: CoordFormat,
    isLoadingMap: Boolean,
    onRefresh: () -> Unit,
    onNotify: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.MyLocation, contentDescription = null, tint = EmeraldGps)
                    Column {
                        Text("Detail Lokasi GPS", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = telemetry.signalLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (telemetry.hasLocation) EmeraldGps else AmberGold
                        )
                    }
                }
                IconButton(
                    onClick = {
                        onRefresh()
                        onNotify("Memperbarui posisi & alamat GPS…")
                    },
                    modifier = Modifier.testTag("refresh_gps_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Perbarui GPS", tint = Color.White)
                }
            }

            // Enlarged street map preview
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                MiniMapCard(
                    mapBitmap = mapBitmap,
                    mapStyle = mapStyle,
                    headingDegrees = telemetry.headingDegrees,
                    isLoading = isLoadingMap,
                    hasLocation = telemetry.hasLocation,
                    size = 180.dp,
                    mapAlpha = 1f,
                    cornerRadius = 14.dp,
                    showBorder = true,
                    showBadge = true
                )
            }

            // Address & Coordinates Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = SlateSurfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = telemetry.formatCoordinates(coordFormat),
                            style = MaterialTheme.typography.titleSmall,
                            color = SkyCyan
                        )
                        IconButton(
                            onClick = {
                                val text = telemetry.formatCoordinates(coordFormat)
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Koordinat GPS", text))
                                onNotify("Koordinat disalin")
                            },
                            modifier = Modifier.testTag("copy_coords_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "Salin koordinat",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Text(
                        text = telemetry.addressLine.ifBlank {
                            if (telemetry.hasPermission) "Alamat GPS belum tersedia"
                            else "Berikan izin lokasi untuk melihat alamat otomatis"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = SoftGray
                    )
                }
            }

            // Telemetry grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TelemetryTile(
                    label = "Ketinggian",
                    value = telemetry.formatAltitude() ?: "—",
                    modifier = Modifier.weight(1f)
                )
                TelemetryTile(
                    label = "Kompas",
                    value = telemetry.formatHeading(),
                    modifier = Modifier.weight(1f)
                )
                TelemetryTile(
                    label = "Akurasi",
                    value = telemetry.formatAccuracy() ?: "—",
                    modifier = Modifier.weight(1f)
                )
            }

            // Real Google Street View & Maps Intents
            if (telemetry.hasLocation) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { openStreetView(context, telemetry.latitude!!, telemetry.longitude!!) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AmberGold,
                            contentColor = ObsidianBg
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("open_street_view_button")
                    ) {
                        Icon(Icons.Rounded.Streetview, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Street View", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { openInMaps(context, telemetry.latitude!!, telemetry.longitude!!) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("open_maps_button")
                    ) {
                        Icon(Icons.Rounded.Map, contentDescription = null, modifier = Modifier.size(18.dp), tint = SkyCyan)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Buka Peta", color = Color.White)
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SlateSurfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Explore, contentDescription = null, tint = AmberGold)
                        Text(
                            text = "Pindah ke area terbuka agar sinyal GPS mengunci lebih cepat.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SoftGray
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = SlateSurfaceVariant,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = label, style = MaterialTheme.typography.bodySmall, color = SoftGray)
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
                maxLines = 1
            )
        }
    }
}

private fun openStreetView(context: Context, lat: Double, lon: Double) {
    val streetUri = Uri.parse("google.streetview:cbll=$lat,$lon")
    val streetIntent = Intent(Intent.ACTION_VIEW, streetUri)
    val launched = runCatching {
        context.startActivity(streetIntent)
    }.isSuccess
    if (!launched) {
        val webUri = Uri.parse("https://www.google.com/maps/@?api=1&map_action=pano&viewpoint=$lat,$lon")
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, webUri)) }
    }
}

private fun openInMaps(context: Context, lat: Double, lon: Double) {
    val geoUri = Uri.parse("geo:$lat,$lon?q=$lat,$lon(Lokasi+GeoStamp)")
    val geoIntent = Intent(Intent.ACTION_VIEW, geoUri)
    val launched = runCatching {
        context.startActivity(geoIntent)
    }.isSuccess
    if (!launched) {
        val webUri = Uri.parse("https://www.google.com/maps/search/?api=1&query=$lat,$lon")
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, webUri)) }
    }
}
