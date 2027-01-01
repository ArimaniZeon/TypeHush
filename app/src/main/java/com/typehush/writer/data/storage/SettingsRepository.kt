package com.typehush.writer.data.storage

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.typehush.writer.data.model.AppSettings
import com.typehush.writer.data.security.CryptoHelper
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "typehush_settings"
)

class SettingsRepository(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val keySettingsJson = stringPreferencesKey("app_settings_v1")

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        val raw = prefs[keySettingsJson]
        if (raw.isNullOrBlank()) {
            AppSettings()
        } else {
            runCatching {
                decryptSecrets(json.decodeFromString<AppSettings>(raw))
            }.getOrElse {
                AppSettings()
            }
        }
    }

    suspend fun getSettings(): AppSettings = settingsFlow.first()

    suspend fun updateSettings(transform: (AppSettings) -> AppSettings) {
        context.settingsDataStore.edit { prefs ->
            val current = prefs[keySettingsJson]?.let { raw ->
                runCatching { decryptSecrets(json.decodeFromString<AppSettings>(raw)) }.getOrNull()
            } ?: AppSettings()
            val updated = transform(current)
            val encrypted = encryptSecrets(updated)
            prefs[keySettingsJson] = json.encodeToString(encrypted)
        }
    }

    private fun encryptSecrets(settings: AppSettings): AppSettings {
        return settings.copy(
            webDav = settings.webDav.copy(
                password = CryptoHelper.encrypt(settings.webDav.password)
            ),
            cloudSync = settings.cloudSync?.let { cloud ->
                cloud.copy(
                    googleDriveAccessToken = CryptoHelper.encrypt(cloud.googleDriveAccessToken),
                    oneDriveAccessToken = CryptoHelper.encrypt(cloud.oneDriveAccessToken),
                    dropboxAccessToken = CryptoHelper.encrypt(cloud.dropboxAccessToken),
                    githubToken = CryptoHelper.encrypt(cloud.githubToken)
                )
            },
            aiProfiles = settings.aiProfiles.map { profile ->
                profile.copy(apiKey = CryptoHelper.encrypt(profile.apiKey))
            },
            update = settings.update.copy(
                githubToken = CryptoHelper.encrypt(settings.update.githubToken)
            )
        )
    }

    private fun decryptSecrets(settings: AppSettings): AppSettings {
        return settings.copy(
            webDav = settings.webDav.copy(
                password = CryptoHelper.decrypt(settings.webDav.password)
            ),
            cloudSync = settings.cloudSync?.let { cloud ->
                cloud.copy(
                    googleDriveAccessToken = CryptoHelper.decrypt(cloud.googleDriveAccessToken),
                    oneDriveAccessToken = CryptoHelper.decrypt(cloud.oneDriveAccessToken),
                    dropboxAccessToken = CryptoHelper.decrypt(cloud.dropboxAccessToken),
                    githubToken = CryptoHelper.decrypt(cloud.githubToken)
                )
            },
            aiProfiles = settings.aiProfiles.map { profile ->
                profile.copy(apiKey = CryptoHelper.decrypt(profile.apiKey))
            },
            update = settings.update.copy(
                githubToken = CryptoHelper.decrypt(settings.update.githubToken)
            )
        )
    }
}
