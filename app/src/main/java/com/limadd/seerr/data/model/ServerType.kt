package com.limadd.seerr.data.model

/** The request servers the app can talk to. */
enum class ServerType(val displayName: String) {
    SEERR("Seerr"),
    OMBI("Ombi")
}
