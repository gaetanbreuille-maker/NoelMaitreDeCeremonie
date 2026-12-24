package com.noel.ceremonie

import android.app.Activity
import android.graphics.Typeface
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

class MainActivity : Activity() {

    private lateinit var root: FrameLayout
    private val handler = Handler(Looper.getMainLooper())

    private var player: MediaPlayer? = null
    private var playingFile = ""
    private var skipStopAudio = false

    // Minuteur libre (écran Chrono)
    private var chronoTotal = 60
    private var chronoLeft = 60
    private var chronoRunning = false
    private var chronoLabel: TextView? = null
    private var chronoBar: ProgressBar? = null
    private var chronoTick: Runnable? = null

    // Minuteur local d'une carte (mime, animation, mot interdit, blind test)
    private var localTick: Runnable? = null
    private var localLeft = 0
    private var localRunning = false
    private var localLabel: TextView? = null
    private var localButton: Button? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        root = FrameLayout(this).apply { setBackgroundColor(NIGHT) }
        setContentView(root)
        if (State.bingoCells.isEmpty()) State.newBingo()
        render()
    }

    override fun onDestroy() {
        stopChronoTicks()
        stopLocalTimer()
        stopAudio()
        super.onDestroy()
    }

    override fun onBackPressed() {
        if (State.screen != "home") {
            State.screen = "home"
            render()
        } else super.onBackPressed()
    }

    // ------------------------------------------------------------------ RENDU

    private fun stopAudio() {
        try { player?.stop() } catch (_: Exception) {}
        try { player?.release() } catch (_: Exception) {}
        player = null
        playingFile = ""
    }

    private fun playSample(file: String, btn: Button) {
        if (playingFile == file && player?.isPlaying == true) {
            stopAudio()
            btn.text = "▶ Écouter l'extrait (30 s)"
            return
        }
        stopAudio()
        try {
            val out = File(cacheDir, file)
            if (!out.exists() || out.length() < 10_000) {
                assets.open("audio/$file").use { inp ->
                    FileOutputStream(out).use { f -> inp.copyTo(f) }
                }
            }
            val mp = MediaPlayer()
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build()
            )
            mp.setDataSource(out.path)
            mp.prepare()
            mp.start()
            player = mp
            playingFile = file
            btn.text = "⏹ Arrêter l'extrait"
            mp.setOnCompletionListener {
                stopAudio()
                btn.text = "↻ Réécouter l'extrait"
            }
        } catch (e: Exception) {
            toast(this, "Lecture impossible : ${e.message}")
        }
    }

    private fun render() {
        if (!skipStopAudio) stopAudio()
        skipStopAudio = false
        val sv = ScrollView(this).apply {
            setBackgroundColor(NIGHT)
            isFillViewport = true
        }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            pad(this, 14, 14, 14, 26)
        }
        sv.addView(col, ViewGroup.LayoutParams(MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        root.removeAllViews()
        root.addView(sv, ViewGroup.LayoutParams(MATCH_PARENT, MATCH_PARENT))

        when (State.screen) {
            "home" -> home(col)
            "deck" -> deckScreen(col)
            "blind" -> blindScreen(col)
            "bingo" -> bingoScreen(col)
            "tirage" -> tirageScreen(col)
            "chrono" -> chronoScreen(col)
            "programme" -> programmeScreen(col)
            "scores" -> scoresScreen(col)
            "aide" -> aideScreen(col)
            else -> home(col)
        }
    }

    private fun add(col: LinearLayout, v: View, top: Int = 10, bottom: Int = 0) {
        val lp = LinearLayout.LayoutParams(MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        lp.setMargins(0, dp(this, top), 0, dp(this, bottom))
        col.addView(v, lp)
    }

    private fun spread(vararg views: View): LinearLayout {
        val l = row(this)
        views.forEach { v ->
            val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            l.addView(v, lp)
        }
        return l
    }

    private fun header(col: LinearLayout, title: String, sub: String = "", showHome: Boolean = true) {
        val bar = row(this, gravity = Gravity.CENTER_VERTICAL)
        if (showHome) {
            bar.addView(action(this, "🏠 Menu", PANEL, GOLD, LINE, 14f) { goHome() })
        }
        bar.addView(txt(this, title, 20f, CREAM, true, Gravity.CENTER).also {
            it.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        bar.addView(action(this, if (State.bigFont) "A−" else "A+", PANEL, GOLD, LINE, 14f) {
            State.bigFont = !State.bigFont
            render()
        })
        add(col, bar, 0, 4)
        if (sub.isNotEmpty()) add(col, txt(this, sub, 13f, MUTED, false, Gravity.CENTER), 0, 6)
    }

    private fun footer(col: LinearLayout) {
        add(col, txt(this, "🎄 Réveillon · Maître de cérémonie · 100 % hors ligne", 11f, MUTED, false, Gravity.CENTER), 18, 0)
        val l = spread(
            action(this, "🏠 Accueil", PANEL, CREAM, 13f) { goHome() },
            action(this, "🎲 Au hasard", PANEL, GOLD, 13f) { randomCard() },
            action(this, "🏆 Scores", PANEL, CREAM, 13f) { State.screen = "scores"; render() }
        )
        add(col, l, 8, 0)
    }

    private fun randomCard() {
        stopLocalTimer()
        State.currentDeck = State.randomDeck()
        State.screen = if (State.currentDeck == State.BLINDS) "blind" else "deck"
        render()
    }

    private fun openTheme(theme: String?) {
        stopLocalTimer()
        State.themeFilter = theme
        State.currentDeck = State.QUESTIONS
        State.reshuffle(State.QUESTIONS)
        State.screen = "deck"
        render()
    }

    private fun goHome() {
        stopLocalTimer()
        State.themeFilter = null
        State.screen = "home"
        render()
    }

    // ------------------------------------------------------------------ ACCUEIL

    private fun home(col: LinearLayout) {
        val banner = card(this, CARD, GOLD, 26)
        add(banner, txt(this, "🎄 RÉVEILLON", 28f, GOLD, true, Gravity.CENTER), 2, 2)
        add(banner, txt(this, "Maître de cérémonie", 22f, CREAM, true, Gravity.CENTER), 0, 6)
        add(banner, txt(this, "De 7 à 65 ans · 3 ou 4 générations autour de la table", 14f, MUTED, false, Gravity.CENTER), 0, 2)
        add(col, banner, 0, 12)

        add(col, action(
            this,
            "🎲  LANCER UNE CARTE AU HASARD",
            GOLD, NIGHT, 0, 18f
        ) { randomCard() }, 0, 10)

        val auto = card(this, PANEL, LINE, 18)
        val ar = row(this, gravity = Gravity.CENTER_VERTICAL)
        ar.addView(txt(this, "Pilote automatique", 15f, CREAM, true).also {
            it.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        ar.addView(action(
            this,
            if (State.autoPilot) "ACTIVÉ ✓" else "DÉSACTIVÉ",
            if (State.autoPilot) GREEN else CARD2,
            if (State.autoPilot) NIGHT else MUTED,
            0, 13f
        ) {
            State.autoPilot = !State.autoPilot
            vibrate(this, 40)
            render()
        })
        add(auto, ar, 0, 2)
        add(auto, txt(this, "Une fois activé, « Suivante » enchaîne une nouvelle carte au hasard dans une catégorie surprise : vous n'avez plus qu'à animer !", 12f, MUTED), 0, 0)
        add(col, auto, 0, 12)

        add(col, txt(this, "LES JEUX", 15f, GOLD, true), 4, 0)
        val pairs = listOf(
            listOf(State.QUESTIONS, State.MIMES),
            listOf(State.DEVINETTES, State.BLINDS),
            listOf(State.ANIMATIONS, State.VOTES)
        )
        for (pair in pairs) {
            val r = spread(
                deckButton(pair[0]),
                deckButton(pair[1])
            )
            add(col, r, 8, 0)
        }
        add(col, spread(deckButton(State.MOTS), action(this, "🎁 Tirage au sort", CARD, GOLD, 16f) {
            State.screen = "tirage"; render()
        }), 8, 0)

        add(col, txt(this, "PAR THÈME (QUESTIONS)", 15f, GOLD, true), 16, 0)
        val icons = mapOf(
            "Foot" to "⚽", "Cinéma" to "🎬", "Musique" to "🎵", "Culture générale" to "🌍",
            "Noël" to "🎄", "Enfants" to "🧸", "Malins" to "🧠"
        )
        val themePairs = listOf(
            listOf("Foot", "Cinéma"),
            listOf("Musique", "Culture générale"),
            listOf("Noël", "Enfants"),
            listOf("Malins", "Tous les thèmes")
        )
        for (pair in themePairs) {
            val bs = pair.map { th ->
                val n = Content.questions.count { it.theme == th }
                val label = if (th == "Tous les thèmes") "🌐 Tous les thèmes\n(${Content.questions.size} questions)"
                else "${icons[th] ?: "❓"} $th\n$n questions"
                action(this, label, CARD, if (th == "Tous les thèmes") GOLD else CREAM, 14f) {
                    openTheme(if (th == "Tous les thèmes") null else th)
                }
            }
            add(col, spread(bs[0], bs[1]), 8, 0)
        }

        add(col, txt(this, "OUTILS DU MAÎTRE DE CÉRÉMONIE", 15f, GOLD, true), 16, 0)
        val tools = listOf(
            "🎱 Bingo de Noël" to "bingo",
            "⏱️ Minuteur" to "chrono",
            "📋 Programme" to "programme",
            "🏆 Scores" to "scores",
            "💡 Astuces MC" to "aide",
            "🔀 Mélanger tout" to "shuffle"
        )
        for (i in tools.indices step 2) {
            val a = tools[i]; val b = tools[i + 1]
            val r = spread(
                action(this, a.first, CARD, CREAM, 15f) { toolClick(a.second) },
                action(this, b.first, CARD, CREAM, 15f) { toolClick(b.second) }
            )
            add(col, r, 8, 0)
        }

        add(col, txt(this, "📦 ${Content.totalCards} cartes · ${Content.blinds.size} extraits audio · 30 cases de bingo · tout est hors ligne", 12f, MUTED, false, Gravity.CENTER), 14, 0)
        footer(col)
    }

    private fun deckButton(key: String): Button {
        val n = State.deckSize(key)
        return action(this, "${State.deckNames[key]}\n$n cartes", CARD, CREAM, 15f) {
            stopLocalTimer()
            State.themeFilter = null
            State.currentDeck = key
            State.screen = if (key == State.BLINDS) "blind" else "deck"
            render()
        }
    }

    private fun toolClick(id: String) {
        when (id) {
            "shuffle" -> {
                State.decks.forEach { State.reshuffle(it) }
                vibrate(this, 120)
                toast(this, "Toutes les cartes ont été mélangées !")
            }
            else -> { State.screen = id; render() }
        }
    }

    // ------------------------------------------------------------------ CARTES

    private fun deckScreen(col: LinearLayout) {
        val key = State.currentDeck
        val idx = State.currentIndex(key)
        val filtered = key == State.QUESTIONS && State.themeFilter != null
        header(col, "${State.deckNames[key]}${if (filtered) " · ${State.themeFilter}" else ""}",
            "Carte ${State.positionText(key)}${if (State.bigFont) " · Gros caractères" else ""}")
        stopLocalTimer()
        if (filtered) {
            add(col, action(this, "🌐 Revenir à tous les thèmes", PANEL, GOLD, 13f) {
                openTheme(null)
            }, 0, 0)
        }

        when (key) {
            State.QUESTIONS -> questionCard(col, Content.questions[idx])
            State.MIMES -> mimeCard(col, Content.mimes[idx])
            State.DEVINETTES -> devinetteCard(col, Content.devinettes[idx])
            State.ANIMATIONS -> animationCard(col, Content.animations[idx])
            State.VOTES -> voteCard(col, Content.votes[idx])
            State.MOTS -> motCard(col, Content.motsInterdits[idx])
        }
        add(col, scoreStrip(), 14, 0)
        add(col, navButtons(key), 10, 0)
        footer(col)
    }

    private fun badge(text: String, fg: Int = GOLD, fill: Int = PANEL): TextView =
        txt(this, text, 12f, fg, true, Gravity.CENTER).apply {
            background = roundBg(fill, LINE, 1, 12)
            pad(this, 10, 5, 10, 5)
        }

    private fun tagRow(vararg tags: String): LinearLayout {
        val l = row(this)
        tags.forEach { l.addView(badge(it)); l.addView(hspace(this, 8)) }
        return l
    }

    private fun scoreStrip(): LinearLayout {
        val s = State.teams.joinToString("   ·   ") { "$it : ${State.scores[it] ?: 0} pt(s)" }
        return card(this, PANEL, LINE, 14).also {
            add(it, txt(this, "🏆 $s", 13f, GOLD, true, Gravity.CENTER), 0, 0)
        }
    }

    private fun pointButtons(): LinearLayout {
        val l = row(this)
        State.teams.forEach { t ->
            val b = action(this, "+1 $t", CARD2, CREAM, 13f) {
                val v = State.addScore(t, 1)
                vibrate(this, 40)
                toast(this, "$t → $v pt(s)")
                render()
            }
            l.addView(b, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        }
        return l
    }

    private fun navButtons(key: String): LinearLayout {
        val r = row(this)
        r.addView(action(this, "◀ Avant", PANEL, MUTED, 13f) {
            State.prev(key); render()
        }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.9f))
        r.addView(hspace(this, 6))
        r.addView(action(this, "🔀 Mélanger", PANEL, GOLD, 13f) {
            State.reshuffle(key); render()
        }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.1f))
        r.addView(hspace(this, 6))
        r.addView(action(this, if (State.autoPilot) "▶ Aléatoire" else "Suivante ▶", GOLD, NIGHT, 0, 13f) {
            if (State.autoPilot) randomCard() else { State.next(key); render() }
        }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.2f))
        return r
    }

    private fun addAnswer(col: LinearLayout, title: String, answer: String, hint: String = "") {
        val c = card(this, CARD2, GOLD, 20)
        add(c, txt(this, title, 13f, GOLD, true), 0, 4)
        add(c, txt(this, answer, 24f, CREAM, true, Gravity.CENTER), 0, 4)
        if (hint.isNotEmpty()) add(c, txt(this, "💡 $hint", 13f, MUTED, false, Gravity.CENTER), 2, 0)
        add(col, c, 10, 0)
    }

    private fun questionCard(col: LinearLayout, q: Question) {
        val c = card(this, CARD, LINE, 24)
        add(c, tagRow("Thème : ${q.theme}", "⭐ ${q.pts} pt(s)"), 0, 12)
        add(c, txt(this, q.q, 23f, CREAM, true, Gravity.CENTER), 0, 6)
        add(col, c, 0, 10)

        if (!State.revealed) {
            add(col, action(this, "👁  VOIR LA RÉPONSE", GOLD, NIGHT, 0, 16f) {
                State.revealed = true; vibrate(this, 60); render()
            }, 0, 0)
        } else {
            addAnswer(col, "RÉPONSE", q.r, q.indice)
            add(col, pointButtons(), 10, 0)
        }
    }

    private fun localTimerBlock(seconds: Int, labelInit: String = "⏱ ${seconds} s"): View {
        val c = card(this, PANEL, LINE, 16)
        localLabel = txt(this, labelInit, 22f, GOLD, true, Gravity.CENTER)
        add(c, localLabel!!, 0, 6)
        localButton = action(this, "▶ Démarrer le chrono", CARD2, CREAM, 14f) { toggleLocalTimer(seconds) }
        add(c, localButton!!, 0, 0)
        return c
    }

    private fun stopLocalTimer() {
        localTick?.let { handler.removeCallbacks(it) }
        localTick = null
        localRunning = false
    }

    private fun toggleLocalTimer(seconds: Int) {
        if (localRunning) {
            localRunning = false
            localTick?.let { handler.removeCallbacks(it) }
            localTick = null
            localButton?.text = "▶ Reprendre"
            return
        }
        if (localLeft <= 0) localLeft = seconds
        localRunning = true
        localButton?.text = "⏸ Pause"
        val r = object : Runnable {
            override fun run() {
                if (!localRunning) return
                localLeft--
                localLabel?.text = if (localLeft <= 0) "⏰ TEMPS ÉCOULÉ !" else "⏱ ${fmt(localLeft)}"
                if (localLeft <= 0) {
                    localRunning = false
                    localTick = null
                    vibrate(this@MainActivity, 500)
                    toast(this@MainActivity, "⏰ Temps écoulé !")
                    localButton?.text = "↻ Relancer ${seconds} s"
                    localLeft = 0
                } else handler.postDelayed(this, 1000)
            }
        }
        localTick = r
        handler.postDelayed(r, 1000)
    }

    private fun mimeCard(col: LinearLayout, m: Mime) {
        localLeft = m.duree
        val c = card(this, CARD, LINE, 24)
        add(c, tagRow("🎭 À MIMER", m.niveau, "⏱ ${m.duree} s"), 0, 14)
        add(c, txt(this, m.texte, 27f, CREAM, true, Gravity.CENTER), 0, 6)
        add(c, txt(this, "Celui qui mime ne parle pas : la tablée doit deviner !", 13f, MUTED, false, Gravity.CENTER), 0, 0)
        add(col, c, 0, 10)
        add(col, localTimerBlock(m.duree), 0, 0)
    }

    private fun devinetteCard(col: LinearLayout, d: Devinette) {
        val c = card(this, CARD, LINE, 24)
        add(c, tagRow("🔍 DEVINETTE", d.niveau), 0, 14)
        add(c, txt(this, d.q, 23f, CREAM, true, Gravity.CENTER), 0, 4)
        add(col, c, 0, 10)
        if (!State.revealed) {
            add(col, action(this, "👁  VOIR LA RÉPONSE", GOLD, NIGHT, 0, 16f) {
                State.revealed = true; vibrate(this, 60); render()
            }, 0, 0)
        } else {
            addAnswer(col, "RÉPONSE", d.r, d.indice)
            add(col, pointButtons(), 10, 0)
        }
    }

    private fun animationCard(col: LinearLayout, a: Animation) {
        localLeft = a.duree
        val tags = mutableListOf("✨ ANIMATION", a.niveau, "⏱ ${a.duree} s")
        if (!a.assis) tags.add("Debout / à bouger")
        val c = card(this, CARD, LINE, 24)
        add(c, tagRow(*tags.toTypedArray()), 0, 14)
        add(c, txt(this, a.texte, 22f, CREAM, true, Gravity.CENTER), 0, 0)
        add(col, c, 0, 10)
        add(col, localTimerBlock(a.duree), 0, 0)
    }

    private fun voteCard(col: LinearLayout, question: String) {
        val c = card(this, CARD, LINE, 24)
        add(c, tagRow("🗳️ QUI EST LE PLUS… ?"), 0, 14)
        add(c, txt(this, question, 25f, CREAM, true, Gravity.CENTER), 0, 6)
        add(c, txt(this, "Tout le monde désigne la même personne en même temps (ou vote à main levée) !", 13f, MUTED, false, Gravity.CENTER), 0, 0)
        add(col, c, 0, 10)
        add(col, spread(
            action(this, "👉 Tout le monde pointe !", CARD2, GOLD, 14f) { vibrate(this, 80) },
            action(this, "🎲 Tirer au hasard", CARD2, CREAM, 14f) {
                val p = if (State.participants.isNotEmpty()) State.participants.random() else "Aucun prénom saisi"
                vibrate(this, 80)
                toast(this, "👉 $p")
            }
        ), 0, 0)
    }

    private fun motCard(col: LinearLayout, m: MotInterdit) {
        localLeft = 60
        val c = card(this, CARD, RED, 24)
        add(c, tagRow("🚫 MOT INTERDIT", m.niveau), 0, 10)
        add(c, txt(this, m.mot.uppercase(), 36f, RED, true, Gravity.CENTER), 0, 12)
        add(c, txt(this, "Sujet : ${m.theme}", 20f, CREAM, true, Gravity.CENTER), 0, 6)
        add(c, txt(this, "Pendant 60 secondes, celui qui parle ne doit jamais prononcer ce mot !", 13f, MUTED, false, Gravity.CENTER), 0, 0)
        add(col, c, 0, 10)
        add(col, localTimerBlock(60), 0, 10)
        add(col, action(this, "⚠️ MOT PRONONCÉ !", CARD2, RED, 15f) {
            vibrate(this, 300)
            toast(this, "Aïe ! On relance ou on retire 1 point 😄")
        }, 0, 0)
    }

    // ------------------------------------------------------------------ BLIND TEST

    private fun blindScreen(col: LinearLayout) {
        val key = State.BLINDS
        val b = Content.blinds[State.currentIndex(key)]
        localLeft = 30
        header(col, "🎵 Blind test", "Carte ${State.positionText(key)} · ${b.cat}")
        stopLocalTimer()

        val c = card(this, CARD, LINE, 24)
        add(c, tagRow("Catégorie : ${b.cat}", "🎧 ${b.annee}"), 0, 10)
        add(c, txt(this, "Appuyez sur lecture pour faire écouter l'extrait (30 s) à la tablée, puis révélez les indices un par un.", 13f, MUTED, false, Gravity.CENTER), 0, 0)
        add(col, c, 0, 10)

        if (b.audio.isNotEmpty()) {
            var playButton: Button? = null
            playButton = action(
                this,
                if (playingFile == b.audio) "⏹ Arrêter l'extrait" else "▶ Écouter l'extrait (30 s)",
                GOLD, NIGHT, 0, 17f
            ) { playButton?.let { playSample(b.audio, it) } }
            add(col, playButton, 4, 0)
        }

        for (i in 1..3) {
            if (State.clueLevel >= i) {
                val cl = card(this, PANEL, LINE, 16)
                add(cl, txt(this, "💡 INDICE $i", 12f, GOLD, true), 0, 4)
                val clue = if (i == 1) b.i1 else if (i == 2) b.i2 else b.i3
                add(cl, txt(this, clue, 17f, CREAM), 0, 0)
                add(col, cl, 8, 0)
            }
        }

        add(col, localTimerBlock(30), 10, 0)

        if (!State.revealed) {
            add(col, spread(
                action(this, "💡 Indice suivant", CARD2, GOLD, 14f) {
                    if (State.clueLevel < 3) { State.clueLevel++; vibrate(this, 50); render() }
                    else toast(this, "Tous les indices sont déjà donnés !")
                },
                action(this, "👁 Révéler", GOLD, NIGHT, 0, 14f) {
                    State.revealed = true; vibrate(this, 80); render()
                }
            ), 10, 0)
        } else {
            addAnswer(col, "🎵 RÉPONSE", "${b.titre}\n${b.artiste} · ${b.annee}")
            add(col, pointButtons(), 10, 0)
        }
        add(col, scoreStrip(), 12, 0)
        add(col, navButtons(key), 10, 0)
        footer(col)
    }

    // ------------------------------------------------------------------ BINGO

    private fun bingoScreen(col: LinearLayout) {
        header(col, "🎱 Bingo de Noël", "Cochez les cases vraies pour vous : 5 en ligne = BINGO !")
        if (State.bingoWon) {
            val w = card(this, GOLD, GOLD, 20)
            add(w, txt(this, "🎉 BINGO ! 🎉", 28f, NIGHT, true, Gravity.CENTER), 0, 0)
            add(col, w, 0, 10)
        }
        val grid = GridLayout(this).apply {
            columnCount = 5
            rowCount = 5
            alignmentMode = GridLayout.ALIGN_BOUNDS
            background = roundBg(PANEL, LINE, 1, 18)
            pad(this, 8, 8, 8, 8)
        }
        val cellSize = max(dp(this, 64), (resources.displayMetrics.widthPixels - dp(this, 68)) / 5)
        for (i in 0 until 25) {
            val t = TextView(this).apply {
                text = if (State.bingoMarks[i]) "✓ ${State.bingoCells[i]}" else State.bingoCells[i]
                setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(this@MainActivity, if (i == 12) 12f else 11.5f))
                setTextColor(if (State.bingoMarks[i]) NIGHT else CREAM)
                gravity = Gravity.CENTER
                setLineSpacing(0f, 1.05f)
                background = roundBg(
                    if (i == 12) GOLD else if (State.bingoMarks[i]) GREEN else CARD,
                    if (State.bingoMarks[i]) GREEN else LINE, 1, 12
                )
                pad(this, 4, 6, 4, 6)
                setOnClickListener {
                    if (i == 12) return@setOnClickListener
                    State.bingoMarks[i] = !State.bingoMarks[i]
                    if (State.bingoMarks[i] && State.checkBingo()) {
                        State.bingoWon = true
                        vibrate(this@MainActivity, 600)
                        toast(this@MainActivity, "🎉 BINGO ! Bravo à la table !")
                    }
                    render()
                }
            }
            grid.addView(t, GridLayout.LayoutParams(GridLayout.spec(i / 5, 1f), GridLayout.spec(i % 5, 1f)).apply {
                width = cellSize
                height = cellSize
                setMargins(dp(this@MainActivity, 3), dp(this@MainActivity, 3), dp(this@MainActivity, 3), dp(this@MainActivity, 3))
            })
        }
        add(col, grid, 4, 12)
        add(col, spread(
            action(this, "🔄 Nouvelle grille", GOLD, NIGHT, 0, 14f) {
                State.newBingo(); vibrate(this, 80); render()
            },
            action(this, "🧹 Effacer les cases", PANEL, CREAM, 14f) {
                State.bingoMarks = BooleanArray(25) { false }
                State.bingoMarks[12] = true
                State.bingoWon = false
                render()
            }
        ), 0, 0)
        footer(col)
    }

    // ------------------------------------------------------------------ TIRAGE AU SORT

    private fun tirageScreen(col: LinearLayout) {
        header(col, "🎁 Tirage au sort", "Formez les équipes ou désignez une personne à tour de rôle")
        val c = card(this, CARD, LINE, 20)
        add(c, txt(this, "Prénoms de la tablée (séparés par des virgules ou des retours à la ligne)", 14f, MUTED), 0, 8)
        val input = EditText(this).apply {
            hint = "Ex. : Léo, Mamie, Papi, Camille, Tom…"
            setText(State.participants.joinToString(", "))
            setTextColor(CREAM)
            setHintTextColor(MUTED)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = 2
            textSize = sp(this@MainActivity, 16f)
            background = roundBg(PANEL, LINE, 1, 12)
            pad(this, 12, 10, 12, 10)
        }
        add(c, input, 0, 10)
        add(c, action(this, "✓ Enregistrer les prénoms", GOLD, NIGHT, 0, 14f) {
            State.participants = input.text.toString()
                .split(",", "\n", ";")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toMutableList()
            vibrate(this, 60)
            toast(this, "${State.participants.size} participant(s) enregistré(s)")
            render()
        }, 0, 0)
        add(col, c, 0, 10)

        if (State.lastDraw.isNotEmpty()) {
            val d = card(this, CARD2, GOLD, 20)
            add(d, txt(this, "🎯 RÉSULTAT", 13f, GOLD, true), 0, 4)
            add(d, txt(this, State.lastDraw, 24f, CREAM, true, Gravity.CENTER), 0, 0)
            add(col, d, 0, 10)
        }

        val p = State.participants
        if (p.isNotEmpty()) {
            add(col, txt(this, "${p.size} participant(s) : ${p.joinToString(" · ")}", 13f, MUTED), 4, 0)
            add(col, spread(
                action(this, "1 personne", PANEL, CREAM, 14f) {
                    State.lastDraw = p.random(); vibrate(this, 120); render()
                },
                action(this, "2 personnes", PANEL, CREAM, 14f) {
                    val two = p.shuffled().take(minOf(2, p.size))
                    State.lastDraw = two.joinToString(" & "); vibrate(this, 120); render()
                }
            ), 8, 0)
            if (p.size >= 4) {
                add(col, action(this, "⚖️ Former 2 équipes équilibrées", CARD2, GOLD, 14f) {
                    val sh = p.shuffled()
                    val a = sh.filterIndexed { i, _ -> i % 2 == 0 }
                    val b = sh.filterIndexed { i, _ -> i % 2 == 1 }
                    State.lastDraw = "Équipe A : ${a.joinToString(", ")}\n\nÉquipe B : ${b.joinToString(", ")}"
                    vibrate(this, 150)
                    render()
                }, 8, 0)
            }
        }
        footer(col)
    }

    // ------------------------------------------------------------------ MINUTEUR

    private fun chronoScreen(col: LinearLayout) {
        header(col, "⏱️ Minuteur", "Pour les mimes, les défis, les tours de parole…")
        chronoLabel = txt(this, fmt(chronoLeft), 68f, if (chronoLeft == 0) RED else GOLD, true, Gravity.CENTER)
        val c = card(this, CARD, GOLD, 24)
        add(c, chronoLabel!!, 6, 10)
        chronoBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = max(chronoTotal, 1)
            progress = chronoLeft
        }
        add(c, chronoBar!!, 0, 12)
        val b = action(
            this,
            if (chronoRunning) "⏸ Pause" else if (chronoLeft <= 0) "↻ Relancer ${chronoTotal} s" else if (chronoLeft < chronoTotal) "▶ Reprendre" else "▶ Démarrer",
            GOLD, NIGHT, 0, 16f
        ) { toggleChrono() }
        add(c, b, 0, 0)
        add(col, c, 0, 12)

        add(col, txt(this, "Durées rapides", 14f, GOLD, true), 2, 0)
        val presets = listOf(20, 30, 45, 60, 90, 120, 180)
        for (i in presets.indices step 3) {
            val items = presets.subList(i, minOf(i + 3, presets.size)).map { s ->
                action(this, "${s} s", if (chronoTotal == s) CARD2 else PANEL,
                    if (chronoTotal == s) GOLD else CREAM, 14f) {
                    setChrono(s)
                }
            }
            add(col, spread(*items.toTypedArray()), 8, 0)
        }
        footer(col)
    }

    private fun fmt(sec: Int): String = "%02d:%02d".format(sec / 60, sec % 60)

    private fun setChrono(sec: Int) {
        stopChronoTicks()
        chronoRunning = false
        chronoTotal = sec
        chronoLeft = sec
        render()
    }

    private fun toggleChrono() {
        if (chronoRunning) {
            chronoRunning = false
            stopChronoTicks()
            render()
            return
        }
        if (chronoLeft <= 0) chronoLeft = chronoTotal
        chronoRunning = true
        render()
        val r = object : Runnable {
            override fun run() {
                if (!chronoRunning) return
                chronoLeft--
                updateChronoUi()
                if (chronoLeft <= 0) {
                    chronoRunning = false
                    stopChronoTicks()
                    vibrate(this@MainActivity, 600)
                    toast(this@MainActivity, "⏰ Temps écoulé !")
                    render()
                } else handler.postDelayed(this, 1000)
            }
        }
        chronoTick = r
        handler.postDelayed(r, 1000)
    }

    private fun stopChronoTicks() {
        chronoTick?.let { handler.removeCallbacks(it) }
        chronoTick = null
    }

    private fun updateChronoUi() {
        chronoLabel?.text = if (chronoLeft <= 0) "⏰ 00:00" else fmt(chronoLeft)
        chronoLabel?.setTextColor(if (chronoLeft <= 10) RED else GOLD)
        chronoBar?.progress = max(chronoLeft, 0)
    }

    // ------------------------------------------------------------------ PROGRAMME

    private data class Step(val title: String, val detail: String, val minutes: Int, val game: String)

    private val steps = listOf(
        Step("1. Accueil & apéro", "On se retrouve, on distribue les prénoms et on forme des équipes mixtes (enfants + adultes).", 20, "tirage"),
        Step("2. Grand repas", "Le moment de se régaler… et de lancer une première devinette entre deux plats.", 90, "devinettes"),
        Step("3. Questions pour tous", "Tour de table : mélangez thèmes Noël, Culture, Enfants et Malins selon qui répond.", 20, "questions"),
        Step("4. Blind test", "Chants de Noël, générations et dessins animés : indices progressifs pour que les plus jeunes jouent aussi.", 25, "blinds"),
        Step("5. Mimes en équipes", "À tour de rôle, un membre mime, son équipe devine. Chrono 60 s.", 20, "mimes"),
        Step("6. Animations & fous rires", "Compliments, histoire à trous, qui suis-je ?, défis… on alterne calme et énergie.", 25, "animations"),
        Step("7. Bingo de Noël", "Idéal pendant le café ou le digestif : chacun coche ses cases sur le même écran.", 15, "bingo"),
        Step("8. « Qui est le plus… ? »", "Le grand moment complicité entre générations, tout le monde pointe en même temps.", 15, "votes"),
        Step("9. Cadeaux & mots interdits", "Pendant l'échange, un mot interdit pour relancer l'ambiance.", 30, "mots"),
        Step("10. Minuit, vœux & chants", "Chacun dit un vœu pour la personne à sa droite, puis on chante ensemble !", 20, "chrono")
    )

    private fun programmeScreen(col: LinearLayout) {
        header(col, "📋 Programme du réveillon", "Un déroulé clé en main, modifiable au fil de la soirée")
        steps.forEachIndexed { i, s ->
            val c = card(this, if (State.programDone[i]) PANEL else CARD,
                if (State.programDone[i]) GREEN else LINE, 16)
            val top = row(this, gravity = Gravity.CENTER_VERTICAL)
            top.addView(txt(this, if (State.programDone[i]) "☑ " else "☐ ", 18f, GOLD, true))
            top.addView(txt(this, s.title, 17f, CREAM, true).also {
                it.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            top.addView(txt(this, "~${s.minutes} min", 12f, MUTED))
            top.setOnClickListener { State.programDone[i] = !State.programDone[i]; vibrate(this, 40); render() }
            add(c, top, 0, 4)
            add(c, txt(this, s.detail, 13f, MUTED), 0, 8)
            add(c, action(this, "▶ Lancer cette étape", CARD2, GOLD, 13f) {
                when (s.game) {
                    "chrono" -> { setChrono(60); State.screen = "chrono" }
                    "blinds" -> { State.currentDeck = State.BLINDS; State.screen = "blind" }
                    "bingo", "tirage" -> { State.screen = s.game }
                    else -> { State.currentDeck = s.game; State.screen = "deck" }
                }
                render()
            }, 0, 0)
            add(col, c, 8, 0)
        }
        footer(col)
    }

    // ------------------------------------------------------------------ SCORES

    private fun scoresScreen(col: LinearLayout) {
        header(col, "🏆 Tableau d'honneur", "Attribuez les points directement depuis chaque carte")
        State.teams.forEach { t ->
            val c = card(this, CARD, LINE, 18)
            val r = row(this, gravity = Gravity.CENTER_VERTICAL)
            r.addView(txt(this, t, 18f, CREAM, true).also {
                it.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            r.addView(txt(this, "${State.scores[t] ?: 0}", 28f, GOLD, true))
            add(c, r, 0, 8)
            add(c, spread(
                action(this, "−1", PANEL, RED, 15f) { State.addScore(t, -1); vibrate(this, 30); render() },
                action(this, "+1", CARD2, GREEN, 15f) { State.addScore(t, 1); vibrate(this, 30); render() },
                action(this, "+2", CARD2, GOLD, 15f) { State.addScore(t, 2); vibrate(this, 30); render() },
                action(this, "✕", PANEL, MUTED, 13f) {
                    if (State.teams.size <= 1) toast(this, "Gardez au moins une équipe !")
                    else {
                        State.teams.remove(t); State.scores.remove(t); render()
                    }
                }
            ), 0, 0)
            add(col, c, 8, 0)
        }
        val addC = card(this, PANEL, LINE, 16)
        val input = EditText(this).apply {
            hint = "Nom d'une autre équipe ou d'un joueur"
            setTextColor(CREAM); setHintTextColor(MUTED)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
            textSize = sp(this@MainActivity, 15f)
            background = roundBg(CARD, LINE, 1, 12)
            pad(this, 12, 8, 12, 8)
        }
        add(addC, input, 0, 8)
        add(addC, action(this, "➕ Ajouter une équipe / un joueur", GOLD, NIGHT, 0, 14f) {
            val n = input.text.toString().trim()
            if (n.isEmpty()) toast(this, "Saisissez un nom") else {
                if (!State.teams.contains(n)) { State.teams.add(n); State.scores[n] = 0 }
                render()
            }
        }, 0, 0)
        add(col, addC, 10, 0)
        add(col, action(this, "🔄 Remettre les scores à zéro", CARD, MUTED, 14f) {
            State.resetScores(); vibrate(this, 80); toast(this, "Scores remis à zéro"); render()
        }, 10, 0)
        footer(col)
    }

    // ------------------------------------------------------------------ ASTUCES

    private fun aideScreen(col: LinearLayout) {
        header(col, "💡 Astuces maître de cérémonie")
        val blocks = listOf(
            "🎯 3 ou 4 générations à la table",
            "• Formez des équipes MIXTES (un enfant + un adulte + un grand-parent) : chacun apporte ses souvenirs et ses réflexes.\n" +
            "• Alternez les rythmes : une question calme, un mime ou une animation debout, puis un moment plus doux (compliments, souvenirs).\n" +
            "• Pour les blinds, donnez les 3 indices progressivement : les plus jeunes trouvent au 1er, les aînés brillent sur les classiques.\n" +
            "• Ne corrigez pas trop vite : laissez la tablée débattre, c'est là que naissent les fous rires.",
            "🖥️ Comment tenir l'écran",
            "• Posez le téléphone ou la tablette au centre de la table, ou branchez-le sur une TV / un vidéoprojecteur.\n" +
            "• Le bouton « A+ » en haut agrandit les caractères pour que tout le monde lise de loin.\n" +
            "• Le bouton « 🎲 Au hasard » ou le « Pilote automatique » évite de choisir : l'application gère l'ambiance.\n" +
            "• Utilisez le minuteur pour cadencer les mimes, les mots interdits et les tours de parole.",
            "🔊 Blind test : les extraits audio",
            "• Les 53 extraits (30 secondes chacun) sont intégrés dans l'application : appuyez sur « ▶ Écouter l'extrait » et posez le téléphone au centre de la table, ou connectez une enceinte Bluetooth.\n" +
            "• Donnez les indices un par un avec « 💡 Indice suivant », puis révélez le titre, l'artiste et l'année.\n" +
            "• Tout fonctionne hors ligne : aucun streaming, aucune connexion requise.",
            "🏆 Points & programme",
            "• Les points s'ajoutent en un tap directement sous chaque carte (+1 / +2), et le « Tableau d'honneur » permet d'ajouter d'autres joueurs.\n" +
            "• le « Programme » coche chaque étape au fil de la soirée et lance la catégorie associée en un appui.\n" +
            "• Le « Bingo de Noël » se coche à plusieurs : une ligne complète (horizontale, verticale ou diagonale) déclenche le BINGO !"
        )
        blocks.forEach { s ->
            if (s.startsWith("🎯") || s.startsWith("🖥️") || s.startsWith("🔊") || s.startsWith("🏆")) {
                add(col, txt(this, s, 17f, GOLD, true), 14, 0)
            } else {
                add(col, card(this, CARD, LINE, 16).also { add(it, txt(this, s, 14f, CREAM), 0, 0) }, 4, 0)
            }
        }
        add(col, txt(this, "Joyeux réveillon à toute la famille ! 🎄✨", 17f, GOLD, true, Gravity.CENTER), 18, 0)
        footer(col)
    }
}
