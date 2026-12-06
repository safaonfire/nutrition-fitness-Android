package tn.rnu.isetr.nutritionfitness.data

import com.google.gson.JsonObject
import org.json.JSONObject
import retrofit2.Response

/** Parses a Retrofit Response<JsonObject> into a NetworkResult. */
fun <T> Response<JsonObject>.toResult(transform: (JsonObject) -> T): NetworkResult<T> =
    if (isSuccessful) {
        val body = body()
        if (body != null) NetworkResult.Success(transform(body))
        else NetworkResult.Error("Empty response from server.")
    } else {
        val rawError = errorBody()?.string()
        val message = try {
            JSONObject(rawError ?: "{}").optString("message", "")
        } catch (_: Exception) { "" }
        NetworkResult.Error(
            if (message.isNotBlank()) "HTTP ${code()}: $message"
            else "Request failed (HTTP ${code()})."
        )
    }

/** Variant for responses whose body is not needed. */
fun Response<JsonObject>.toUnitResult(): NetworkResult<Unit> =
    toResult { Unit }

/** Safe JSON string accessor. */
fun JsonObject.str(key: String): String =
    get(key)?.takeUnless { it.isJsonNull }?.asString ?: ""
