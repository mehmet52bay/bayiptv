package com.bayiptv.app

data class Channel(
    val name: String,
    val url: String,
    val group: String = "Diğer",
    val logo: String = "",
    val tvgId: String = "",
    val type: String = "live"
)
