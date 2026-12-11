package com.motionplay.alpha

import android.app.Activity
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Bitmap
import android.graphics.RectF
import android.media.MediaPlayer
import android.speech.tts.TextToSpeech
import androidx.core.content.FileProvider
import java.io.File
import java.time.LocalDate
import java.time.temporal.WeekFields
import java.util.Locale
import kotlin.math.hypot

internal class FiestaArcade(
    private val activity: Activity,
    private val playSound: (Float, Float) -> Unit,
    private val openClassic: () -> Unit
) {
    private val preferences = activity.getSharedPreferences("fiesta", Activity.MODE_PRIVATE)
    private val art = FiestaCanvas()
    private var filipino = preferences.getBoolean("filipino", false)
    private var difficulty = Difficulty.entries[preferences.getInt("difficulty", 1)]
    @Volatile var performance = Performance.entries[preferences.getInt("performance", 1)]
        private set
    var diagnostics = preferences.getBoolean("diagnostics", true)
        private set
    var effectsVolume = preferences.getInt("effects", 2)
        private set
    private var musicVolume = preferences.getInt("music", 1)
    private var voice = preferences.getBoolean("voice", true)
    private var dwellMs = preferences.getInt("dwell", 800)
    private var lesson = Lesson.LETTERS
    private var stage = Shelf.HOME
    private var game = ArcadeGame.PABITIN
    private var round: ArcadeRound? = null
    private var pabitinMode = PabitinMode.SOLO
    private var pabitinMatch: PabitinMatch? = null
    private var matchHits = emptyList<Pair<Int, Prize>>()
    private var matchHitAt = 0L
    private val readyCountdown = ReadyCountdown()
    @Volatile var palayokTracking = false
        private set
    @Volatile var multiplayerTracking = false
        private set
    private var family = false
    private val weeklyGame: ArcadeGame
        get() = ArcadeGame.entries[LocalDate.now().get(WeekFields.ISO.weekOfWeekBasedYear()) % 3]
    private val familyScores = mutableListOf<Int>()
    private var buttons = emptyList<ArcadeButton>()
    private val dwell = MenuDwell()
    private var suppressArrivalHover = false
    private var dwellBlockedUntil = 0L
    private var lastTick = 0L
    private var lastFrame = 0L
    private val swipeHistory = SwipeHistory()
    private var countdown = 0L
    private var lastBeat = 0
    private var reportedAnswer = ""
    private var feedback = RoundEvent.NONE
    private var feedbackAt = 0L
    private var benchmarkStarted = 0L
    private var benchmarkAt = 0L
    private val readings = mutableListOf<String>()
    private var report = ""
    private var confirmScoreShare = false
    private var ttsReady = false
    private var speechLocale: Locale? = null
    private var speechAvailable = false
    private var speaker: TextToSpeech? = TextToSpeech(activity) { status ->
        ttsReady = status == TextToSpeech.SUCCESS
    }
    private var music: MediaPlayer? = null
    private var suspended = false

    private fun tr(en: String, fil: String) = if (filipino) fil else en
    private fun remember(key: String, value: Int) = preferences.edit().putInt(key, value).apply()
    private fun remember(key: String, value: Boolean) = preferences.edit().putBoolean(key, value).apply()
    private fun best(game: ArcadeGame) = preferences.getInt("best_${game.name}", 0)
    fun record(game: ArcadeGame, score: Int) {
        if (score > best(game)) remember("best_${game.name}", score)
    }

    private fun speak(text: String) {
        if (!voice || !ttsReady || suspended) return
        val engine = speaker ?: return
        val language = if (filipino) Locale.forLanguageTag("fil-PH") else Locale.ENGLISH
        if (speechLocale != language) {
            val offlineVoice = engine.voices?.firstOrNull {
                !it.isNetworkConnectionRequired && it.locale.language == language.language
            }
            speechAvailable = offlineVoice != null && engine.setVoice(offlineVoice) == TextToSpeech.SUCCESS
            speechLocale = language
        }
        if (speechAvailable) {
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "fiesta")
        }
    }

    private fun sound(rate: Float = 1f) {
        if (effectsVolume > 0) playSound(effectsVolume / 3f, rate)
    }

    fun pause() {
        suspended = true
        lastTick = 0L
        swipeHistory.clear()
        dwell.reset()
        speaker?.stop()
        music?.pause()
    }

    fun resume() {
        suspended = false
        syncMusic()
    }

    fun close() {
        speaker?.shutdown()
        speaker = null
        music?.release()
        music = null
    }

    private fun syncMusic() {
        val playing = !suspended && musicVolume > 0 && (stage == Shelf.ROUND || stage == Shelf.COUNTDOWN)
        if (playing && music == null) music = MediaPlayer.create(activity, R.raw.fiesta_loop)?.apply { isLooping = true }
        music?.let {
            val volume = musicVolume * .12f
            it.setVolume(volume, volume)
            if (playing && !it.isPlaying) it.start()
            if (!playing && it.isPlaying) it.pause()
        }
    }

    fun home() {
        family = false
        confirmScoreShare = false
        transition(Shelf.HOME, android.os.SystemClock.elapsedRealtime())
    }

    fun back(): Boolean {
        if (stage == Shelf.HOME) return false
        if (stage == Shelf.PARENT_GATE && confirmScoreShare) {
            confirmScoreShare = false
            transition(Shelf.RESULTS, android.os.SystemClock.elapsedRealtime())
        } else home()
        return true
    }

    private fun transition(next: Shelf, now: Long) {
        stage = next
        palayokTracking = game == ArcadeGame.PALAYOK && next == Shelf.ROUND
        multiplayerTracking = pabitinMatch != null && (next == Shelf.COUNTDOWN || next == Shelf.ROUND)
        dwell.reset()
        suppressArrivalHover = next == Shelf.RESULTS
        dwellBlockedUntil = now + 320
        buttons = emptyList()
        syncMusic()
    }

    fun benchmark(now: Long, metrics: String) {
        if (benchmarkStarted == 0L) return
        if (now - benchmarkAt >= 1_000) {
            benchmarkAt = now
            readings += "${(now - benchmarkStarted) / 1_000}s  $metrics"
        }
        if (now - benchmarkStarted >= 30_000) {
            report = (listOf("MotionPlay AI • local 30 s benchmark", android.os.Build.MODEL) + readings).joinToString("\n")
            benchmarkStarted = 0L
        }
    }

    private fun share(text: String) {
        activity.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }, tr("Share", "Ibahagi")))
    }

    private fun shareScore(result: ArcadeRound) {
        val score = "${tr("Score", "Puntos")} ${result.score}"
        val badge = if (result.score > 0 && result.score == best(game)) tr("Personal best", "Personal na rekord")
            else tr("Round complete", "Tapos ang round")
        val invitation = tr("Try the same family challenge!", "Subukan din ang hamon ng pamilya!")
        val image = Bitmap.createBitmap(1000, 480, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(image)
        art.backdrop(canvas)
        art.text(canvas, "MotionPlay AI", 500f, 104f, 34f, art.yellow, true)
        art.text(canvas, game.title, 500f, 184f, 56f, center = true)
        art.icon(canvas, game, 170f, 257f, true, "A", 48f)
        art.text(canvas, score, 500f, 280f, 51f, art.yellow, true)
        art.text(canvas, badge, 500f, 340f, 28f, center = true)
        art.text(canvas, invitation, 500f, 412f, 25f, center = true)
        val folder = File(activity.cacheDir, "scorecards").apply { mkdirs() }
        val file = File(folder, "motionplay-score.png")
        try {
            file.outputStream().use { check(image.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            val uri = FileProvider.getUriForFile(activity, "${activity.packageName}.scorecards", file)
            activity.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, "${game.title} • $score • $badge\n$invitation")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }, tr("Share scorecard", "Ibahagi ang puntos")))
        } finally {
            image.recycle()
        }
    }

    private fun action(id: String, now: Long) {
        when {
            id.startsWith("game:") -> {
                game = ArcadeGame.valueOf(id.substringAfter(':'))
                pabitinMode = PabitinMode.SOLO
                pabitinMatch = null
                family = false
                transition(Shelf.DETAILS, now)
            }
            id == "home" -> home()
            id == "family" -> transition(Shelf.FAMILY, now)
            id == "familyStart" -> {
                game = weeklyGame
                pabitinMode = PabitinMode.SOLO
                pabitinMatch = null
                family = true
                familyScores.clear()
                transition(Shelf.DETAILS, now)
            }
            id == "scores" -> transition(Shelf.SCORES, now)
            id == "settings" -> transition(Shelf.SETTINGS, now)
            id == "help" -> transition(Shelf.HELP, now)
            id == "parent" -> { confirmScoreShare = false; transition(Shelf.PARENT_GATE, now) }
            id == "gate12" -> if (confirmScoreShare) {
                confirmScoreShare = false
                transition(Shelf.RESULTS, now)
                round?.let(::shareScore)
            } else transition(Shelf.PARENT, now)
            id.startsWith("gate") -> transition(Shelf.PARENT_GATE, now)
            id == "language" -> { filipino = !filipino; remember("filipino", filipino) }
            id == "difficulty" -> { difficulty = Difficulty.entries[(difficulty.ordinal + 1) % 3]; remember("difficulty", difficulty.ordinal) }
            id == "performance" -> { performance = Performance.entries[(performance.ordinal + 1) % 3]; remember("performance", performance.ordinal) }
            id == "hud" -> { diagnostics = !diagnostics; remember("diagnostics", diagnostics) }
            id == "effects" -> { effectsVolume = (effectsVolume + 1) % 4; remember("effects", effectsVolume); sound() }
            id == "music" -> { musicVolume = (musicVolume + 1) % 4; remember("music", musicVolume); syncMusic() }
            id == "voice" -> { voice = !voice; remember("voice", voice); if (voice) speak(tr("Ready to play?", "Handa ka na ba?")) }
            id == "dwell" -> { dwellMs = when (dwellMs) { 650 -> 800; 800 -> 1_150; else -> 650 }; remember("dwell", dwellMs) }
            id.startsWith("pabitin:") -> pabitinMode = PabitinMode.valueOf(id.substringAfter(':'))
            id == "lesson" -> lesson = Lesson.entries[(lesson.ordinal + 1) % Lesson.entries.size]
            id == "begin" && game == ArcadeGame.CLASSIC -> openClassic()
            id == "begin" -> {
                pabitinMatch = if (game == ArcadeGame.PABITIN && !family && pabitinMode != PabitinMode.SOLO) {
                    PabitinMatch(pabitinMode, difficulty)
                } else null
                round = if (pabitinMatch == null) {
                    ArcadeRound(game, difficulty, if (difficulty == Difficulty.TODDLER) Lesson.PICTURES else lesson, filipino)
                } else null
                readyCountdown.reset()
                matchHits = emptyList()
                countdown = 3_000L
                lastBeat = 0
                lastTick = now
                swipeHistory.clear()
                reportedAnswer = ""
                feedback = RoundEvent.NONE
                speak(tr("Ready to play?", "Handa ka na ba?"))
                transition(Shelf.COUNTDOWN, now)
            }
            id == "share" -> { confirmScoreShare = true; transition(Shelf.PARENT_GATE, now) }
            id == "benchmark" -> {
                benchmarkStarted = now
                benchmarkAt = now
                readings.clear()
                report = ""
            }
            id == "report" -> if (report.isNotEmpty()) share(report)
        }
    }

    fun touch(x: Float, y: Float, width: Int, height: Int, now: Long) {
        if (width == 0 || height == 0) return
        val button = buttons.firstOrNull { it.contains(Cursor(x / width, y / height)) } ?: return
        action(button.id, now)
        dwell.tap(button.id, now)
        dwellBlockedUntil = now + 500
    }

    private fun useDwell(cursors: Map<Int, Cursor>, now: Long) {
        if (now < dwellBlockedUntil || stage == Shelf.ROUND || stage == Shelf.COUNTDOWN ||
            stage == Shelf.PARENT || stage == Shelf.PARENT_GATE) return
        val activeButton = buttons.firstOrNull { it.id == dwell.target }
        val hits = buildMap {
            for ((side, cursor) in cursors) {
                val button = activeButton?.takeIf { it.contains(cursor, margin = 9f) }
                    ?: buttons.firstOrNull { it.contains(cursor) }
                if (button != null) put(side, button.id)
            }
        }
        if (suppressArrivalHover) {
            dwell.requireExit(hits, now)
            suppressArrivalHover = false
        }
        dwell.update(hits, now, dwellMs)?.let { id ->
            action(id, now)
            dwellBlockedUntil = now + 500
        }
    }

    private fun tick(now: Long, stamp: Long, cursors: Map<Int, Cursor>, aspect: Float, links: Map<Int, Long>) {
        val delta = if (lastTick == 0L || suspended) 0L else (now - lastTick).coerceAtLeast(0)
        lastTick = now
        val match = pabitinMatch
        if (stage == Shelf.COUNTDOWN) {
            if (match != null) {
                val ready = cursors.keys.any { it / 2 == 0 } && cursors.keys.any { it / 2 == 1 }
                readyCountdown.update(delta, ready)
                if (readyCountdown.waiting) lastBeat = 0
                countdown = readyCountdown.remaining
                if (!ready) return
            } else countdown -= delta
            val beat = ((countdown + 999) / 1_000).toInt()
            if (beat != lastBeat && beat > 0) {
                lastBeat = beat
                sound(.8f)
            }
            if (countdown <= 0) {
                swipeHistory.clear()
                lastFrame = stamp
                sound(1.25f)
                transition(Shelf.ROUND, now)
            }
            return
        }
        if (stage != Shelf.ROUND) return
        if (match != null) {
            match.advance(delta)
            if (match.finished) {
                speak(tr("Well played!", "Ang galing!"))
                transition(Shelf.RESULTS, now)
            } else if (stamp != lastFrame) {
                lastFrame = stamp
                val hits = match.catch(cursors, aspect)
                if (hits.isNotEmpty()) {
                    matchHits = hits
                    matchHitAt = now
                    sound(if (hits.size == 2) 1.25f else 1f)
                }
            }
            return
        }
        val session = round ?: return
        session.advance(delta)
        if (session.finished) {
            record(game, session.score)
            if (family) familyScores += session.score
            speak(tr("Well played!", "Ang galing!"))
            transition(Shelf.RESULTS, now)
            return
        }
        if (cursors.isEmpty() && game != ArcadeGame.PALAYOK) swipeHistory.clear()
        if (stamp != lastFrame) {
            lastFrame = stamp
            for ((side, cursor) in cursors) {
                val origin = swipeHistory.origin(side, stamp, extended = false, linkedFrom = links[side])
                var event = session.attempt(cursor, origin, aspect, side)
                if (game == ArcadeGame.PALAYOK && event == RoundEvent.NONE) {
                    val earlier = swipeHistory.origin(side, stamp, extended = true)
                    if (earlier != origin) event = session.attempt(cursor, earlier, aspect, side)
                }
                if (event != RoundEvent.NONE) {
                    feedback = event
                    feedbackAt = now
                    sound(when (event) { RoundEvent.BONUS -> 1.35f; RoundEvent.MISS -> .68f; else -> 1f })
                    break
                }
            }
            swipeHistory.record(stamp, cursors)
        }
        if (game == ArcadeGame.ABAKADA && reportedAnswer != session.answer) {
            reportedAnswer = session.answer
            speak(tr("Find ${session.lesson.word(session.answer, false)}", "Hanapin ang ${session.lesson.word(session.answer, true)}"))
        }
    }

    private fun control(id: String, title: String, x: Float, y: Float, w: Float = 215f, h: Float = 48f) =
        ArcadeButton(id, title, RectF(x, y, x + w, y + h))

    private fun description(game: ArcadeGame) = when (game) {
        ArcadeGame.PABITIN -> tr("Reach for prizes", "Abutin ang premyo")
        ArcadeGame.PALAYOK -> tr("Swipe gently", "Marahang ihampas")
        ArcadeGame.ABAKADA -> tr("Pop the answer", "Putukin ang sagot")
        ArcadeGame.CLASSIC -> tr("Pop balloons", "Putukin ang lobo")
    }

    private fun detail(game: ArcadeGame) = when (game) {
        ArcadeGame.PABITIN -> tr("Catch gifts below the moving bamboo. Gold and combos earn bonus points.", "Kunin ang regalo sa gumagalaw na kawayan. May bonus ang ginto at sunod-sunod na huli.")
        ArcadeGame.PALAYOK -> tr("Break clay pots with a short, gentle swipe. Keep both feet on the floor.", "Basagin ang palayok sa maikling kilos ng kamay. Manatiling nakatapak.")
        ArcadeGame.ABAKADA -> tr("Match the picture or answer above. Pop the balloon with your hand.", "Itugma ang larawan o sagot sa itaas. Putukin ang lobo gamit ang kamay.")
        ArcadeGame.CLASSIC -> tr("Move a glove through the balloon to pop it.", "Idaan ang guwantes sa lobo para pumutok.")
    }

    fun draw(c: Canvas, width: Int, height: Int, cursors: Map<Int, Cursor>,
        visibleCursors: Map<Int, Cursor>, stamp: Long, now: Long, links: Map<Int, Long>) {
        if (width <= 0 || height <= 0) return
        tick(now, stamp, cursors, width.toFloat() / height, links)
        useDwell(visibleCursors, now)
        val state = c.save()
        c.scale(width / 1000f, height / 480f)
        val controls = mutableListOf<ArcadeButton>()
        if (stage != Shelf.ROUND && stage != Shelf.COUNTDOWN) art.backdrop(c)
        if (stage != Shelf.HOME) controls += control("home", tr("Home", "Bahay"), 20f, 35f, 110f, 40f)
        when (stage) {
            Shelf.HOME -> {
                art.text(c, "MotionPlay AI", 25f, 75f, 39f)
                art.text(c, tr("Filipino Games Edition", "Palarong Pilipino"), 25f, 105f, 22f, art.yellow)
                art.text(c, tr("Larong Pinoy", "Larong Pinoy"), 25f, 145f, 22f)
                art.text(c, tr("Learning Games", "Mga Larong Pang-edukasyon"), 509f, 145f, 20f)
                art.text(c, tr("Classic Arcade", "Klasikong Arcade"), 751f, 145f, 20f)
                for ((i, title) in ArcadeGame.entries.withIndex()) {
                    val item = control("game:${title.name}", title.title, 25f + i * 242f, 162f, 224f, 203f)
                    controls += item
                    art.card(c, item.bounds, title, description(title),
                        if (title == ArcadeGame.PABITIN) tr("1–2 players", "1–2 manlalaro")
                            else tr("1 player • ${difficulty.title}", "1 manlalaro • ${difficulty.filipino}"), progress(item, now))
                }
                controls += control("family", tr("Family Challenge", "Hamon ng Pamilya"), 25f, 390f, 180f)
                controls += control("scores", tr("High Scores", "Mga Rekord"), 215f, 390f, 165f)
                controls += control("settings", tr("Settings", "Mga Setting"), 390f, 390f, 165f)
                controls += control("help", tr("How to Play", "Paano Maglaro"), 565f, 390f, 175f)
                controls += control("parent", tr("Parent Zone", "Para sa Magulang"), 750f, 390f, 223f)
            }
            Shelf.DETAILS -> {
                art.text(c, game.title, 500f, 115f, 42f, center = true)
                art.icon(c, game, 500f, 175f, true, "A", 34f)
                art.text(c, detail(game), 500f, 249f, 20f, center = true)
                art.text(c, tr("Clear your play area. Use small, comfortable movements.", "Linisin ang lugar. Gumamit ng maliliit at komportableng kilos."), 500f, 286f, 21f, art.yellow, true)
                if (family) art.text(c, tr("Player ${familyScores.size + 1} of 2", "Manlalaro ${familyScores.size + 1} sa 2"), 500f, 324f, 23f, center = true)
                if (game == ArcadeGame.ABAKADA && difficulty != Difficulty.TODDLER) {
                    controls += control("lesson", lesson.name(filipino), 240f, 349f)
                }
                if (game == ArcadeGame.PABITIN && !family) {
                    for ((index, mode) in PabitinMode.entries.withIndex()) {
                        val title = when (mode) {
                            PabitinMode.SOLO -> tr("Solo", "Mag-isa")
                            PabitinMode.VS -> "VS"
                            PabitinMode.TEAM -> tr("Team", "Koponan")
                        }
                        controls += control("pabitin:${mode.name}",
                            if (pabitinMode == mode) "✓ $title" else title, 260f + 165f * index, 309f, 150f, 44f)
                    }
                    controls += control("begin", tr("Play", "Laro na"), 392f, 366f, 215f, 44f)
                } else controls += control("begin", tr("Play", "Laro na"), 530f, 349f)
            }
            Shelf.COUNTDOWN -> {
                art.fill(c, 310f, 130f, 380f, 220f, 25f, art.navy)
                art.text(c, game.title, 500f, 190f, 34f, center = true)
                if (pabitinMatch != null && readyCountdown.waiting) {
                    art.text(c, tr("One player on each side", "Isang manlalaro sa bawat panig"), 500f, 252f, 19f, center = true)
                    art.text(c, tr("Show a hand and both shoulders", "Ipakita ang kamay at dalawang balikat"), 500f, 284f, 18f, art.yellow, true)
                } else art.text(c, ((countdown + 999) / 1_000).coerceAtLeast(1).toString(), 500f, 303f, 95f, art.yellow, true)
            }
            Shelf.ROUND -> {
                val match = pabitinMatch
                if (match != null) drawMatch(c, match, now) else {
                val session = checkNotNull(round)
                art.fill(c, 340f, 36f, 320f, 43f, 13f, art.navy)
                art.text(c, "${tr("Score", "Puntos")} ${session.score}   ×${session.combo}   ${session.timeLeft}s", 500f, 65f, 24f, center = true)
                art.field(c, session)
                if (game == ArcadeGame.ABAKADA) {
                    art.fill(c, 318f, 91f, 364f, 68f, 14f, art.navy)
                    val value = session.answer
                    val text = if (session.difficulty == Difficulty.TODDLER) session.lesson.symbol(value)
                        else "${tr("Find", "Hanapin")}: ${session.lesson.word(value, filipino)}"
                    art.text(c, text, 500f, 137f, 31f, center = true)
                    if (session.lesson == Lesson.COLORS) {
                        art.fill(c, 620f, 107f, 29f, 29f, 9f, art.colors[value.toInt()])
                    }
                }
                if (now - feedbackAt < 650) {
                    if (feedback == RoundEvent.MISS) {
                        art.fill(c, 360f, 360f, 280f, 40f, 12f, art.navy)
                        art.text(c, tr("Try another one", "Subukan ang iba"), 500f, 388f, 22f, center = true)
                    } else session.lastHit?.let { art.burst(c, it, now - feedbackAt, performance.effects) }
                }
            }
            }
            Shelf.RESULTS -> {
                val match = pabitinMatch
                if (match != null) {
                    art.text(c, "${game.title} • ${match.mode.name}", 500f, 132f, 42f, center = true)
                    val result = if (match.mode == PabitinMode.TEAM) {
                        tr("Team score ${match.teamScore}", "Puntos ng koponan ${match.teamScore}")
                    } else when {
                        match.winner > 0 -> tr("Blue wins!", "Panalo ang asul!")
                        match.winner < 0 -> tr("Coral wins!", "Panalo ang pula!")
                        else -> tr("Tie!", "Tabla!")
                    }
                    art.text(c, result, 500f, 210f, 41f, art.yellow, true)
                    art.text(c, tr("Blue", "Asul") + " ${match.lanes[0].score}", 325f, 272f, 28f, art.blue, true)
                    art.text(c, tr("Coral", "Pula") + " ${match.lanes[1].score}", 675f, 272f, 28f, art.red, true)
                    if (match.mode == PabitinMode.TEAM) {
                        art.text(c, tr("Together bonus", "Bonus sa sabay na huli") + " +${match.teamBonus}", 500f, 311f, 22f, center = true)
                    }
                    controls += control("begin", tr("Replay", "Ulit"), 392f, 348f)
                } else {
                val session = checkNotNull(round)
                art.text(c, game.title, 500f, 132f, 42f, center = true)
                art.text(c, "${tr("Score", "Puntos")} ${session.score} • ${tr("Best", "Rekord")} ${best(game)}",
                    500f, 218f, 39f, art.yellow, true)
                if (family) {
                    art.text(c, familyScores.mapIndexed { i, value -> "${tr("Player", "Manlalaro")} ${i + 1}  $value" }.joinToString("     "),
                        500f, 267f, 24f, center = true)
                }
                if (!family || familyScores.size < 2) controls += control("begin",
                    if (family) tr("Next player", "Susunod na manlalaro") else tr("Replay", "Ulit"), 235f, 335f)
                controls += control("share", tr("Share scorecard", "Ibahagi ang puntos"), 550f, 335f)
            }
            }
            Shelf.FAMILY -> {
                art.text(c, tr("Family Challenge", "Hamon ng Pamilya"), 500f, 130f, 41f, center = true)
                art.text(c, "${tr("This week", "Ngayong linggo")} • ${weeklyGame.title}", 500f, 201f, 29f, art.yellow, true)
                art.text(c, tr("Two players take turns, one round each.", "Salitan ang dalawang manlalaro, tig-isang round."), 500f, 255f, 24f, center = true)
                controls += control("familyStart", tr("Start challenge", "Simulan ang hamon"), 390f, 314f, 220f)
            }
            Shelf.SCORES -> {
                art.text(c, tr("Local High Scores", "Mga Lokal na Rekord"), 500f, 117f, 39f, center = true)
                for ((index, entry) in ArcadeGame.entries.withIndex()) {
                    val y = 175f + index * 62f
                    art.fill(c, 190f, y, 620f, 48f, 13f, 0xff324560.toInt())
                    art.text(c, entry.title, 220f, y + 32, 24f)
                    art.text(c, best(entry).toString(), 750f, y + 32, 24f, art.yellow)
                }
            }
            Shelf.SETTINGS -> {
                art.text(c, tr("Settings", "Mga Setting"), 500f, 112f, 39f, center = true)
                controls += control("language", tr("Language: English", "Wika: Filipino"), 105f, 154f, 360f)
                controls += control("difficulty", "${tr("Difficulty", "Antas")}: ${tr(difficulty.title, difficulty.filipino)}", 105f, 218f, 360f)
                controls += control("performance", "${tr("Performance", "Bilis")}: ${performance.name.replace('_', ' ')}", 105f, 282f, 360f)
                controls += control("dwell", "${tr("Hover", "Tagal ng turo")}: ${dwellMs}ms", 105f, 346f, 360f)
                controls += control("effects", "${tr("Sound", "Tunog")}: $effectsVolume/3", 535f, 154f, 360f)
                controls += control("music", "${tr("Music", "Musika")}: $musicVolume/3", 535f, 218f, 360f)
                controls += control("voice", "${tr("Voice", "Boses")}: ${if (voice) tr("On", "Bukas") else tr("Off", "Patay")}", 535f, 282f, 360f)
                controls += control("hud", "${tr("Diagnostics", "Sukat ng bilis")}: ${if (diagnostics) tr("On", "Bukas") else tr("Off", "Patay")}", 535f, 346f, 360f)
            }
            Shelf.HELP -> {
                art.text(c, tr("How to Play", "Paano Maglaro"), 500f, 128f, 41f, center = true)
                art.text(c, tr("Point a glove at a button until its bar fills, or tap the screen.", "Itapat ang guwantes sa pindutan hanggang mapuno ang bar, o i-tap ang screen."), 70f, 204f, 23f)
                art.text(c, tr("Keep both shoulders visible and leave space around your hands.", "Ipakita ang dalawang balikat at mag-iwan ng espasyo para sa kamay."), 70f, 255f, 23f)
                art.text(c, tr("Use your phone’s supported screen mirroring to play on a TV.", "Gamitin ang screen mirroring ng telepono para maglaro sa TV."), 70f, 306f, 23f)
                art.text(c, tr("Voice uses installed offline speech. All cues are also on screen.", "Gamit ng boses ang offline speech ng telepono. May gabay din sa screen."), 70f, 357f, 23f)
            }
            Shelf.PARENT_GATE -> {
                art.text(c, tr("Parent Zone", "Para sa Magulang"), 500f, 133f, 40f, center = true)
                art.text(c, tr("Ask an adult to tap the answer to 7 + 5.", "Magpatulong sa matanda na i-tap ang sagot sa 7 + 5."), 500f, 238f, 26f, center = true)
                for ((i, answer) in listOf(10, 12, 14).withIndex()) {
                    controls += control("gate$answer", answer.toString(), 245f + i * 178, 291f, 154f)
                }
            }
            Shelf.PARENT -> {
                art.text(c, tr("Parent Zone", "Para sa Magulang"), 500f, 114f, 39f, center = true)
                art.text(c, "MotionPlay AI • Filipino Games Edition • 2.0 Alpha", 500f, 167f, 23f, center = true)
                art.text(c, tr("Camera frames stay on this device. No accounts, ads, uploads, or purchases.", "Sa teleponong ito lang ang camera. Walang account, ad, upload o bayad."), 500f, 222f, 21f, center = true)
                art.text(c, tr("Scores and settings are saved locally. Shared reports contain no footage.", "Sa telepono lang ang puntos at setting. Walang video sa ibinahaging ulat."), 500f, 265f, 21f, center = true)
                if (benchmarkStarted == 0L) controls += control("benchmark", tr("30 s benchmark", "30 s na pagsusukat"), 210f, 318f, 250f)
                else art.text(c, "${tr("Sampling", "Sinusukat")} ${(now - benchmarkStarted) / 1_000}s", 210f, 350f, 24f)
                if (report.isNotEmpty()) controls += control("report", tr("Export report", "Ibahagi ang ulat"), 540f, 318f, 250f)
            }
        }
        buttons = controls
        for (button in controls) if (!button.id.startsWith("game:")) art.button(c, button, progress(button, now))
        c.restoreToCount(state)
    }

    private fun drawMatch(c: Canvas, match: PabitinMatch, now: Long) {
        art.fill(c, 497f, 84f, 6f, 319f, 3f, art.cream)
        match.lanes.forEachIndexed { lane, round -> art.field(c, round, lane) }
        for ((_, at) in matchHits) art.burst(c, at, now - matchHitAt, performance.effects)
        val left = match.lanes[0].score
        val right = match.lanes[1].score
        art.fill(c, 157f, 36f, 180f, 44f, 12f, art.blue)
        art.fill(c, 663f, 36f, 180f, 44f, 12f, art.red)
        art.text(c, "${tr("Blue", "Asul")} $left", 247f, 65f, 23f, center = true)
        art.text(c, "${tr("Coral", "Pula")} $right", 753f, 65f, 23f, center = true)
        art.fill(c, 352f, 36f, 296f, 44f, 12f, art.navy)
        val score = if (match.mode == PabitinMode.TEAM) "${tr("Team", "Koponan")} ${match.teamScore}" else "VS"
        art.text(c, "$score   ${match.timeLeft}s", 500f, 65f, 23f, center = true)
    }

    private fun progress(button: ArcadeButton, now: Long) =
        dwell.progress(button.id, now, dwellMs)
}
