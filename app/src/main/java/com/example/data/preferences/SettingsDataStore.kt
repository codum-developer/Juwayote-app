package com.example.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.local.CurrencyCode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.dataStore by preferencesDataStore(name = "juwayote_settings")

/**
 * Préférences utilisateur locales et métadonnées de session Google Drive stockées via Jetpack DataStore.
 * Aucun mot de passe ni jeton OAuth sensible n'est persisté ici.
 */
data class UserSettings(
    val isSetupComplete: Boolean = false,
    val defaultCurrency: CurrencyCode = CurrencyCode.CDF,
    val usdToCdfRate: Double = 2850.0,
    val dailyReportReminderEnabled: Boolean = true,
    val morning7amTopSpenderEnabled: Boolean = true,
    // Métadonnées de session et de sauvegarde Google Drive (appDataFolder)
    val driveSub: String? = null,
    val driveEmail: String? = null,
    val driveName: String? = null,
    val drivePhotoUrl: String? = null,
    val autoDriveBackupEnabled: Boolean = true,
    val lastDriveBackupAt: Long = 0L,
    val lastDriveBackupFileId: String? = null,
    val lastSyncedSignature: String? = null,
    val lastSyncedRemoteUpdatedAt: Long = 0L,
    val deviceId: String = ""
)

class SettingsDataStore(private val context: Context) {
    private object Keys {
        val SETUP_COMPLETE = booleanPreferencesKey("setup_complete")
        val DEFAULT_CURRENCY = stringPreferencesKey("default_currency")
        val USD_TO_CDF_RATE = doublePreferencesKey("usd_to_cdf_rate")
        val DAILY_REMINDER = booleanPreferencesKey("daily_reminder")
        val MORNING_7AM = booleanPreferencesKey("morning_7am")

        val DRIVE_SUB = stringPreferencesKey("drive_sub")
        val DRIVE_EMAIL = stringPreferencesKey("drive_email")
        val DRIVE_NAME = stringPreferencesKey("drive_name")
        val DRIVE_PHOTO_URL = stringPreferencesKey("drive_photo_url")
        val AUTO_DRIVE_BACKUP = booleanPreferencesKey("auto_drive_backup")
        val LAST_DRIVE_BACKUP_AT = longPreferencesKey("last_drive_backup_at")
        val LAST_DRIVE_FILE_ID = stringPreferencesKey("last_drive_file_id")
        val LAST_SYNCED_SIGNATURE = stringPreferencesKey("last_synced_signature")
        val LAST_SYNCED_REMOTE_UPDATED_AT = longPreferencesKey("last_synced_remote_updated_at")
        val DEVICE_ID = stringPreferencesKey("device_id")
    }

    val settingsFlow: Flow<UserSettings> = context.applicationContext.dataStore.data.map { prefs ->
        UserSettings(
            isSetupComplete = prefs[Keys.SETUP_COMPLETE] ?: false,
            defaultCurrency = CurrencyCode.entries.firstOrNull {
                it.name == (prefs[Keys.DEFAULT_CURRENCY] ?: CurrencyCode.CDF.name)
            } ?: CurrencyCode.CDF,
            usdToCdfRate = prefs[Keys.USD_TO_CDF_RATE] ?: 2850.0,
            dailyReportReminderEnabled = prefs[Keys.DAILY_REMINDER] ?: true,
            morning7amTopSpenderEnabled = prefs[Keys.MORNING_7AM] ?: true,
            driveSub = prefs[Keys.DRIVE_SUB],
            driveEmail = prefs[Keys.DRIVE_EMAIL],
            driveName = prefs[Keys.DRIVE_NAME],
            drivePhotoUrl = prefs[Keys.DRIVE_PHOTO_URL],
            autoDriveBackupEnabled = prefs[Keys.AUTO_DRIVE_BACKUP] ?: true,
            lastDriveBackupAt = prefs[Keys.LAST_DRIVE_BACKUP_AT] ?: 0L,
            lastDriveBackupFileId = prefs[Keys.LAST_DRIVE_FILE_ID],
            lastSyncedSignature = prefs[Keys.LAST_SYNCED_SIGNATURE],
            lastSyncedRemoteUpdatedAt = prefs[Keys.LAST_SYNCED_REMOTE_UPDATED_AT] ?: 0L,
            deviceId = prefs[Keys.DEVICE_ID] ?: ""
        )
    }

    suspend fun getOrCreateDeviceId(): String {
        val current = context.applicationContext.dataStore.data.first()[Keys.DEVICE_ID]
        if (!current.isNullOrBlank()) return current
        val generated = UUID.randomUUID().toString()
        context.applicationContext.dataStore.edit { prefs ->
            prefs[Keys.DEVICE_ID] = generated
        }
        return generated
    }

    suspend fun completeInitialSetup(currency: CurrencyCode, rate: Double) {
        context.applicationContext.dataStore.edit { prefs ->
            prefs[Keys.DEFAULT_CURRENCY] = currency.name
            prefs[Keys.USD_TO_CDF_RATE] = rate
            prefs[Keys.SETUP_COMPLETE] = true
        }
    }

    suspend fun updateCurrencyAndRate(currency: CurrencyCode, rate: Double) {
        context.applicationContext.dataStore.edit { prefs ->
            prefs[Keys.DEFAULT_CURRENCY] = currency.name
            prefs[Keys.USD_TO_CDF_RATE] = rate
        }
    }

    suspend fun updateNotifications(dailyReminder: Boolean, morning7am: Boolean) {
        context.applicationContext.dataStore.edit { prefs ->
            prefs[Keys.DAILY_REMINDER] = dailyReminder
            prefs[Keys.MORNING_7AM] = morning7am
        }
    }

    suspend fun saveDriveAccount(
        sub: String,
        email: String,
        name: String,
        photoUrl: String?
    ) {
        context.applicationContext.dataStore.edit { prefs ->
            val previousEmail = prefs[Keys.DRIVE_EMAIL]
            // Si l'utilisateur change de compte Google, on efface l'ancien fileId pour ne pas pointer sur le mauvais Drive
            if (previousEmail != null && !previousEmail.equals(email, ignoreCase = true)) {
                prefs.remove(Keys.LAST_DRIVE_FILE_ID)
                prefs.remove(Keys.LAST_SYNCED_REMOTE_UPDATED_AT)
                prefs.remove(Keys.LAST_SYNCED_SIGNATURE)
                prefs.remove(Keys.LAST_DRIVE_BACKUP_AT)
            }
            prefs[Keys.DRIVE_SUB] = sub
            prefs[Keys.DRIVE_EMAIL] = email
            prefs[Keys.DRIVE_NAME] = name
            if (photoUrl != null) {
                prefs[Keys.DRIVE_PHOTO_URL] = photoUrl
            } else {
                prefs.remove(Keys.DRIVE_PHOTO_URL)
            }
        }
    }

    suspend fun clearDriveAccount() {
        context.applicationContext.dataStore.edit { prefs ->
            prefs.remove(Keys.DRIVE_SUB)
            prefs.remove(Keys.DRIVE_EMAIL)
            prefs.remove(Keys.DRIVE_NAME)
            prefs.remove(Keys.DRIVE_PHOTO_URL)
            prefs.remove(Keys.LAST_DRIVE_FILE_ID)
            prefs.remove(Keys.LAST_SYNCED_SIGNATURE)
            prefs.remove(Keys.LAST_SYNCED_REMOTE_UPDATED_AT)
            prefs.remove(Keys.LAST_DRIVE_BACKUP_AT)
        }
    }

    suspend fun updateAutoDriveBackup(enabled: Boolean) {
        context.applicationContext.dataStore.edit { prefs ->
            prefs[Keys.AUTO_DRIVE_BACKUP] = enabled
        }
    }

    suspend fun recordSuccessfulDriveSync(
        fileId: String,
        remoteUpdatedAt: Long,
        signature: String,
        syncedAt: Long = System.currentTimeMillis()
    ) {
        context.applicationContext.dataStore.edit { prefs ->
            prefs[Keys.LAST_DRIVE_FILE_ID] = fileId
            prefs[Keys.LAST_SYNCED_REMOTE_UPDATED_AT] = remoteUpdatedAt
            prefs[Keys.LAST_SYNCED_SIGNATURE] = signature
            prefs[Keys.LAST_DRIVE_BACKUP_AT] = syncedAt
        }
    }

    suspend fun clearRemoteFileReference() {
        context.applicationContext.dataStore.edit { prefs ->
            prefs.remove(Keys.LAST_DRIVE_FILE_ID)
        }
    }
}
