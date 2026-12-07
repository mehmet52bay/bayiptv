package com.bayiptv.app

data class Item(
    val name: String,
    val url: String,
    val group: String = "",
    val logo: String = "",
    val tvgId: String = "",
    val type: String = LIVE,
    val seriesId: String = ""
) {
    val key: String get() = if (seriesId.isNotEmpty()) "s:$seriesId" else url

    companion object {
        const val LIVE = "live"
        const val MOVIE = "movie"
        const val SERIES = "series"
    }
}

data class Profile(
    val id: String,
    val name: String,
    val kind: String,
    val url: String = "",
    val host: String = "",
    val user: String = "",
    val pass: String = "",
    val epg: String = "",
    val expires: Long = 0
) {
    companion object {
        const val XTREAM = "xtream"
        const val M3U = "m3u"
        const val FILE = "file"
    }
}

data class Program(val start: Long, val stop: Long, val title: String)

data class Progress(val item: Item, val position: Long, val duration: Long) {
    val resumable: Boolean get() = duration > 0 && position > 10_000 && position < duration * 0.95
}

class UserError(val res: Int) : Exception()

object Session {
    var profileId: String = ""
        private set
    var items: List<Item> = emptyList()
        private set
    var visible: List<Item> = emptyList()
        private set
    var playlist: List<Item> = emptyList()
    var unlocked = false

    fun set(id: String, all: List<Item>, store: Store) {
        profileId = id
        items = all
        refresh(store)
    }

    fun refresh(store: Store) {
        val locked = if (unlocked || !store.hasPin()) emptySet() else store.lockedGroups()
        visible = if (locked.isEmpty()) items else items.filter { it.group !in locked }
    }

    fun clear() {
        profileId = ""
        items = emptyList()
        visible = emptyList()
        playlist = emptyList()
    }
}
