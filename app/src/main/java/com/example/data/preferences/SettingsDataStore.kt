package com.example.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.local.CurrencyCode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "juwayote_settings")

/**
 * Préférences utilisateur locales stockées via Jetpack DataStore.
 */
data class UserSettings(
    val isSetupComplete: Boolean = false,
    val defaultCurrency: CurrencyCode = CurrencyCode.CDF,
    val usdToCdfRate: Double = 2850.0,
    val dailyReportReminderEnabled: Boolean = true,
    val morning7amTopSpenderEnabled: Boolean = true,
    val authorNotes: String = ""
)

class SettingsDataStore(private val context: Context) {
    private object Keys {
        val SETUP_COMPLETE = booleanPreferencesKey("setup_complete")
        val DEFAULT_CURRENCY = stringPreferencesKey("default_currency")
        val USD_TO_CDF_RATE = doublePreferencesKey("usd_to_cdf_rate")
        val DAILY_REMINDER = booleanPreferencesKey("daily_reminder")
        val MORNING_7AM = booleanPreferencesKey("morning_7am")
        val AUTHOR_NOTES = stringPreferencesKey("author_notes")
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
            authorNotes = prefs[Keys.AUTHOR_NOTES] ?: ""
        )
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

    suspend fun updateAuthorNotes(notes: String) {
        context.applicationContext.dataStore.edit { prefs ->
            prefs[Keys.AUTHOR_NOTES] = notes
        }
    }
}
