package com.example.smart_campus.model.network

import com.google.gson.JsonParseException
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

internal const val EMULATOR_SERVER = "10.0.2.2:3000"
private val localAddress = Regex("""(?:http://)?([0-9]{1,3}(?:\.[0-9]{1,3}){3})(?::([0-9]{1,5}))?(?:/api)?/?""")

// RC1 runs over HTTP on a trusted LAN. Never accept credentials, a public host or a custom path.
internal fun campusUrl(input: String): HttpUrl? {
    val match = localAddress.matchEntire(input.trim()) ?: return null
    val host = match.groupValues[1]
    val octets = host.split('.').map { it.toInt() }
    if (octets.any { it > 255 } || octets.joinToString(".") != host) return null
    val (a, b) = octets
    if (a != 10 && !(a == 172 && b in 16..31) && !(a == 192 && b == 168) && host != "127.0.0.1") return null
    val port = match.groups[2]?.value?.toInt() ?: 3000
    if (port !in 1..65535) return null
    return "http://$host:$port/api/".toHttpUrl()
}

internal val HttpUrl.address get() = "$host:$port"

internal class CampusServer(
    saved: String?,
    private val persist: (String) -> Unit,
    private val probe: suspend (HttpUrl) -> Boolean = ::checkCampusHealth
) {
    private val current = MutableStateFlow(saved?.let(::campusUrl) ?: requireNotNull(campusUrl(EMULATOR_SERVER)))
    val url = current.asStateFlow()

    // Repositories retain their Retrofit service. Resolve the host when each call is created.
    fun route(request: Request): Request {
        val target = current.value
        val url = request.url.newBuilder().host(target.host).port(target.port).build()
        return request.newBuilder().url(url).build()
    }

    suspend fun connect(candidate: HttpUrl, canSwitch: () -> Boolean): Boolean {
        if (!canSwitch() || !probe(candidate) || !canSwitch()) return false
        persist(candidate.address)
        current.value = candidate
        return true
    }
}

// This client has no auth interceptor. Never follow redirects with a probe or a login.
private val probeClient by lazy {
    OkHttpClient.Builder().followRedirects(false).callTimeout(5, TimeUnit.SECONDS).build()
}

internal suspend fun checkCampusHealth(url: HttpUrl): Boolean = try {
    val api = Retrofit.Builder().baseUrl(url).client(probeClient)
        .addConverterFactory(GsonConverterFactory.create()).build().create(ApiService::class.java)
    val result = api.checkHealth().body()
    result?.success == true && !result.data?.serverTime.isNullOrBlank()
} catch (_: IOException) {
    false
} catch (_: JsonParseException) {
    false
}
