package org.imdtv.iptvtv.data.repo

private const val WORD = """#?[\p{Lu}\d][\p{L}\p{M}\d.'’\&/\-]*"""
// "of" joins only the second team: before the first it's usually "Coverage of Arsenal v Spurs".
private const val HOME = """(?:\(\d+\) )?$WORD(?: (?:(?:de|del|da|do|la|&) )?$WORD)*"""
private const val AWAY = """(?:\(\d+\) )?$WORD(?: (?:(?:of|de|del|da|do|la|&) )?$WORD)*"""
/** Two capitalised names with "v", "vs", "versus", "at" or "@" between them. */
private val NAMED = Regex("""(?<![\p{L}\d])($HOME) ([vV]|[vV][sS]\.?|versus|at|@) (?:the )?($AWAY)""")
/** "Live at Wembley", "Sunday at 7": a place or a time, not a game. */
private val NOT_HOME = Regex("""(?i)^(?:live|from|coverage|racing|golf|tennis|action|highlights|(?:mon|tues|wednes|thurs|fri|satur|sun)day|today|tonight)$""")
private val NOT_AWAY = Regex("""(?i)^\d{1,2}(?:[:.]\d{2})?(?:\s|$|[ap]\.?m)|\b(?:stadium|arena|park|field|cent(?:er|re)|course|speedway|raceway|circuit|coliseum|dome|wembley|bowl|classic)\b""")
private val SENTENCE_END = Regex("""(?<!\b(?:[vV]|[vV]s|VS|St|No|[\p{Lu}]))[.!?]\s+|\n+""")
/** Not the game itself, whatever its description names: its title says so and stays. "Classic" alone is an event (Cotton Bowl Classic). */
private val NOT_LIVE = Regex("""(?i)\b(?:highlights?|hlts|reviews?|replays?|rewind|classics|classic (?:games?|match(?:es)?|fights?|bouts?)|previews?|reaction|encore)\b""")
/** What event channels show between events. */
private val NEXT_UP = Regex("""(?i)^\W*(?:next (?:game|match|event|fixture|broadcast)|(?:up|on) next|coming up|upcoming)\b""")
/** Sports a guide gives as a category that [Genre.SPORTS], made for channel names, doesn't have. */
private val MORE_SPORTS = Regex("""(?i)\b(?:basketball|baseball|(?:ice |field )?hockey|softball|volleyball|lacrosse|wrestling|mma|mixed martial arts|handball|darts|snooker|ncaa|wnba|mls)\b""")
private const val LONGEST_SUBTITLE = 60

private fun isSport(text: String) = Genre.SPORTS.matches(text) || MORE_SPORTS.containsMatchIn(text)

/** The games [text] names, as written ("Bengals at Steelers"). */
private fun games(text: String): List<String> = NAMED.findAll(text).filter { m ->
    val (home, by, away) = m.destructured
    by != "at" && by != "@" || !NOT_HOME.matches(home) && !NOT_AWAY.containsMatchIn(away)
}.map { it.value.trimEnd('.', '-', '/') }.toList()

/**
 * Who plays, for a sports programme whose [title] doesn't say ("NFL Football"): from its [subTitle], else from the first
 * sentence of its [desc] naming one game. Null = show the title: not sport, no game named, or a round-up of several.
 * A guide without categories counts as sport by the title.
 */
fun matchupOf(title: String, subTitle: String?, desc: String?, categories: List<String>): String? {
    if (subTitle == null && desc == null) return null
    if (if (categories.isEmpty()) !isSport(title) else categories.none(::isSport)) return null
    if (NOT_LIVE.containsMatchIn(title) || NEXT_UP.containsMatchIn(title) || games(title).isNotEmpty()) return null
    val sub = subTitle?.replace(Regex("\\s+"), " ")?.trim().orEmpty()
    if (!NOT_LIVE.containsMatchIn(sub) && !NEXT_UP.containsMatchIn(sub)) games(sub).firstOrNull()?.let { return if (sub.length <= LONGEST_SUBTITLE) sub else it }
    if (desc == null || NEXT_UP.containsMatchIn(desc)) return null
    for (s in desc.split(SENTENCE_END)) {
        val found = games(s)
        if (found.isNotEmpty()) return found.singleOrNull()?.takeIf { !NOT_LIVE.containsMatchIn(s) }
    }
    return null
}
