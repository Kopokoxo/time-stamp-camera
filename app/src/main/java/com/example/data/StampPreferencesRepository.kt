package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.CameraAspectRatio
import com.example.model.CoordFormat
import com.example.model.DateFormatOption
import com.example.model.MapSize
import com.example.model.MapStyle
import com.example.model.StampColorOption
import com.example.model.StampConfig
import com.example.model.WatermarkBackdrop
import com.example.model.WatermarkPosition
import com.example.ui.theme.WatermarkFontOption
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.stampDataStore by preferencesDataStore(name = "geostamp_preferences")

class StampPreferencesRepository(private val context: Context) {

    private object Keys {
        val FONT_ID = stringPreferencesKey("font_id")
        val FONT_SCALE = floatPreferencesKey("font_scale")
        val TEXT_COLOR = stringPreferencesKey("text_color")
        val BACKDROP = stringPreferencesKey("backdrop")
        val POSITION = stringPreferencesKey("position")
        val MAP_STYLE = stringPreferencesKey("map_style")
        val MAP_SIZE = stringPreferencesKey("map_size")
        val MAP_ZOOM = intPreferencesKey("map_zoom")
        val COORD_FORMAT = stringPreferencesKey("coord_format")
        val DATE_FORMAT = stringPreferencesKey("date_format")
        val SHOW_SECONDS = booleanPreferencesKey("show_seconds")
        val SHOW_TIMESTAMP = booleanPreferencesKey("show_timestamp")
        val SHOW_COORDINATES = booleanPreferencesKey("show_coordinates")
        val SHOW_ADDRESS = booleanPreferencesKey("show_address")
        val SHOW_ALTITUDE = booleanPreferencesKey("show_altitude")
        val SHOW_COMPASS = booleanPreferencesKey("show_compass")
        val SHOW_SPEED = booleanPreferencesKey("show_speed")
        val SHOW_ACCURACY = booleanPreferencesKey("show_accuracy")
        val SHOW_APP_BADGE = booleanPreferencesKey("show_app_badge")
        val CUSTOM_NOTE = stringPreferencesKey("custom_note")
        val SHOW_GRID = booleanPreferencesKey("show_grid")
        val ASPECT_RATIO = stringPreferencesKey("aspect_ratio")
        val MAP_ALPHA = floatPreferencesKey("map_alpha")
        val SHOW_COMPASS_DIAL = booleanPreferencesKey("show_compass_dial")
        val SHOW_INDEX_NUMBER = booleanPreferencesKey("show_index_number")
        val NEXT_INDEX_NUMBER = intPreferencesKey("next_index_number")
        val STYLE_VERSION = intPreferencesKey("style_version")
    }

    companion object {
        private const val CURRENT_STYLE_VERSION = 3
    }

    val configFlow: Flow<StampConfig> = context.stampDataStore.data.map { prefs ->
        val savedVersion = prefs[Keys.STYLE_VERSION] ?: 1
        val migrateToRef = savedVersion < CURRENT_STYLE_VERSION
        StampConfig(
            font = prefs[Keys.FONT_ID]?.let { WatermarkFontOption.fromId(it) }
                ?: WatermarkFontOption.PLUS_JAKARTA,
            fontSizeScale = if (migrateToRef) 0.96f else (prefs[Keys.FONT_SCALE] ?: 0.96f).coerceIn(0.75f, 1.45f),
            textColor = prefs[Keys.TEXT_COLOR]?.let { StampColorOption.fromId(it) }
                ?: StampColorOption.WHITE,
            backdrop = if (migrateToRef) WatermarkBackdrop.SHADOW
                else prefs[Keys.BACKDROP]?.let { WatermarkBackdrop.fromId(it) } ?: WatermarkBackdrop.SHADOW,
            position = if (migrateToRef) WatermarkPosition.BOTTOM_RIGHT
                else prefs[Keys.POSITION]?.let { WatermarkPosition.fromId(it) } ?: WatermarkPosition.BOTTOM_RIGHT,
            mapStyle = prefs[Keys.MAP_STYLE]?.let { MapStyle.fromId(it) }
                ?: MapStyle.STREET_VIEW,
            mapSize = if (migrateToRef) MapSize.MEDIUM
                else prefs[Keys.MAP_SIZE]?.let { MapSize.fromId(it) } ?: MapSize.MEDIUM,
            mapZoom = (prefs[Keys.MAP_ZOOM] ?: 16).coerceIn(13, 18),
            mapAlpha = (prefs[Keys.MAP_ALPHA] ?: 0.78f).coerceIn(0.35f, 1.0f),
            coordFormat = if (migrateToRef) CoordFormat.DMS
                else prefs[Keys.COORD_FORMAT]?.let { CoordFormat.fromId(it) } ?: CoordFormat.DMS,
            dateFormat = if (migrateToRef) DateFormatOption.ID_MEDIUM
                else prefs[Keys.DATE_FORMAT]?.let { DateFormatOption.fromId(it) } ?: DateFormatOption.ID_MEDIUM,
            showSeconds = prefs[Keys.SHOW_SECONDS] ?: true,
            showTimestamp = prefs[Keys.SHOW_TIMESTAMP] ?: true,
            showCoordinates = prefs[Keys.SHOW_COORDINATES] ?: true,
            showAddress = prefs[Keys.SHOW_ADDRESS] ?: true,
            showAltitude = prefs[Keys.SHOW_ALTITUDE] ?: true,
            showCompass = prefs[Keys.SHOW_COMPASS] ?: true,
            showCompassDial = if (migrateToRef) true else prefs[Keys.SHOW_COMPASS_DIAL] ?: true,
            showSpeed = if (migrateToRef) true else prefs[Keys.SHOW_SPEED] ?: true,
            showAccuracy = if (migrateToRef) false else prefs[Keys.SHOW_ACCURACY] ?: false,
            showIndexNumber = if (migrateToRef) true else prefs[Keys.SHOW_INDEX_NUMBER] ?: true,
            nextIndexNumber = (prefs[Keys.NEXT_INDEX_NUMBER] ?: 1).coerceAtLeast(1),
            showAppBadge = if (migrateToRef) false else prefs[Keys.SHOW_APP_BADGE] ?: false,
            customNote = prefs[Keys.CUSTOM_NOTE] ?: "",
            showGrid = prefs[Keys.SHOW_GRID] ?: false,
            aspectRatio = prefs[Keys.ASPECT_RATIO]?.let { CameraAspectRatio.fromId(it) }
                ?: CameraAspectRatio.RATIO_4_3
        )
    }

    suspend fun saveConfig(config: StampConfig) {
        context.stampDataStore.edit { prefs ->
            prefs[Keys.STYLE_VERSION] = CURRENT_STYLE_VERSION
            prefs[Keys.FONT_ID] = config.font.id
            prefs[Keys.FONT_SCALE] = config.fontSizeScale
            prefs[Keys.TEXT_COLOR] = config.textColor.id
            prefs[Keys.BACKDROP] = config.backdrop.id
            prefs[Keys.POSITION] = config.position.id
            prefs[Keys.MAP_STYLE] = config.mapStyle.id
            prefs[Keys.MAP_SIZE] = config.mapSize.id
            prefs[Keys.MAP_ZOOM] = config.mapZoom
            prefs[Keys.MAP_ALPHA] = config.mapAlpha
            prefs[Keys.COORD_FORMAT] = config.coordFormat.id
            prefs[Keys.DATE_FORMAT] = config.dateFormat.id
            prefs[Keys.SHOW_SECONDS] = config.showSeconds
            prefs[Keys.SHOW_TIMESTAMP] = config.showTimestamp
            prefs[Keys.SHOW_COORDINATES] = config.showCoordinates
            prefs[Keys.SHOW_ADDRESS] = config.showAddress
            prefs[Keys.SHOW_ALTITUDE] = config.showAltitude
            prefs[Keys.SHOW_COMPASS] = config.showCompass
            prefs[Keys.SHOW_COMPASS_DIAL] = config.showCompassDial
            prefs[Keys.SHOW_SPEED] = config.showSpeed
            prefs[Keys.SHOW_ACCURACY] = config.showAccuracy
            prefs[Keys.SHOW_INDEX_NUMBER] = config.showIndexNumber
            prefs[Keys.NEXT_INDEX_NUMBER] = config.nextIndexNumber
            prefs[Keys.SHOW_APP_BADGE] = config.showAppBadge
            prefs[Keys.CUSTOM_NOTE] = config.customNote
            prefs[Keys.SHOW_GRID] = config.showGrid
            prefs[Keys.ASPECT_RATIO] = config.aspectRatio.id
        }
    }
}
