package tn.rnu.isetr.nutritionfitness.data.repository

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import java.lang.reflect.Type

/**
 * Helpers de parsing tolérant partagés par les repositories de suivi sportif.
 * Le backend peut renvoyer une racine tableau ou un objet enveloppe dont la
 * liste se trouve sous plusieurs clés possibles ; Gson est celui de
 * RetrofitClient (TypeAdapter LocalDateTime inclus).
 */
object JsonTreeParsers {

    /** java.util.List<clazz> en java.lang.reflect.Type, sans ctor protégé. */
    fun listTypeOf(clazz: Class<*>): Type =
        com.google.gson.reflect.TypeToken.getParameterized(List::class.java, clazz).type

    /** Désérialise un élément JSON (tableau) en List<T> ; jamais null ni crash. */
    fun <T> parseList(element: JsonElement?, type: Type): List<T> {
        if (element == null || element.isJsonNull || !element.isJsonArray) return emptyList()
        return try {
            @Suppress("UNCHECKED_CAST")
            tn.rnu.isetr.nutritionfitness.data.remote.RetrofitClient.gson
                .fromJson<List<T>>(element, type) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    /** Désérialise un objet JSON en T? ; null silencieux en cas d'échec. */
    fun <T> parseOne(element: JsonElement?, clazz: Class<T>): T? {
        if (element == null || element.isJsonNull) return null
        return try {
            tn.rnu.isetr.nutritionfitness.data.remote.RetrofitClient.gson.fromJson(element, clazz)
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Extrait une liste depuis le corps d'une réponse :
     * racine tableau, ou objet enveloppe contenant la liste sous l'une des
     * clés candidates.
     */
    fun <T> listFromBody(body: JsonElement?, type: Type, vararg containerKeys: String): List<T> {
        if (body == null || body.isJsonNull) return emptyList()
        if (body.isJsonArray) return parseList(body, type)
        if (body.isJsonObject) {
            val obj = body.asJsonObject
            for (key in containerKeys) {
                val e = obj.get(key)
                if (e != null && e.isJsonArray) return parseList(e, type)
            }
        }
        return emptyList()
    }

    // ── Accès tolérant aux champs d'un JsonObject ────────────────────────────

    fun pick(obj: JsonObject, vararg keys: String): JsonElement? {
        for (k in keys) {
            val e = obj.get(k)
            if (e != null && !e.isJsonNull) return e
        }
        return null
    }

    fun pickDouble(obj: JsonObject, vararg keys: String): Double? {
        val e = pick(obj, *keys) ?: return null
        return try { e.asDouble } catch (_: Exception) { null }
    }

    fun pickInt(obj: JsonObject, vararg keys: String): Int? =
        pickDouble(obj, *keys)?.toInt()

    fun pickString(obj: JsonObject, vararg keys: String): String? {
        val e = pick(obj, *keys) ?: return null
        return try { e.asString } catch (_: Exception) { null }
    }
}
