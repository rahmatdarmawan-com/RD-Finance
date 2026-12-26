package com.example.core.database

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.rdPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "rd_finance_prefs"
)

data class UserPreferences(
    val onboardingCompleted: Boolean = false,
    val activeWorkspaceId: String? = null,
    val hideBalanceDefault: Boolean = false,
    val reduceMotion: Boolean = false,
    val appLockEnabled: Boolean = false,
    val lockTimeoutSeconds: Int = 0, // 0 = langsung, 60 = 1 menit, 300 = 5 menit
    val pinHashBase64: String? = null,
    val pinSaltBase64: String? = null,
    val aiConsentAccepted: Boolean = false,
    val aiShareAggregateSummary: Boolean = true,
    val goldPricePerGramIdr: Long = DEFAULT_GOLD_PRICE_PER_GRAM_IDR,
    val haulStartDateMillis: Long? = null
) {
    val hasPinConfigured: Boolean get() = !pinHashBase64.isNullOrBlank() && !pinSaltBase64.isNullOrBlank()

    companion object {
        /** Acuan harga emas per gram (Desember 2026) untuk estimasi nisab 85 gram. */
        const val DEFAULT_GOLD_PRICE_PER_GRAM_IDR = 2_500_000L
        const val NISAB_GOLD_GRAMS = 85L
        const val HAUL_DAYS_HIJRI = 354L
    }
}

class UserPreferencesDataStore(private val context: Context) {

    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val ACTIVE_WORKSPACE_ID = stringPreferencesKey("active_workspace_id")
        val HIDE_BALANCE_DEFAULT = booleanPreferencesKey("hide_balance_default")
        val REDUCE_MOTION = booleanPreferencesKey("reduce_motion")
        val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        val LOCK_TIMEOUT_SECONDS = intPreferencesKey("lock_timeout_seconds")
        val PIN_HASH = stringPreferencesKey("pin_hash_b64")
        val PIN_SALT = stringPreferencesKey("pin_salt_b64")
        val AI_CONSENT_ACCEPTED = booleanPreferencesKey("ai_consent_accepted")
        val AI_SHARE_AGGREGATE_SUMMARY = booleanPreferencesKey("ai_share_aggregate_summary")
        val GOLD_PRICE_PER_GRAM_IDR = longPreferencesKey("gold_price_per_gram_idr")
        val HAUL_START_DATE_MILLIS = longPreferencesKey("haul_start_date_millis")
    }

    val preferencesFlow: Flow<UserPreferences> = context.rdPreferencesDataStore.data.map { prefs ->
        val rawGold = prefs[Keys.GOLD_PRICE_PER_GRAM_IDR] ?: UserPreferences.DEFAULT_GOLD_PRICE_PER_GRAM_IDR
        val safeGold = if (rawGold > 0L) rawGold else UserPreferences.DEFAULT_GOLD_PRICE_PER_GRAM_IDR
        val rawHaul = prefs[Keys.HAUL_START_DATE_MILLIS]
        UserPreferences(
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            activeWorkspaceId = prefs[Keys.ACTIVE_WORKSPACE_ID],
            hideBalanceDefault = prefs[Keys.HIDE_BALANCE_DEFAULT] ?: false,
            reduceMotion = prefs[Keys.REDUCE_MOTION] ?: false,
            appLockEnabled = prefs[Keys.APP_LOCK_ENABLED] ?: false,
            lockTimeoutSeconds = prefs[Keys.LOCK_TIMEOUT_SECONDS] ?: 0,
            pinHashBase64 = prefs[Keys.PIN_HASH],
            pinSaltBase64 = prefs[Keys.PIN_SALT],
            aiConsentAccepted = prefs[Keys.AI_CONSENT_ACCEPTED] ?: false,
            aiShareAggregateSummary = prefs[Keys.AI_SHARE_AGGREGATE_SUMMARY] ?: true,
            goldPricePerGramIdr = safeGold,
            haulStartDateMillis = rawHaul?.takeIf { it > 0L }
        )
    }

    suspend fun setOnboardingCompleted(completed: Boolean, workspaceId: String?) {
        context.rdPreferencesDataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_COMPLETED] = completed
            if (workspaceId != null) prefs[Keys.ACTIVE_WORKSPACE_ID] = workspaceId
        }
    }

    suspend fun setActiveWorkspaceId(workspaceId: String) {
        context.rdPreferencesDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_WORKSPACE_ID] = workspaceId
        }
    }

    suspend fun setHideBalanceDefault(hidden: Boolean) {
        context.rdPreferencesDataStore.edit { prefs ->
            prefs[Keys.HIDE_BALANCE_DEFAULT] = hidden
        }
    }

    suspend fun setReduceMotion(enabled: Boolean) {
        context.rdPreferencesDataStore.edit { prefs ->
            prefs[Keys.REDUCE_MOTION] = enabled
        }
    }

    suspend fun setAppLockEnabled(enabled: Boolean) {
        context.rdPreferencesDataStore.edit { prefs ->
            prefs[Keys.APP_LOCK_ENABLED] = enabled
        }
    }

    suspend fun setLockTimeoutSeconds(seconds: Int) {
        context.rdPreferencesDataStore.edit { prefs ->
            prefs[Keys.LOCK_TIMEOUT_SECONDS] = seconds
        }
    }

    suspend fun setPinHash(hashBase64: String, saltBase64: String) {
        context.rdPreferencesDataStore.edit { prefs ->
            prefs[Keys.PIN_HASH] = hashBase64
            prefs[Keys.PIN_SALT] = saltBase64
        }
    }

    suspend fun setAiConsent(accepted: Boolean, shareAggregateSummary: Boolean) {
        context.rdPreferencesDataStore.edit { prefs ->
            prefs[Keys.AI_CONSENT_ACCEPTED] = accepted
            prefs[Keys.AI_SHARE_AGGREGATE_SUMMARY] = shareAggregateSummary
        }
    }

    suspend fun setAiShareAggregateSummary(share: Boolean) {
        context.rdPreferencesDataStore.edit { prefs ->
            prefs[Keys.AI_SHARE_AGGREGATE_SUMMARY] = share
        }
    }

    suspend fun setGoldPricePerGramIdr(priceIdr: Long) {
        if (priceIdr <= 0L) return
        context.rdPreferencesDataStore.edit { prefs ->
            prefs[Keys.GOLD_PRICE_PER_GRAM_IDR] = priceIdr
        }
    }

    suspend fun setHaulStartDateMillis(startMillis: Long?) {
        context.rdPreferencesDataStore.edit { prefs ->
            if (startMillis == null || startMillis <= 0L) {
                prefs.remove(Keys.HAUL_START_DATE_MILLIS)
            } else {
                prefs[Keys.HAUL_START_DATE_MILLIS] = startMillis
            }
        }
    }

    suspend fun clearPin() {
        context.rdPreferencesDataStore.edit { prefs ->
            prefs.remove(Keys.PIN_HASH)
            prefs.remove(Keys.PIN_SALT)
            prefs[Keys.APP_LOCK_ENABLED] = false
        }
    }

    suspend fun clearAll() {
        context.rdPreferencesDataStore.edit { it.clear() }
    }
}
