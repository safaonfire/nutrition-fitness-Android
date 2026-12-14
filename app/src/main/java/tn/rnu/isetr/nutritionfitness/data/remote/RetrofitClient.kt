package tn.rnu.isetr.nutritionfitness.data.remote

import android.content.Context
import com.google.gson.GsonBuilder
import com.google.gson.JsonDeserializationContext
import com.google.gson.JsonDeserializer
import com.google.gson.JsonElement
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import tn.rnu.isetr.nutritionfitness.data.local.SessionPreferences
import java.lang.reflect.Type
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
        else {
            val raw = json.asString?.trim().orEmpty()
            if (raw.isEmpty()) null else raw.toDoubleOrNull()
        }
    }

    private val lenientIntDeserializer = JsonDeserializer<Int?> { json: JsonElement, _: Type, _: JsonDeserializationContext ->
        if (json.isJsonNull) null
        else {
            val raw = json.asString?.trim().orEmpty()
            if (raw.isEmpty()) null else raw.toIntOrNull()
        }
    }

    private val gson = GsonBuilder()
        .disableHtmlEscaping()
        .registerTypeAdapter(Double::class.javaObjectType, lenientDoubleDeserializer)
        .registerTypeAdapter(Int::class.javaObjectType, lenientIntDeserializer)
        .create()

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

    val api: ApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(ApiService::class.java)
    }
}
