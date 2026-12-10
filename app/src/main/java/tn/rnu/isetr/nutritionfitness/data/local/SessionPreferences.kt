package tn.rnu.isetr.nutritionfitness.data.local

import android.content.Context
import android.content.SharedPreferences

interface SessionStore {
    fun saveSession(email: String, token: String)
    fun isLoggedIn(): Boolean
    fun getUserEmail(): String
    fun getToken(): String
    fun clearSession()
}

/**
 * Stockage persistant léger du statut de session et du jeton/email actif dans SharedPreferences,
 * complémentaire à l'entité Room UserEntity.
 */
class SessionPreferences(context: Context) : SessionStore {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun saveSession(email: String, token: String) {
        prefs.edit()
            .putBoolean(KEY_IS_LOGGED_IN, true)
            .putString(KEY_USER_EMAIL, email)
            .putString(KEY_TOKEN, token)
            .apply()
    }

    override fun isLoggedIn(): Boolean = prefs.getBoolean(KEY_IS_LOGGED_IN, false)

    override fun getUserEmail(): String = prefs.getString(KEY_USER_EMAIL, "").orEmpty()

    override fun getToken(): String = prefs.getString(KEY_TOKEN, "").orEmpty()

    override fun clearSession() {
        prefs.edit().clear().apply()
    }

    companion object {
        private const val PREFS_NAME = "nutrifit_session_prefs"
        private const val KEY_IS_LOGGED_IN = "is_logged_in"
        private const val KEY_USER_EMAIL = "user_email"
        private const val KEY_TOKEN = "session_token"
    }
}
