package com.orbitcast.core.server

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import java.security.SecureRandom

data class HostAuthState(val pinEnabled: Boolean, val pin: String)

/** The Host's access PIN. On by default; the server reads it on every request, so changes apply instantly. */
class HostSettings(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("orbitcast_host", Context.MODE_PRIVATE)
    private val random = SecureRandom()

    private val _state = MutableStateFlow(
        HostAuthState(
            pinEnabled = prefs.getBoolean(KEY_ENABLED, true),
            pin = prefs.getString(KEY_PIN, null) ?: newPin().also { prefs.edit().putString(KEY_PIN, it).apply() },
        ),
    )
    val state: StateFlow<HostAuthState> = _state

    /** The PIN clients must present, or null when protection is switched off. */
    fun activePin(): String? = _state.value.takeIf { it.pinEnabled }?.pin

    fun setPinEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ENABLED, enabled).apply()
        _state.update { it.copy(pinEnabled = enabled) }
    }

    fun regeneratePin() {
        val pin = newPin()
        prefs.edit().putString(KEY_PIN, pin).apply()
        _state.update { it.copy(pin = pin) }
    }

    private fun newPin(): String = (random.nextInt(900_000) + 100_000).toString()

    private companion object {
        const val KEY_ENABLED = "pin_enabled"
        const val KEY_PIN = "pin"
    }
}
