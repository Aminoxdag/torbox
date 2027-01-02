package com.torbox.manager.di

import android.content.Context
import androidx.room.Room
import com.torbox.manager.data.TorboxRepository
import com.torbox.manager.data.api.TorboxApi
import com.torbox.manager.data.local.LibraryDb
import com.torbox.manager.data.local.SecureStore
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

/** Manual dependency injection: one container, created by the Application. */
class AppContainer(context: Context) {
    val context: Context = context.applicationContext

    val secureStore = SecureStore(context.applicationContext)

    /** In-memory copy of the decrypted key for the auth interceptor. Never logged. */
    @Volatile
    var apiKey: String? = null

    private val authInterceptor = Interceptor { chain ->
        val builder = chain.request().newBuilder()
            .header("Accept", "application/json")
            .header("User-Agent", "TorboxManager/1.0.0 (Android)")
        apiKey?.takeIf { it.isNotBlank() }?.let {
            builder.header("Authorization", "Bearer $it")
        }
        chain.proceed(builder.build())
    }

    private val okHttp = OkHttpClient.Builder()
        .addInterceptor(authInterceptor)
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val api: TorboxApi = Retrofit.Builder()
        .baseUrl("https://api.torbox.app/")
        .client(okHttp)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(TorboxApi::class.java)

    private val db: LibraryDb = Room.databaseBuilder(
        context.applicationContext, LibraryDb::class.java, "torbox-library.db"
    ).fallbackToDestructiveMigration().build()

    val dao = db.dao()

    val repository = TorboxRepository(api, apiKeyProvider = { apiKey }, dao = dao)
}
