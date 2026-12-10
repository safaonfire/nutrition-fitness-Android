package tn.rnu.isetr.nutritionfitness.data.remote

import android.content.Context
import com.google.gson.GsonBuilder
import com.google.gson.JsonDeserializationContext
import com.google.gson.JsonDeserializer
import com.google.gson.JsonElement
import okhttp3.Interceptor
import okhttp3.OkHttpClient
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
        .registerTypeAdapter(Double::class.javaObjectType, lenientDoubleDeserializer)
        .registerTypeAdapter(Int::class.javaObjectType, lenientIntDeserializer)
        .create()

    private val authHeaderInterceptor = Interceptor { chain ->
        val original = chain.request()
        val token = if (::sessionPreferences.isInitialized) sessionPreferences.getToken() else ""
        val request = if (token.isNotBlank() && token != COOKIE_SESSION_MARKER) {
            original.newBuilder()
                .header("Authorization", "Bearer $token")
                .build()
        } else {
            original
        }
        chain.proceed(request)
    }

    private val client: OkHttpClient by lazy {
        check(initialized) { "RetrofitClient.init(context) doit être appelé dans NutriFitApplication." }
        OkHttpClient.Builder()
            .cookieJar(cookieJar)
            .addInterceptor(authHeaderInterceptor)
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
