package com.noel.ceremonie

import kotlin.random.Random

/** État conservé en mémoire pendant la soirée (survit aux rotations d'écran). */
object State {

    const val QUESTIONS = "questions"
    const val MIMES = "mimes"
    const val DEVINETTES = "devinettes"
    const val BLINDS = "blinds"
    const val ANIMATIONS = "animations"
    const val VOTES = "votes"
    const val MOTS = "mots"

    val decks = listOf(QUESTIONS, MIMES, DEVINETTES, BLINDS, ANIMATIONS, VOTES, MOTS)

    val deckNames = mapOf(
        QUESTIONS to "❓ Questions",
        MIMES to "🎭 Mimes",
        DEVINETTES to "🔍 Devinettes",
        BLINDS to "🎵 Blind test",
        ANIMATIONS to "✨ Animations",
        VOTES to "🗳️ Qui est le plus… ?",
        MOTS to "🚫 Mots interdits"
    )

    /** Thème sélectionné pour les questions (null = tous les thèmes). */
    var themeFilter: String? = null

    /** Indices du deck, éventuellement filtrés par thème pour les questions. */
    fun universe(key: String): List<Int> = when (key) {
        QUESTIONS -> Content.questions.indices.filter {
            themeFilter == null || Content.questions[it].theme == themeFilter
        }.toList()
        MIMES -> Content.mimes.indices.toList()
        DEVINETTES -> Content.devinettes.indices.toList()
        BLINDS -> Content.blinds.indices.toList()
        ANIMATIONS -> Content.animations.indices.toList()
        VOTES -> Content.votes.indices.toList()
        MOTS -> Content.motsInterdits.indices.toList()
        else -> emptyList()
    }

    fun deckSize(key: String): Int = universe(key).size

    var bigFont = false
    var autoPilot = false
    var screen = "home"

    var teams = mutableListOf("Équipe A", "Équipe B")
    val scores = mutableMapOf("Équipe A" to 0, "Équipe B" to 0)

    var participants = mutableListOf<String>()

    val programDone = BooleanArray(10) { false }

    var bingoMarks = BooleanArray(25) { false }
    var bingoCells = listOf<String>()
    var bingoWon = false

    var currentDeck = QUESTIONS
    var revealed = false
    var clueLevel = 1
    var lastDraw = ""

    private val orders = mutableMapOf<String, List<Int>>()
    private val positions = mutableMapOf<String, Int>()

    val scale: Float get() = if (bigFont) 1.26f else 1.0f

    private fun cacheKey(key: String): String =
        if (key == QUESTIONS && themeFilter != null) "$key:$themeFilter" else key

    fun order(key: String): List<Int> {
        val ck = cacheKey(key)
        val o = orders[ck]
        if (o == null || o.isEmpty()) {
            val fresh = universe(key).shuffled()
            orders[ck] = fresh
            positions[ck] = 0
            return fresh
        }
        return o
    }

    fun currentIndex(key: String): Int {
        val o = order(key)
        return o[positions[cacheKey(key)] ?: 0]
    }

    fun positionText(key: String): String {
        val o = order(key)
        val p = (positions[cacheKey(key)] ?: 0) + 1
        return "$p / ${o.size}"
    }

    fun next(key: String): Int {
        val ck = cacheKey(key)
        val o = order(key)
        val p = (positions[ck] ?: 0) + 1
        if (p >= o.size) {
            val fresh = universe(key).shuffled()
            orders[ck] = fresh
            positions[ck] = 1
            revealed = false
            clueLevel = 1
            return fresh[0]
        }
        positions[ck] = p
        revealed = false
        clueLevel = 1
        return o[p]
    }

    fun prev(key: String): Int {
        val ck = cacheKey(key)
        val o = order(key)
        var p = (positions[ck] ?: 0) - 1
        if (p < 0) p = o.size - 1
        positions[ck] = p
        revealed = false
        clueLevel = 1
        return o[p]
    }

    fun reshuffle(key: String): Int {
        val ck = cacheKey(key)
        val fresh = universe(key).shuffled()
        orders[ck] = fresh
        positions[ck] = 0
        revealed = false
        clueLevel = 1
        return fresh[0]
    }

    fun randomDeck(): String =
        if (themeFilter != null) QUESTIONS else decks[Random.nextInt(decks.size)]

    fun addScore(team: String, pts: Int): Int {
        val v = (scores[team] ?: 0) + pts
        scores[team] = v
        return v
    }

    fun resetScores() {
        scores.clear()
        teams.forEach { scores[it] = 0 }
    }

    fun newBingo() {
        bingoCells = Content.bingoCases.shuffled().take(24).toMutableList().also {
            it.add(12, "🎄 LIBRE")
        }
        bingoMarks = BooleanArray(25) { false }
        bingoMarks[12] = true
        bingoWon = false
    }

    fun checkBingo(): Boolean {
        val m = bingoMarks
        fun line(vararg i: Int) = i.all { m[it] }
        for (r in 0..4) if (line(r * 5, r * 5 + 1, r * 5 + 2, r * 5 + 3, r * 5 + 4)) return true
        for (c in 0..4) if (line(c, 5 + c, 10 + c, 15 + c, 20 + c)) return true
        if (line(0, 6, 12, 18, 24)) return true
        if (line(4, 8, 12, 16, 20)) return true
        return false
    }
}
