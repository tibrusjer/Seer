package com.limadd.seerr.data.local

/** What the user entered for a server that is added next to the saved ones. */
data class NewServer(
    val name: String = "",
    val fallbackUrl: String = ""
)
