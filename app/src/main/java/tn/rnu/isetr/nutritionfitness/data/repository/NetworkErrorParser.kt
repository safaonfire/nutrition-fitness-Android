package tn.rnu.isetr.nutritionfitness.data.repository

import com.google.gson.JsonParser
import retrofit2.Response
import tn.rnu.isetr.nutritionfitness.model.Resource
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * Utilitaire centralisé pour analyser les erreurs HTTP (4xx/5xx) et exceptions réseau Retrofit
 * dans l'ensemble des Repositories.
 */
object NetworkErrorParser {

    fun extractServerMessage(rawErrorBody: String?): String {
        if (rawErrorBody.isNullOrBlank()) return ""
        return try {
            val element = JsonParser.parseString(rawErrorBody)
            if (element.isJsonObject) {
                val msg = element.asJsonObject.get("message")
                if (msg != null && !msg.isJsonNull) msg.asString.trim() else ""
            } else {
                ""
            }
        } catch (_: Exception) {
            ""
        }
    }

    fun <T> toHttpError(
        response: Response<T>,
        fallback: String = "La requête a échoué. Vérifiez le serveur et les données saisies."
    ): Resource.Error {
        val code = response.code()
        val raw = try {
            response.errorBody()?.string()
        } catch (_: Exception) {
            null
        }
        val serverMsg = extractServerMessage(raw)
        val isUnauthorized = code == 401
        val finalMessage = when {
            isUnauthorized -> serverMsg.ifBlank { "Votre session a expiré. Veuillez vous reconnecter." }
            serverMsg.isNotBlank() -> serverMsg
            code >= 500 -> "Erreur interne du serveur. Réessayez plus tard."
            else -> fallback
        }
        return Resource.Error(message = finalMessage, isUnauthorized = isUnauthorized)
    }

    fun toExceptionError(e: Exception): Resource.Error {
        val message = when (e) {
            is SocketTimeoutException -> "Délai de connexion dépassé. Vérifiez que le serveur est démarré."
            is UnknownHostException, is ConnectException -> "Serveur inaccessible. Vérifiez votre connexion réseau."
            is IOException -> "Erreur réseau : ${e.message ?: "connexion interrompue"}."
            else -> "Erreur inattendue : ${e.message ?: "opération impossible"}."
        }
        return Resource.Error(message = message, isUnauthorized = false)
    }
}
