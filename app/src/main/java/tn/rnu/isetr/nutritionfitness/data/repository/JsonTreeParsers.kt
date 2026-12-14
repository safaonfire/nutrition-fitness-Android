package tn.rnu.isetr.nutritionfitness.data.repository

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.reflect.TypeToken
import retrofit2.Response
import tn.rnu.isetr.nutritionfitness.data.remote.RetrofitClient
import tn.rnu.isetr.nutritionfitness.model.Resource

/**
 * Helpers de parsing tolérant partagés par les repositories de suivi sportif :
 * le backend peut renvoyer soit une racine tableau, soit un objet enveloppe
 * dont la liste se trouve sous plusieurs clés possibles.
 */
object JsonTreeParsers {

    inline fun <reified T> parseBody(body: com.google.gson.JsonElement?, clazz: Class<T>): T? {
        if (body == null || body.isJsonNull) return null
        return try {
            RetrofitClient.gson.fromJson(body, clazz)
        } catch (_: Exception) {
            null
        }
    }

    inline fun <reified T> parseListElement(element: JsonElement?, listType: TypeToken<List<T>>): List<T> {
        if (element == null || element.isJsonNull) return emptyList()
        return try {
            if (element.isJsonArray) {
                RetrofitClient.gson.fromJson(element, listType.type) ?: emptyList()
            } else {
                emptyList()
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    /** Retourne le premier champ présent parmi les clés candidates. */
    fun JsonObject.pick(vararg keys: String): JsonElement? {
        for (k in keys) {
            val e = get(k)
            if (e != null && !e.isJsonNull) return e
        }
        return null
    }

    fun JsonObject.pickDouble(vararg keys: String): Double? {
        val e = pick(*keys) ?: return null
        return try {
            if (e.isJsonPrimitive) e.asDouble else null
        } catch (_: Exception) { null }
    }

    fun JsonObject.pickInt(vararg keys: String): Int? {
        val d = pickDouble(*keys) ?: return null
        return d.toInt()
    }

    fun JsonObject.pickString(vararg keys: String): String? {
        val e = pick(*keys) ?: return null
        return try {
            if (e.isJsonPrimitive) e.asString else null
        } catch (_: Exception) { null }
    }

    /**
     * Extrait une liste depuis une réponse : soit la racine est un tableau,
     * soit c'est un objet contenant la liste sous l'une des clés candidates.
     */
    inline fun <reified T> Response<JsonObject>.extractList(
        vararg containerKeys: String,
        listType: TypeToken<List<T>>
    ): List<T> {
        val root: JsonElement = body() ?: return emptyList()
        if (root.isJsonArray) return parseListElement(root, listType)
        if (root.isJsonObject) {
            for (key in containerKeys) {
                val e = root.asJsonObject.get(key)
                if (e != null && e.isJsonArray) return parseListElement(e, listType)
            }
        }
        return emptyList()
    }

    /** Erreur HTTP → Resource.Error avec message serveur (utile pour 400). */
    fun <T> httpError(response: Response<JsonObject>, fallback: String): Resource.Error =
        NetworkErrorParser.toHttpError(response, fallback = fallback)
}
