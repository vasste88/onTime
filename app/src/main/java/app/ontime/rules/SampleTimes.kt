package app.ontime.rules

/** Generates sample departures, used without an API key. [direction] names the direction of lines whose stop has none. */
fun sampleBoard(f: Favorite, from: List<Boarding>, now: Long, direction: (Line) -> String): Board = Board(now, f.lines.flatMap { l ->
    val n = l.sn.takeWhile { it.isDigit() }.toIntOrNull() ?: 7
    val gap = when (l.id.kind) {
        Kind.SUBWAY -> 4
        Kind.TRAM -> if (n % 3 != 0) 6 else 4
        else -> 10
    }
    val stop = f.stopsOf(l).let { s -> s.firstOrNull { x -> from.any { it.id == x.id && l.id in it.lines } } ?: s.first() }
    val head = stop.dir.removePrefix("→ ").ifEmpty { direction(l) }
    (0..2).map { k -> Dep(now + ((n * 7 % gap) + 1 + k * gap) * 60L, k < 2, 0, "", l.id.kind, l.sn, head, stop.id) }
}.sortedBy { it.t }, sample = true, from = from)
