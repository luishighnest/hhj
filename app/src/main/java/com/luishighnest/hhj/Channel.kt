package com.luishighnest.hhj

data class Channel(
    val name: String,
    val url: String,
    val licenseUrl: String? = null,
    val kid: String? = null,
    val key: String? = null,
    val headers: Map<String, String> = emptyMap()
)
