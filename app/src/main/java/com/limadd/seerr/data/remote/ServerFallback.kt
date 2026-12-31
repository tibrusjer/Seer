package com.limadd.seerr.data.remote

import com.limadd.seerr.data.local.ServerConfig
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/** Remembers for a short while which of a server's two addresses works, so not every call has to find out. */
internal object ActiveServerUrlCache {
    private const val FALLBACK_TTL_MILLIS = 2 * 60 * 1000L

    /** Short, since the device can move to another network where the home address is something else. */
    private const val HOME_TTL_MILLIS = 30 * 1000L

    private val fallbackUntil = ConcurrentHashMap<String, Long>()
    private val homeUntil = ConcurrentHashMap<String, Long>()

    fun preferFallback(config: ServerConfig): Boolean = fallbackUntil.isCurrent(config)

    fun isHomeVerified(config: ServerConfig): Boolean = homeUntil.isCurrent(config)

    /** The time isn't extended by later calls, so the app finds its way back to the home address. */
    fun markFallback(config: ServerConfig) {
        homeUntil.remove(cacheKey(config))
        fallbackUntil[cacheKey(config)] = System.currentTimeMillis() + FALLBACK_TTL_MILLIS
    }

    fun markHome(config: ServerConfig) {
        fallbackUntil.remove(cacheKey(config))
        homeUntil[cacheKey(config)] = System.currentTimeMillis() + HOME_TTL_MILLIS
    }

    fun forget(config: ServerConfig) {
        fallbackUntil.remove(cacheKey(config))
        homeUntil.remove(cacheKey(config))
    }

    fun clear() {
        fallbackUntil.clear()
        homeUntil.clear()
    }

    private fun ConcurrentHashMap<String, Long>.isCurrent(config: ServerConfig): Boolean =
        System.currentTimeMillis() < (this[cacheKey(config)] ?: 0L)

    private fun cacheKey(config: ServerConfig): String = "${config.id}|${config.serverUrl}|${config.fallbackUrl}"
}

/** How to recognize a kind of server without signing in to it. */
internal class ServerCheck(val path: String, val isServer: (body: String) -> Boolean) {
    companion object {
        val SEERR = ServerCheck("/api/v1/status") { "\"version\"" in it }
        val OMBI = ServerCheck("/api/v1/Status/info") { OMBI_VERSION.matches(it.trim()) }
        private val OMBI_VERSION = Regex(""""?\d+\.\d+[^"]*"?""")
    }
}

/**
 * Sends the request to the home address, or to [ServerConfig.fallbackUrl] when the server isn't there.
 *
 * [decorate] adds the sign-in, so the home address is first asked without it whether it is the server:
 * on someone else's network the same address can be any other device. Changes, such as new requests, are
 * never sent a second time, since the server may have received them even when its answer didn't arrive.
 */
internal fun Interceptor.Chain.proceedWithFallback(
    config: ServerConfig,
    check: ServerCheck,
    decorate: (Request) -> Request
): Response {
    val home = config.formattedBaseUrl
    val fallback = config.formattedFallbackUrl
    fun send(baseUrl: String): Response = proceed(decorate(request().forBaseUrl(baseUrl)))
    if (fallback == null) return send(home)

    val canRepeat = request().method == "GET"

    if (ActiveServerUrlCache.preferFallback(config)) {
        try {
            return send(fallback)
        } catch (e: IOException) {
            ActiveServerUrlCache.forget(config)
            if (!canRepeat || !answersAt(home, check)) throw e
            return send(home).also { ActiveServerUrlCache.markHome(config) }
        }
    }

    // A change gets only one try, so it is worth making sure where to send it
    val isHome = (canRepeat && ActiveServerUrlCache.isHomeVerified(config)) || answersAt(home, check)
    if (isHome) {
        ActiveServerUrlCache.markHome(config)
        try {
            return send(home)
        } catch (e: IOException) {
            ActiveServerUrlCache.forget(config)
            if (!canRepeat) throw e
        }
    }
    return send(fallback).also { ActiveServerUrlCache.markFallback(config) }
}

private fun Interceptor.Chain.answersAt(baseUrl: String, check: ServerCheck): Boolean = try {
    val question = Request.Builder().url("http://localhost${check.path}").build().forBaseUrl(baseUrl)
    withConnectTimeout(3, TimeUnit.SECONDS)
        .withReadTimeout(5, TimeUnit.SECONDS)
        .proceed(question)
        .use { it.isSuccessful && check.isServer(it.peekBody(MAX_CHECK_BYTES).string()) }
} catch (_: IOException) {
    false
}

private const val MAX_CHECK_BYTES = 4096L

/** Sends the request to [baseUrl], which may live under a path such as /ombi. */
internal fun Request.forBaseUrl(baseUrl: String): Request {
    val builder = newBuilder()
        .header("Accept", "application/json")
        .header("Content-Type", "application/json")

    baseUrl.toHttpUrlOrNull()?.let { target ->
        builder.url(
            url.newBuilder()
                .scheme(target.scheme)
                .host(target.host)
                .port(target.port)
                .encodedPath(target.encodedPath.trimEnd('/') + url.encodedPath)
                .build()
        )
    }
    return builder.build()
}
