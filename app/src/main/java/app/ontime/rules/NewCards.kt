package app.ontime.rules

/** Adds new cards. Lines whose stops match an existing card are added to that card. */
fun withNew(favs: List<Favorite>, new: List<Favorite>): List<Favorite> = new.fold(favs) { all, n ->
    val walks = all.flatMap { it.stops }.filter { it.walkMin != null }.associate { it.id to it.walkMin }
    val ids = n.stops.map { it.id }.toSet()
    val same = all.firstOrNull { f -> f.stops.map { it.id }.toSet() == ids }
    if (same != null) all.map { f -> if (f !== same) f else n.lines.fold(f) { x, l -> x.withLine(l, n.stopsOf(l)) } }
    else all + n.copy(
        id = generateSequence(1) { it + 1 }.map { if (it == 1) n.stops.first().id else "${n.stops.first().id}#$it" }
            .first { id -> all.none { it.id == id } },
        stops = n.stops.map { it.copy(walkMin = it.walkMin ?: walks[it.id]) },
    )
}
