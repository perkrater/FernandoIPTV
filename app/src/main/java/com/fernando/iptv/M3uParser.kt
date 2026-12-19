package com.fernando.iptv

const val USER_AGENT =
    "Mozilla/5.0 (Linux; Android 11; Android TV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Safari/537.36"

data class Channel(
    val name: String,
    val logo: String?,
    val group: String,
    val url: String
)

/** Lista compartida entre la grilla y el reproductor. */
object ChannelStore {
    var channels: List<Channel> = emptyList()
}

object M3uParser {

    private val attrRegex = Regex("""([\w-]+)="([^"]*)"""")
    private val tagRegex = Regex("""\s*\(\d{3,4}p\)|\s*\[[^\]]*]""")

    private val groupNames = mapOf(
        "general" to "General",
        "entertainment" to "Entretenimiento",
        "movies" to "Películas",
        "series" to "Series",
        "sports" to "Deportes",
        "news" to "Noticias",
        "kids" to "Infantil",
        "animation" to "Infantil",
        "music" to "Música",
        "religious" to "Religioso",
        "documentary" to "Documentales",
        "education" to "Educación",
        "culture" to "Cultura",
        "lifestyle" to "Estilo de vida",
        "outdoor" to "Campo",
        "comedy" to "Comedia",
        "cooking" to "Cocina",
        "classic" to "Clásicos",
        "legislative" to "Institucional",
        "family" to "Familia",
        "undefined" to "Otros"
    )

    fun parse(text: String): List<Channel> {
        val result = mutableListOf<Channel>()
        var pendingInfo: String? = null

        for (raw in text.lineSequence()) {
            val line = raw.trim()
            if (line.isEmpty()) continue

            if (line.startsWith("#EXTINF", ignoreCase = true)) {
                pendingInfo = line
                continue
            }
            if (line.startsWith("#")) continue

            val info = pendingInfo
            pendingInfo = null
            if (info == null) {
                result.add(Channel(line.substringAfterLast('/'), null, "Otros", line))
                continue
            }

            val attrs = mutableMapOf<String, String>()
            for (m in attrRegex.findAll(info)) {
                attrs.putIfAbsent(m.groupValues[1].lowercase(), m.groupValues[2])
            }

            // El nombre va después de la coma que sigue al último atributo entre comillas.
            val lastQuote = info.lastIndexOf('"')
            val comma = info.indexOf(',', if (lastQuote >= 0) lastQuote else 0)
            val rawName = if (comma >= 0) info.substring(comma + 1).trim() else ""
            val name = rawName.replace(tagRegex, "").trim().ifEmpty { attrs["tvg-name"] ?: "Canal" }

            val groupKey = attrs["group-title"]
                ?.split(';')
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            val group = groupNames[groupKey.lowercase()] ?: groupKey.ifEmpty { "Otros" }

            val logo = attrs["tvg-logo"]?.takeIf { it.isNotBlank() }

            result.add(Channel(name, logo, group, line))
        }
        return result
    }
}
