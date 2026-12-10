package tn.rnu.isetr.nutritionfitness.data.local

import android.content.Context
import android.content.SharedPreferences
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

data class SavedProContact(
    val proId: Int,
    val proNom: String,
    val proType: String = "nutritionniste"
)

interface MessagingContactsSource {
    fun getContacts(): List<SavedProContact>
    fun saveContact(contact: SavedProContact)
    fun removeContact(proId: Int)
}

/**
 * Stockage local (SharedPreferences, isolé par e-mail de session) des professionnels
 * associés au client pour la messagerie, en complément des endpoints backend.
 */
class MessagingContactsStore(
    context: Context,
    private val sessionStore: SessionStore
) : MessagingContactsSource {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val gson = Gson()
    private val listType = object : TypeToken<List<SavedProContact>>() {}.type

    override fun getContacts(): List<SavedProContact> {
        val raw = prefs.getString(currentKey(), null) ?: return emptyList()
        return try {
            gson.fromJson<List<SavedProContact>>(raw, listType).orEmpty()
        } catch (_: Exception) {
            emptyList()
        }
    }

    override fun saveContact(contact: SavedProContact) {
        val updated = getContacts()
            .filterNot { it.proId == contact.proId } + contact
        prefs.edit().putString(currentKey(), gson.toJson(updated)).apply()
    }

    override fun removeContact(proId: Int) {
        val updated = getContacts().filterNot { it.proId == proId }
        prefs.edit().putString(currentKey(), gson.toJson(updated)).apply()
    }

    private fun currentKey(): String {
        val email = sessionStore.getUserEmail().trim().lowercase()
        return if (email.isBlank()) "contacts_default" else "contacts_$email"
    }

    companion object {
        private const val PREFS_NAME = "nutrifit_messaging_contacts"
    }
}
