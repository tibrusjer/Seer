package com.limadd.seerr.data.remote

import okhttp3.Headers

private const val SESSION_COOKIE_NAME = "connect.sid"

/**
 * Extracts Seerr's session cookie as a `name=value` pair ready for a Cookie header.
 * Seerr identifies users who sign in with Plex by this cookie, not by their Plex token.
 */
fun Headers.sessionCookie(): String? =
    values("Set-Cookie")
        .firstOrNull { it.startsWith("$SESSION_COOKIE_NAME=") }
        ?.substringBefore(';')
