package com.example.data.backup

import android.content.Context
import android.os.Bundle
import com.google.firebase.Firebase
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.analytics.analytics

/**
 * Journalisation analytique Firebase Analytics respectueuse de la vie privée :
 * - Fonctionne sans bloquer le mode hors ligne (les événements sont mis en file locale par le SDK).
 * - Ne collecte JAMAIS les montants, les codes PIN, les notes ou les noms d'entités/produits.
 */
class JuwayoteAnalytics(context: Context) {

    private val analytics: FirebaseAnalytics by lazy {
        Firebase.analytics
    }

    init {
        // S'assure que le contexte applicatif est prêt pour l'initialisation paresseuse
        context.applicationContext
    }

    fun logScreenView(screenName: String) {
        val bundle = Bundle().apply {
            putString(FirebaseAnalytics.Param.SCREEN_NAME, screenName)
            putString(FirebaseAnalytics.Param.SCREEN_CLASS, "MainActivity")
        }
        runCatching { analytics.logEvent(FirebaseAnalytics.Event.SCREEN_VIEW, bundle) }
    }

    fun logOnboardingCompleted(defaultCurrency: String) {
        val bundle = Bundle().apply {
            putString("default_currency", defaultCurrency)
        }
        runCatching { analytics.logEvent("juwayote_onboarding_completed", bundle) }
    }

    fun logExpenseRecorded(currency: String) {
        val bundle = Bundle().apply {
            putString(FirebaseAnalytics.Param.CURRENCY, currency)
        }
        runCatching { analytics.logEvent("juwayote_expense_recorded", bundle) }
    }

    fun logPdfExported(mode: String) {
        val bundle = Bundle().apply {
            putString("export_mode", mode)
        }
        runCatching { analytics.logEvent("juwayote_pdf_exported", bundle) }
    }

    fun logJsonBackupAction(action: String, mode: String? = null) {
        val bundle = Bundle().apply {
            putString("action", action)
            if (mode != null) putString("restore_mode", mode)
        }
        runCatching { analytics.logEvent("juwayote_json_backup", bundle) }
    }

    fun logCloudBackupAction(action: String, mode: String? = null) {
        val bundle = Bundle().apply {
            putString("action", action)
            if (mode != null) putString("restore_mode", mode)
        }
        runCatching { analytics.logEvent("juwayote_cloud_backup", bundle) }
    }

    fun logPinAction(action: String) {
        val bundle = Bundle().apply {
            putString("action", action)
        }
        runCatching { analytics.logEvent("juwayote_pin_security", bundle) }
    }
}
