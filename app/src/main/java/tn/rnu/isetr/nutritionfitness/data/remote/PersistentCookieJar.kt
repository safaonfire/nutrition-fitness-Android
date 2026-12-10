package tn.rnu.isetr.nutritionfitness.data.remote

import android.content.Context
import android.content.SharedPreferences
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl

/**
 * CookieJar persistant stockant les cookies de session (ex: JSESSIONID Spring Boot)
 * dans SharedPreferences afin de maintenir la session HTTP après fermeture de l'application.
 */
class PersistentCookieJar(context: Context) : CookieJar {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val gson = Gson()
    private val lock = Any()

    private data class SerializableCookie(
        val name: String,
        val value: String,
        val expiresAt: Long,
        val domain: String,
        val path: String,
        val secure: Boolean,
        val httpOnly: Boolean,
        val hostOnly: Boolean
    ) {
        fun toOkHttpCookie(): Cookie {
            val builder = Cookie.Builder()
                .name(name)
                .value(value)
                .expiresAt(expiresAt)
                .path(path)
            if (hostOnly) builder.hostOnlyDomain(domain) else builder.domain(domain)
            if (secure) builder.secure()
            if (httpOnly) builder.httpOnly()
            return builder.build()
        }

        companion object {
            fun from(cookie: Cookie) = SerializableCookie(
                name = cookie.name,
                value = cookie.value,
                expiresAt = cookie.expiresAt,
                domain = cookie.domain,
                path = cookie.path,
                secure = cookie.secure,
                httpOnly = cookie.httpOnly,
                hostOnly = cookie.hostOnly
            )
        }
    }

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        synchronized(lock) {
            val existing = loadAll().toMutableList()
            val now = System.currentTimeMillis()
            // Remplace les cookies du même (name, domain, path) et purge les expirés
            for (newCookie in cookies) {
                existing.removeAll {
                    it.name == newCookie.name &&
                        it.domain == newCookie.domain &&
                        it.path == newCookie.path
                }
                if (newCookie.expiresAt > now) {
                    existing.add(SerializableCookie.from(newCookie))
                }
            }
            existing.removeAll { it.expiresAt <= now }
            saveAll(existing)
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        synchronized(lock) {
            val now = System.currentTimeMillis()
            val all = loadAll()
            val valid = all.filter { it.expiresAt > now }
            if (valid.size != all.size) {
                saveAll(valid)
            }
            return valid.map { it.toOkHttpCookie() }.filter { it.matches(url) }
        }
    }

    fun clear() {
        synchronized(lock) {
            prefs.edit().remove(KEY_COOKIES).apply()
        }
    }

    private fun loadAll(): List<SerializableCookie> {
        val raw = prefs.getString(KEY_COOKIES, null) ?: return emptyList()
        return try {
            val type = object : TypeToken<List<SerializableCookie>>() {}.type
            gson.fromJson<List<SerializableCookie>>(raw, type) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveAll(cookies: List<SerializableCookie>) {
        prefs.edit().putString(KEY_COOKIES, gson.toJson(cookies)).apply()
    }

    companion object {
        private const val PREFS_NAME = "nutrifit_cookies_prefs"
        private const val KEY_COOKIES = "cookies_json"
    }
}
