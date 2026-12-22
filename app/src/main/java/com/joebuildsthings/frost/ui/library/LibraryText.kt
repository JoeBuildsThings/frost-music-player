package com.joebuildsthings.frost.ui.library

import com.joebuildsthings.frost.data.Track
import java.text.Normalizer

/** Letters that stand alone in Unicode, so taking the accents off does not reach the plain letter. */
private val PlainLetters = mapOf(
    'ɓ' to 'B', 'Ɓ' to 'B', 'ɗ' to 'D', 'Ɗ' to 'D', 'ƙ' to 'K', 'Ƙ' to 'K', 'ƴ' to 'Y', 'Ƴ' to 'Y',
    'ø' to 'O', 'Ø' to 'O', 'ł' to 'L', 'Ł' to 'L', 'đ' to 'D', 'Đ' to 'D', 'ß' to 'S',
    'æ' to 'A', 'Æ' to 'A', 'œ' to 'O', 'Œ' to 'O', 'ə' to 'E', 'Ə' to 'E'
)

private val Marks = Regex("\\p{Mn}+")

/** A name as it is filed: Ọ̀nà comes between Omo and One and not after Zombie. */
internal fun sortKey(name: String): String {
    if (name.all { it.code < 128 }) return name.lowercase()
    val plain = Normalizer.normalize(name, Normalizer.Form.NFD).replace(Marks, "")
    return plain.map { PlainLetters[it] ?: it }.joinToString("").lowercase()
}

/** [items] in the order of [sortKey]. Plain names arrive in that order already, and then nothing is moved. */
internal fun <T> filed(items: List<T>, name: (T) -> String): List<T> {
    if (items.all { item -> name(item).all { it.code < 128 } }) return items
    return items.map { sortKey(name(it)) to it }.sortedBy { it.first }.map { it.second }
}

/**
 * The letter a name is filed under: Ẹ is E, Ṣ is S, Ị is I. Names in another script keep their
 * own first letter. Digits and signs share "#", the way they sort ahead of the letters.
 */
internal fun letterOf(name: String): String {
    // One accented letter can be three characters long, so a few are enough and the rest is wasted work.
    val first = Normalizer.normalize(name.trimStart().take(4), Normalizer.Form.NFD).firstOrNull() ?: return "#"
    val plain = PlainLetters[first] ?: first
    return if (plain.isLetter()) plain.uppercaseChar().toString() else "#"
}

private val PhoneRoot = Regex("^/storage/emulated/\\d+/?")
private val CardRoot = Regex("^/storage/[^/]+/?")

/** Where a folder sits, in words: "Music", "Music on SD card", "phone storage". */
internal fun placeOf(path: String): String {
    val onCard = !PhoneRoot.containsMatchIn(path) && CardRoot.containsMatchIn(path)
    val inside = path.replaceFirst(PhoneRoot, "").replaceFirst(CardRoot, "")
    val parent = inside.substringBeforeLast('/', "").substringAfterLast('/')
    return when {
        parent.isEmpty() -> if (onCard) "SD card" else "phone storage"
        onCard -> "$parent on SD card"
        else -> parent
    }
}

/** Places for the folders that share a name with another one. The rest need no explaining. */
internal fun sharedNamePlaces(paths: List<String>): Map<String, String> =
    paths.groupBy { it.substringAfterLast('/') }
        .values
        .filter { it.size > 1 }
        .flatten()
        .associateWith { placeOf(it) }

/** Covers for a playlist: four different ones make a collage, otherwise the first stands alone. */
internal fun collageOf(tracks: List<Track>): List<Long> {
    val covers = LinkedHashSet<Long>()
    for (t in tracks) {
        if (t.albumId > 0L) covers.add(t.albumId)
        if (covers.size == 4) return covers.toList()
    }
    return covers.take(1)
}

/** "2 min", "1 hr 5 min". Rounded, because nobody plans an evening around the seconds. */
internal fun lengthOf(tracks: List<Track>): String {
    val minutes = ((tracks.sumOf { it.durationMs } + 30_000L) / 60_000L).coerceAtLeast(1L)
    val hours = minutes / 60L
    val rest = minutes % 60L
    return when {
        hours == 0L -> "$rest min"
        rest == 0L -> "$hours hr"
        else -> "$hours hr $rest min"
    }
}
