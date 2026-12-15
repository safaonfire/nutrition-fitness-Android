package tn.rnu.isetr.nutritionfitness.data.remote

import android.content.Context
import com.google.gson.GsonBuilder
import com.google.gson.JsonDeserializationContext
import com.google.gson.JsonDeserializer
import com.google.gson.JsonElement
import com.google.gson.JsonParseException
import com.google.gson.JsonSerializationContext
import com.google.gson.JsonSerializer
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import tn.rnu.isetr.nutritionfitness.data.local.SessionPreferences
import java.lang.reflect.Type
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

object RetrofitClient {
    // Android Emulator -> host computer. For a physical phone, replace with your PC's LAN IP.
    private const val BASE_URL = "http://10.0.2.2:8081/"
    const val COOKIE_SESSION_MARKER = "COOKIE_SESSION"

    private lateinit var cookieJar: PersistentCookieJar
    private lateinit var sessionPreferences: SessionPreferences
    private var initialized = false

    @Synchronized
    fun init(context: Context) {
        if (initialized) return
        val appContext = context.applicationContext
        cookieJar = PersistentCookieJar(appContext)
        sessionPreferences = SessionPreferences(appContext)
        initialized = true
    }

    fun clearCookies() {
        if (::cookieJar.isInitialized) {
            cookieJar.clear()
        }
    }

    private val lenientDoubleDeserializer = JsonDeserializer<Double?> { json: JsonElement, _: Type, _: JsonDeserializationContext ->
        if (json.isJsonNull) null
        else try {
            json.asDouble
        } catch (_: Exception) {
            try {
                json.asString.trim().toDoubleOrNull()
            } catch (_: Exception) {
                null
            }
        }
    }

    private val lenientIntDeserializer = JsonDeserializer<Int?> { json: JsonElement, _: Type, _: JsonDeserializationContext ->
        if (json.isJsonNull) null
        else try {
            json.asInt
        } catch (_: Exception) {
            try {
                json.asString.trim().toIntOrNull()
            } catch (_: Exception) {
                null
            }
        }
    }

    /**
     * TypeAdapter LocalDateTime (ISO-8601) : accepte "AAAA-MM-JJTHH:mm[:ss]"
     * ainsi que les dates seules "AAAA-MM-JJ" renvoyées par le backend.
     */
    private val localDateTimeAdapter = object : JsonSerializer<LocalDateTime>, JsonDeserializer<LocalDateTime> {
        private val isoFormatter = DateTimeFormatter.ISO_LOCAL_DATE_TIME

        override fun serialize(src: LocalDateTime, typeOfSrc: Type, context: JsonSerializationContext): com.google.gson.JsonElement =
            com.google.gson.JsonPrimitive(src.format(isoFormatter))

        override fun deserialize(
            json: com.google.gson.JsonElement,
            typeOfT: Type,
            context: JsonDeserializationContext
        ): LocalDateTime? {
            val raw = try { json.asString.trim() } catch (_: Exception) { return null }
            if (raw.isEmpty()) return null
            return try {
                LocalDateTime.parse(raw, isoFormatter)
            } catch (_: Exception) {
                try {
                    java.time.LocalDate.parse(raw).atStartOfDay()
                } catch (_: Exception) {
                    try {
                        LocalDateTime.parse(raw.substring(0, 19))
                    } catch (_: Exception) {
                        throw JsonParseException("Date illisible : $raw")
                    }
                }
            }
        }
    }

    val gson: com.google.gson.Gson by lazy { gsonBuilder.create() }

    private val gsonBuilder = GsonBuilder()
        .disableHtmlEscaping()
        .registerTypeAdapter(LocalDateTime::class.java, localDateTimeAdapter)
        .registerTypeAdapter(Double::class.javaObjectType, lenientDoubleDeserializer)
        .registerTypeAdapter(Int::class.javaObjectType, lenientIntDeserializer)

    private val authHeaderInterceptor = Interceptor { chain ->
        val original = chain.request()
        val token = if (::sessionPreferences.isInitialized) sessionPreferences.getToken() else ""
        val requestBuilder = original.newBuilder()
            .header("Accept", "application/json; charset=utf-8")
            .header("Accept-Charset", "utf-8")
        if (token.isNotBlank() && token != COOKIE_SESSION_MARKER) {
            requestBuilder.header("Authorization", "Bearer $token")
        }
        chain.proceed(requestBuilder.build())
    }

    /** Forces UTF-8 on every response that lacks an explicit charset. */
    private val utf8Interceptor = Interceptor { chain ->
        val response = chain.proceed(chain.request())
        val contentType = response.header("Content-Type") ?: ""
        if ("charset" !in contentType.lowercase() && "application/json" in contentType.lowercase()) {
            val body = response.body
            if (body != null) {
                val bytes = body.bytes()
                val fixedBody = bytes.toResponseBody("application/json; charset=utf-8".toMediaType())
                return@Interceptor response.newBuilder().body(fixedBody).build()
            }
        }
        response
    }

    private val client: OkHttpClient by lazy {
        check(initialized) { "RetrofitClient.init(context) doit être appelé dans NutriFitApplication." }
        OkHttpClient.Builder()
            .cookieJar(cookieJar)
            .addInterceptor(authHeaderInterceptor)
            .addInterceptor(utf8Interceptor)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    /** Client HTTP partagé (chargement des photos d'exercices servies par le backend). */
    val httpClient: OkHttpClient get() = client

    /**
     * URL complète d'une photo d'exercice servie par le backend
     * (GET {BASE_URL}exercices/{photo}). Le nom de fichier est encodé
     * car il peut contenir espaces et parenthèses.
     */
    fun photoUrl(photo: String): String =
        BASE_URL + "exercices/" + java.net.URLEncoder.encode(photo, "UTF-8")
            .replace("+", "%20")

    val api: ApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(ApiService::class.java)
    }
}
