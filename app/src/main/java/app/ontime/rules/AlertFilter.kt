package app.ontime.rules

/** Whether the alert concerns step-free access only. BKK provides no field for this, but its titles state it. */
val Alert.accessibility get() = "akadálymentes" in titleHu.lowercase() || Regex("barrier-free|step-free").containsMatchIn(titleEn.lowercase())

/** Hash of the alert's text, used to detect changes. */
val Alert.wording get() = listOf(titleHu, titleEn, textHu, textEn).hashCode()

/** Determines which alerts are hidden. [known] maps acknowledged alert ids to their [wording]. */
data class AlertFilter(val known: Map<String, Int> = emptyMap(), val hideAccessibility: Boolean = false) {
    fun acknowledged(a: Alert) = known[a.id] == a.wording
    fun hides(a: Alert) = acknowledged(a) || (hideAccessibility && a.accessibility)
}
