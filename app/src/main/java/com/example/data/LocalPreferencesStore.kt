package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONObject

private val Context.railwayDataStore: DataStore<Preferences> by preferencesDataStore(name = "railway_ta_prefs")

class LocalPreferencesStore(
    private val context: Context,
    private val userId: String = "default"
) {
    private val safeUid = userId.ifBlank { "default" }

    private object Keys {
        fun appPin(uid: String) = stringPreferencesKey("${uid}_app_pin")
        fun localProfilePhotoPath(uid: String) = stringPreferencesKey("${uid}_local_profile_photo_path")
        fun scannedBillPhotoPath(uid: String) = stringPreferencesKey("${uid}_scanned_bill_photo_path")
        fun depotChartPathsJson(uid: String) = stringPreferencesKey("${uid}_depot_chart_paths_json")
        fun railCalcEnabled(uid: String) = booleanPreferencesKey("${uid}_rail_calc_enabled")
        val appThemePreset = stringPreferencesKey("global_app_theme_preset")
        val appDarkMode = stringPreferencesKey("global_app_dark_mode")
        val appBackgroundStyle = stringPreferencesKey("global_app_background_style")
    }

    val appPinFlow: Flow<String> = context.railwayDataStore.data.map { prefs ->
        prefs[Keys.appPin(safeUid)] ?: ""
    }

    val localProfilePhotoFlow: Flow<String> = context.railwayDataStore.data.map { prefs ->
        prefs[Keys.localProfilePhotoPath(safeUid)] ?: ""
    }

    val scannedBillPhotoFlow: Flow<String> = context.railwayDataStore.data.map { prefs ->
        prefs[Keys.scannedBillPhotoPath(safeUid)] ?: ""
    }

    val depotChartPathsFlow: Flow<Map<String, String>> = context.railwayDataStore.data.map { prefs ->
        val raw = prefs[Keys.depotChartPathsJson(safeUid)] ?: return@map emptyMap()
        runCatching {
            val obj = JSONObject(raw)
            buildMap {
                obj.keys().forEach { key ->
                    put(key, obj.optString(key, ""))
                }
            }
        }.getOrDefault(emptyMap())
    }

    val railCalcEnabledFlow: Flow<Boolean> = context.railwayDataStore.data.map { prefs ->
        prefs[Keys.railCalcEnabled(safeUid)] ?: true
    }

    val appThemePresetFlow: Flow<String> = context.railwayDataStore.data.map { prefs ->
        prefs[Keys.appThemePreset] ?: "RAILWAY_CLASSIC"
    }

    val appDarkModeFlow: Flow<String> = context.railwayDataStore.data.map { prefs ->
        prefs[Keys.appDarkMode] ?: "SYSTEM"
    }

    val appBackgroundStyleFlow: Flow<String> = context.railwayDataStore.data.map { prefs ->
        prefs[Keys.appBackgroundStyle] ?: "PLAIN"
    }

    suspend fun setAppPin(pin: String) {
        context.railwayDataStore.edit { it[Keys.appPin(safeUid)] = pin }
    }

    suspend fun setLocalProfilePhotoPath(path: String) {
        context.railwayDataStore.edit { it[Keys.localProfilePhotoPath(safeUid)] = path }
    }

    suspend fun setScannedBillPhotoPath(path: String) {
        context.railwayDataStore.edit { it[Keys.scannedBillPhotoPath(safeUid)] = path }
    }

    suspend fun setDepotChartPhotoPath(depotId: String, path: String) {
        context.railwayDataStore.edit { prefs ->
            val key = Keys.depotChartPathsJson(safeUid)
            val current = prefs[key]
            val obj = runCatching { if (current.isNullOrBlank()) JSONObject() else JSONObject(current) }
                .getOrElse { JSONObject() }
            if (path.isBlank()) obj.remove(depotId) else obj.put(depotId, path)
            prefs[key] = obj.toString()
        }
    }

    suspend fun setRailCalcEnabled(enabled: Boolean) {
        context.railwayDataStore.edit { it[Keys.railCalcEnabled(safeUid)] = enabled }
    }

    suspend fun setAppThemePreset(presetKey: String) {
        context.railwayDataStore.edit { it[Keys.appThemePreset] = presetKey }
    }

    suspend fun setAppDarkMode(modeKey: String) {
        context.railwayDataStore.edit { it[Keys.appDarkMode] = modeKey }
    }

    suspend fun setAppBackgroundStyle(styleKey: String) {
        context.railwayDataStore.edit { it[Keys.appBackgroundStyle] = styleKey }
    }
}
