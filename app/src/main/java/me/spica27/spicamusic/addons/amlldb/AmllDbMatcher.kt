package me.spica27.spicamusic.addons.amlldb

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.text.Normalizer

/** One lyric file listed in amll-ttml-db's raw-lyrics-index.jsonl. */
internal data class AmllDbEntry(
    val file: String,
    val titles: List<String>,
    val artists: List<String>,
    val albums: List<String>,
    val platforms: List<String>,
    val author: String,
)

internal data class AmllDbMatch(
    val entry: AmllDbEntry,
    /** Same full title AND a matching artist: safe to pick without asking. */
    val autoPick: Boolean,
    val score: Int,
)

/** Title and artist matching. Pure Kotlin, so it can be unit tested. */
internal object AmllDbMatcher {
    private val featuring = Regex("""[(\[（【]\s*(feat\.?|ft\.?|featuring)\s[^)\]）】]*[)\]）】]""", RegexOption.IGNORE_CASE)
    private val brackets = Regex("""[(\[（【][^)\]）】]*[)\]）】]""")
    private val artistSplit = Regex("""[/,;&、，；]|\s(feat\.?|ft\.?|featuring)\s""", RegexOption.IGNORE_CASE)
    private val noise = Regex("""[^\p{L}\p{M}\p{N}]+""")

    private fun clean(text: String): String =
        noise.replace(Normalizer.normalize(text, Normalizer.Form.NFKC).lowercase(), "")

    private fun fullTitle(text: String) = clean(featuring.replace(text, ""))

    private fun baseTitle(text: String) = clean(brackets.replace(text, ""))

    fun parseLine(line: String): AmllDbEntry? =
        runCatching {
            val root = Json.parseToJsonElement(line).jsonObject
            val meta =
                root.getValue("metadata").jsonArray.associate { pair ->
                    val (key, values) = pair.jsonArray
                    key.jsonPrimitive.content to values.jsonArray.map { it.jsonPrimitive.content }
                }

            fun has(key: String) = meta[key].orEmpty().any { it.isNotBlank() }
            AmllDbEntry(
                file = root.getValue("rawLyricFile").jsonPrimitive.content,
                titles = meta["musicName"].orEmpty(),
                artists = meta["artists"].orEmpty(),
                albums = meta["album"].orEmpty(),
                platforms =
                    listOfNotNull(
                        "NetEase".takeIf { has("ncmMusicId") },
                        "QQ".takeIf { has("qqMusicId") },
                        "Apple Music".takeIf { has("appleMusicId") },
                        "Spotify".takeIf { has("spotifyId") },
                    ),
                author = meta["ttmlAuthorGithubLogin"]?.firstOrNull().orEmpty(),
            )
        }.getOrNull()

    /** All versions of a song: artist matches first, then closer title, then newest. */
    fun match(
        lines: Sequence<String>,
        title: String,
        artist: String,
        limit: Int = 10,
    ): List<AmllDbMatch> {
        val wantFull = fullTitle(title)
        val wantBase = baseTitle(title)
        if (wantFull.isEmpty()) return emptyList()
        val wantArtists =
            artist
                .takeUnless { it.contains("<unknown>", ignoreCase = true) }
                .orEmpty()
                .split(artistSplit)
                .map(::clean)
                .filter { it.isNotEmpty() }

        return lines
            .mapNotNull(::parseLine)
            // The file name becomes a path and a URL, so accept plain names only.
            .filter { it.file.endsWith(".ttml") && '/' !in it.file && '\\' !in it.file }
            .mapNotNull { entry ->
                val sameFull = entry.titles.any { fullTitle(it) == wantFull }
                val sameBase = wantBase.isNotEmpty() && entry.titles.any { baseTitle(it) == wantBase }
                if (!sameFull && !sameBase) return@mapNotNull null
                val have = entry.artists.map(::clean).filter { it.isNotEmpty() }
                val sameArtist = have.any { it in wantArtists }
                val score = (if (sameArtist) 2 else 0) + (if (sameFull) 1 else 0)
                AmllDbMatch(entry, autoPick = sameFull && sameArtist, score = score)
            }.toList()
            // File names start with the submission time, so a bigger name is newer.
            .sortedWith(compareByDescending<AmllDbMatch> { it.score }.thenByDescending { it.entry.file })
            .take(limit)
    }
}
