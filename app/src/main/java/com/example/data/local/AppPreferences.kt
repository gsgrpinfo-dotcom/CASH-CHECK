package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.CurrencyOption
import com.example.model.DateFormatOption
import com.example.model.UserSettings
import java.security.MessageDigest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "cashbook_local_prefs")

class AppPreferences(private val context: Context) {

  private object Keys {
    val DATE_FORMAT = stringPreferencesKey("date_format")
    val CURRENCY_CODE = stringPreferencesKey("currency_code")
    val CURRENCY_SYMBOL = stringPreferencesKey("currency_symbol")
    val DEFAULT_BUSINESS_ID = stringPreferencesKey("default_business_id")
    val SELECTED_BUSINESS_ID = stringPreferencesKey("selected_business_id")
    val PIN_ENABLED = booleanPreferencesKey("pin_enabled")
    val PIN_HASH = stringPreferencesKey("pin_hash")
    val HAS_SEEDED_STARTER = booleanPreferencesKey("has_seeded_starter")
  }

  val userSettingsFlow: Flow<UserSettings> =
    context.dataStore.data.map { prefs ->
      val fmt = DateFormatOption.fromWire(prefs[Keys.DATE_FORMAT]).wireValue
      val curr = CurrencyOption.fromCode(prefs[Keys.CURRENCY_CODE])
      val sym = prefs[Keys.CURRENCY_SYMBOL]?.takeIf { it.isNotBlank() } ?: curr.symbol
      val defBiz = prefs[Keys.DEFAULT_BUSINESS_ID]?.takeIf { it.isNotBlank() }
        ?: prefs[Keys.SELECTED_BUSINESS_ID]?.takeIf { it.isNotBlank() }
      UserSettings(
        id = "local_settings",
        dateFormat = fmt,
        currencyCode = curr.code,
        currencySymbol = sym,
        defaultBusinessId = defBiz,
        pinEnabled = prefs[Keys.PIN_ENABLED] == true && !prefs[Keys.PIN_HASH].isNullOrBlank(),
      )
    }

  val selectedBusinessIdFlow: Flow<String?> =
    context.dataStore.data.map { prefs ->
      prefs[Keys.SELECTED_BUSINESS_ID]?.takeIf { it.isNotBlank() }
        ?: prefs[Keys.DEFAULT_BUSINESS_ID]?.takeIf { it.isNotBlank() }
    }

  val pinEnabledFlow: Flow<Boolean> =
    context.dataStore.data.map { prefs ->
      prefs[Keys.PIN_ENABLED] == true && !prefs[Keys.PIN_HASH].isNullOrBlank()
    }

  suspend fun getCurrentSettings(): UserSettings = userSettingsFlow.first()

  suspend fun hasSeededStarter(): Boolean =
    context.dataStore.data.first()[Keys.HAS_SEEDED_STARTER] == true

  suspend fun markStarterSeeded() {
    context.dataStore.edit { it[Keys.HAS_SEEDED_STARTER] = true }
  }

  suspend fun saveSettings(
    dateFormat: DateFormatOption,
    currency: CurrencyOption,
    defaultBusinessId: String?,
  ) {
    context.dataStore.edit { prefs ->
      prefs[Keys.DATE_FORMAT] = dateFormat.wireValue
      prefs[Keys.CURRENCY_CODE] = currency.code
      prefs[Keys.CURRENCY_SYMBOL] = currency.symbol
      if (!defaultBusinessId.isNullOrBlank()) {
        prefs[Keys.DEFAULT_BUSINESS_ID] = defaultBusinessId
      }
    }
  }

  suspend fun saveSelectedBusinessId(businessId: String?) {
    context.dataStore.edit { prefs ->
      if (businessId.isNullOrBlank()) prefs.remove(Keys.SELECTED_BUSINESS_ID)
      else prefs[Keys.SELECTED_BUSINESS_ID] = businessId
    }
  }

  suspend fun saveDefaultBusinessId(businessId: String?) {
    context.dataStore.edit { prefs ->
      if (businessId.isNullOrBlank()) {
        prefs.remove(Keys.DEFAULT_BUSINESS_ID)
      } else {
        prefs[Keys.DEFAULT_BUSINESS_ID] = businessId
        prefs[Keys.SELECTED_BUSINESS_ID] = businessId
      }
    }
  }

  suspend fun setPin(pin: String) {
    require(pin.length == 4 && pin.all { it.isDigit() }) { "PIN must be 4 digits." }
    val hash = hashPin(pin)
    context.dataStore.edit { prefs ->
      prefs[Keys.PIN_HASH] = hash
      prefs[Keys.PIN_ENABLED] = true
    }
  }

  suspend fun disablePin() {
    context.dataStore.edit { prefs ->
      prefs[Keys.PIN_ENABLED] = false
      prefs.remove(Keys.PIN_HASH)
    }
  }

  suspend fun verifyPin(pin: String): Boolean {
    val saved = context.dataStore.data.first()[Keys.PIN_HASH] ?: return true
    return saved == hashPin(pin)
  }

  private fun hashPin(pin: String): String {
    val digest = MessageDigest.getInstance("SHA-256")
    val bytes = digest.digest("cashbook_pro_pin_salt_v1:$pin".toByteArray(Charsets.UTF_8))
    return bytes.joinToString("") { "%02x".format(it) }
  }
}
