package com.joebuildsthings.frost.ui.settings

private const val MAX_RAW = 12_000
private const val MAX_SHOWN = 4_000

private val Comment = Regex("""<!--.*?-->""", RegexOption.DOT_MATCHES_ALL)
private val Tag = Regex("""</?[A-Za-z][^<>\n]{0,200}>""")
private val Image = Regex("""!\[[^]\n]{0,200}]\([^)\n]{0,500}\)""")
private val Link = Regex("""\[([^]\n]{1,300})]\([^)\n]{0,500}\)""")
private val Heading = Regex("""^#{1,6}\s+""")
private val Bullet = Regex("""^[*+\x2D]\s+""")
private val Rule = Regex("""^([*_\x2D])(\s*\1){2,}$""")

internal enum class NoteKind { HEADING, BULLET, TEXT }

internal data class NoteLine(val kind: NoteKind, val text: String)

/**
 * Release notes as plain lines. They come from the network, so nothing in them is trusted: they
 * are cut to a sane length, lose Markdown, HTML and characters that can reorder or hide text,
 * and links keep their words but cannot be opened.
 */
internal fun plainNotes(raw: String): List<NoteLine> {
    val visible = raw.take(MAX_RAW).filter { c ->
        c == '\n' || (!c.isISOControl() && Character.getType(c) != Character.FORMAT.toInt())
    }
    val lines = visible
        .replace(Comment, "")
        .replace(Image, "")
        .replace(Link, "$1")
        .replace(Tag, "")
        .lines()
        .map { it.trim() }
        // GitHub adds the changelog line by itself. It is only an address.
        .filterNot { it.startsWith("**Full Changelog**") || it.startsWith("```") || Rule.matches(it) }
        .map { line ->
            val kind = when {
                Heading.containsMatchIn(line) -> NoteKind.HEADING
                Bullet.containsMatchIn(line) -> NoteKind.BULLET
                else -> NoteKind.TEXT
            }
            val text = line.replace(Heading, "").replace(Bullet, "")
            NoteLine(kind, text.replace("**", "").replace("__", "").replace("`", "").trim())
        }
        .filter { it.text.isNotEmpty() }

    var left = MAX_SHOWN
    val shown = ArrayList<NoteLine>()
    for (line in lines) {
        if (line.text.length > left) {
            shown.add(line.copy(text = line.text.take(left).trimEnd() + "\u2026"))
            break
        }
        left -= line.text.length
        shown.add(line)
    }
    return shown
}
