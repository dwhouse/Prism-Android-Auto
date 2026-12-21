package com.prism.music.playback

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.text.Layout
import android.text.SpannableString
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.text.style.ForegroundColorSpan
import android.view.Surface
import androidx.car.app.AppManager
import androidx.car.app.CarAppService
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.SurfaceCallback
import androidx.car.app.SurfaceContainer
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.CarIcon
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.car.app.validation.HostValidator
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.prism.music.AppContainer
import com.prism.music.PrismApp
import com.prism.music.R
import com.prism.music.data.lyrics.LyricLine
import com.prism.music.data.lyrics.Lyrics
import com.prism.music.data.lyrics.LyricsTranslator
import com.prism.music.data.model.Song
import com.prism.music.data.prefs.FontChoice
import com.prism.music.ui.player.defaultTranslateTarget
import com.prism.music.ui.theme.AppFonts
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs

/**
 * Android Auto main-slot lyrics viewer (sideload).
 *
 * Uses Android for Cars App Library's [NavigationTemplate] + [SurfaceCallback] so Prism can render
 * large, multi-line, flicker-free synced lyrics (previous / current with karaoke word highlight /
 * optional translation / next lines) directly onto Android Auto's large main pane for passengers.
 */
class CarLyricsAppService : CarAppService() {
    override fun createHostValidator(): HostValidator = HostValidator.ALLOW_ALL_HOSTS_VALIDATOR

    override fun onCreateSession(): Session = object : Session() {
        override fun onCreateScreen(intent: Intent): Screen = CarLyricsScreen(carContext)
    }
}

private enum class CarLyricsScale(val factor: Float, val badgeKo: String, val badgeEn: String) {
    NORMAL(0.85f, "보통", "M"),
    LARGE(1.05f, "크게", "L"),
    XL(1.28f, "초대형", "XL");

    fun next(): CarLyricsScale = entries[(ordinal + 1) % entries.size]
    fun badge(): String = if (Locale.getDefault().language == "ko") badgeKo else badgeEn
}

private class CarLyricsScreen(carContext: CarContext) : Screen(carContext), DefaultLifecycleObserver {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val container: AppContainer? =
        runCatching { (carContext.applicationContext as? PrismApp)?.container }.getOrNull()

    private val surfaceLock = Any()
    private var surface: Surface? = null
    private var surfaceWidth = 0
    private var surfaceHeight = 0
    private var visibleArea = Rect()
    private var stableArea = Rect()

    @Volatile private var song: Song? = null
    @Volatile private var isPlaying = false
    @Volatile private var lyrics: Lyrics? = null
    @Volatile private var loadingLyrics = false
    @Volatile private var translation: LyricsTranslator.Translation? = null
    @Volatile private var background: Bitmap? = null
    @Volatile private var fontScale = CarLyricsScale.LARGE

    private var lastDrawnIdx = -2
    private var slideOffset = 0f
    private var loadJob: Job? = null
    private var renderJob: Job? = null

    private val surfaceCallback = object : SurfaceCallback {
        override fun onSurfaceAvailable(surfaceContainer: SurfaceContainer) {
            synchronized(surfaceLock) {
                surface = surfaceContainer.surface
                surfaceWidth = surfaceContainer.width
                surfaceHeight = surfaceContainer.height
            }
            startRenderLoop()
        }

        override fun onVisibleAreaChanged(visibleArea: Rect) {
            synchronized(surfaceLock) {
                this@CarLyricsScreen.visibleArea = Rect(visibleArea)
            }
        }

        override fun onStableAreaChanged(stableArea: Rect) {
            synchronized(surfaceLock) {
                this@CarLyricsScreen.stableArea = Rect(stableArea)
            }
        }

        override fun onSurfaceDestroyed(surfaceContainer: SurfaceContainer) {
            synchronized(surfaceLock) {
                surface = null
                surfaceWidth = 0
                surfaceHeight = 0
            }
            renderJob?.cancel()
            renderJob = null
        }
    }

    init {
        lifecycle.addObserver(this)
    }

    override fun onCreate(owner: LifecycleOwner) {
        carContext.getCarService(AppManager::class.java).setSurfaceCallback(surfaceCallback)
        val c = container ?: return
        scope.launch {
            c.player.currentSong.collectLatest { current ->
                if (current?.id != song?.id) {
                    song = current
                    lyrics = null
                    translation = null
                    background = null
                    lastDrawnIdx = -2
                    slideOffset = 0f
                    loadForSong(c, current)
                }
            }
        }
        scope.launch {
            c.player.isPlaying.collectLatest { playing ->
                if (isPlaying != playing) {
                    isPlaying = playing
                    invalidate()
                }
            }
        }
    }

    override fun onDestroy(owner: LifecycleOwner) {
        runCatching { carContext.getCarService(AppManager::class.java).setSurfaceCallback(null) }
        renderJob?.cancel()
        loadJob?.cancel()
        scope.cancel()
    }

    override fun onGetTemplate(): Template {
        val prevIcon = CarIcon.Builder(IconCompat.createWithResource(carContext, R.drawable.ic_car_prev)).build()
        val playPauseRes = if (isPlaying) R.drawable.ic_car_pause else R.drawable.ic_car_play
        val playPauseIcon = CarIcon.Builder(IconCompat.createWithResource(carContext, playPauseRes)).build()
        val nextIcon = CarIcon.Builder(IconCompat.createWithResource(carContext, R.drawable.ic_car_next)).build()
        val sizeIcon = CarIcon.Builder(IconCompat.createWithResource(carContext, R.drawable.ic_car_text_size)).build()

        val actionStrip = ActionStrip.Builder()
            .addAction(
                Action.Builder()
                    .setIcon(prevIcon)
                    .setOnClickListener { container?.player?.previous() }
                    .build()
            )
            .addAction(
                Action.Builder()
                    .setIcon(playPauseIcon)
                    .setOnClickListener { container?.player?.togglePlay() }
                    .build()
            )
            .addAction(
                Action.Builder()
                    .setIcon(nextIcon)
                    .setOnClickListener { container?.player?.next() }
                    .build()
            )
            .addAction(
                Action.Builder()
                    .setIcon(sizeIcon)
                    .setOnClickListener {
                        fontScale = fontScale.next()
                        invalidate()
                    }
                    .build()
            )
            .build()

        return NavigationTemplate.Builder()
            .setActionStrip(actionStrip)
            .build()
    }

    private fun loadForSong(c: AppContainer, target: Song?) {
        loadJob?.cancel()
        if (target == null) {
            loadingLyrics = false
            return
        }
        loadingLyrics = true
        loadJob = scope.launch {
            val id = target.id
            launch {
                val bg = withContext(Dispatchers.IO) { runCatching { CarLyricsCard.background(carContext, target.thumbnail) }.getOrNull() }
                if (song?.id == id) background = bg
            }
            val first = withContext(Dispatchers.IO) { runCatching { c.lyrics.auto(target) }.getOrNull() }
            if (song?.id != id) return@launch
            lyrics = first?.takeIf { it.synced }
            loadingLyrics = false
            translateIfNeeded(c, id, lyrics)

            // Prefer word-synced lyrics for smooth karaoke highlighting if the first source is line-only.
            if (first?.wordSynced != true) {
                val better = withContext(Dispatchers.IO) { runCatching { c.lyrics.download(target) }.getOrNull() }
                if (song?.id == id && better != null && better.synced && (better.wordSynced || lyrics == null)) {
                    lyrics = better
                    translateIfNeeded(c, id, lyrics)
                }
            }
        }
    }

    private fun translateIfNeeded(c: AppContainer, id: String, l: Lyrics?) {
        val settings = c.settings.current
        if (!settings.lyrics.translate || l == null) {
            translation = null
            return
        }
        val to = settings.lyrics.translateTo.ifBlank { defaultTranslateTarget() }
        scope.launch {
            val texts = l.lines.map { line ->
                if (line.isGap || (line.text.startsWith("[") && line.text.endsWith("]"))) "" else line.text
            }
            val result = withContext(Dispatchers.IO) { runCatching { c.translator.translate(texts, to) }.getOrNull() }
            if (song?.id == id && lyrics === l) {
                translation = result?.takeUnless { it.sameLanguage }
            }
        }
    }

    private fun startRenderLoop() {
        if (renderJob?.isActive == true) return
        renderJob = scope.launch(Dispatchers.Default) {
            while (isActive) {
                drawFrame()
                delay(if (isPlaying && lyrics != null) 33L else 220L)
            }
        }
    }

    private fun drawFrame() {
        val s: Surface
        val w: Int
        val h: Int
        val safe: Rect
        synchronized(surfaceLock) {
            val cur = surface ?: return
            if (!cur.isValid || surfaceWidth <= 0 || surfaceHeight <= 0) return
            s = cur
            w = surfaceWidth
            h = surfaceHeight
            safe = when {
                !stableArea.isEmpty -> Rect(stableArea)
                !visibleArea.isEmpty -> Rect(visibleArea)
                else -> Rect(0, 0, w, h)
            }
        }

        val canvas = try {
            s.lockHardwareCanvas()
        } catch (_: Throwable) {
            try {
                s.lockCanvas(null)
            } catch (_: Throwable) {
                return
            }
        } ?: return

        try {
            renderScene(canvas, w, h, safe)
        } finally {
            runCatching { s.unlockCanvasAndPost(canvas) }
        }
    }

    private var fontCacheKey: Triple<String, FontChoice, Long>? = null
    private var boldTypeface: Typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    private var mediumTypeface: Typeface = Typeface.DEFAULT

    private fun refreshTypefaces() {
        val s = container?.settings?.current ?: return
        val key = Triple(s.lyrics.font, s.fontChoice, s.fontStamp)
        if (key == fontCacheKey) return
        fontCacheKey = key
        val base = resolveBaseTypeface(s.lyrics.font, s.fontChoice)
        boldTypeface = weightedTypeface(base, 700, Typeface.BOLD)
        mediumTypeface = weightedTypeface(base, 500, Typeface.NORMAL)
    }

    private fun weightedTypeface(base: Typeface, weight: Int, fallbackStyle: Int): Typeface =
        if (Build.VERSION.SDK_INT >= 28) Typeface.create(base, weight, false)
        else Typeface.create(base, fallbackStyle)

    private fun resolveBaseTypeface(lyricsFont: String, appFont: FontChoice): Typeface {
        // 1. Custom font imported for lyrics, or built-in lyrics font choice
        if (lyricsFont == FontChoice.CUSTOM.name) {
            AppFonts.customFile(AppFonts.FontSlot.LYRICS)?.let { f ->
                runCatching { Typeface.createFromFile(f) }.getOrNull()?.let { return it }
            }
        } else if (lyricsFont.isNotBlank()) {
            FontChoice.entries.firstOrNull { it.name == lyricsFont }?.let { choice ->
                fontResource(choice)?.let { res ->
                    runCatching { ResourcesCompat.getFont(carContext, res) }.getOrNull()?.let { return it }
                }
            }
        }
        // 2. Fallback to app-level custom font (if user imported a phone font for Prism)
        if (appFont == FontChoice.CUSTOM) {
            AppFonts.customFile(AppFonts.FontSlot.APP)?.let { f ->
                runCatching { Typeface.createFromFile(f) }.getOrNull()?.let { return it }
            }
        }
        // 3. Default to the phone's system typeface (preserves Samsung/system Korean fonts cleanly)
        return Typeface.DEFAULT
    }

    private fun fontResource(choice: FontChoice): Int? = when (choice) {
        FontChoice.PRISM -> R.font.outfit
        FontChoice.CLEAN -> R.font.manrope
        FontChoice.GEOMETRIC -> R.font.plus_jakarta_sans
        FontChoice.AIRY -> R.font.urbanist
        FontChoice.ROUNDED -> R.font.nunito
        FontChoice.SERIF -> R.font.fraunces
        FontChoice.MONO -> R.font.geist_mono
        FontChoice.LEGIBLE -> R.font.atkinson_hyperlegible_next
        FontChoice.DYSLEXIC -> R.font.opendyslexic_regular
        FontChoice.SYSTEM, FontChoice.CUSTOM -> null
    }

    private fun makeLayout(
        text: CharSequence,
        paint: TextPaint,
        width: Int,
        maxLines: Int,
        align: Layout.Alignment = Layout.Alignment.ALIGN_CENTER,
    ): StaticLayout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(1))
        .setAlignment(align)
        .setLineSpacing(0f, 1.08f)
        .setMaxLines(maxLines)
        .setEllipsize(TextUtils.TruncateAt.END)
        .build()

    private fun renderScene(canvas: Canvas, w: Int, h: Int, safe: Rect) {
        refreshTypefaces()

        // 1. Background: center-cropped blurred cover + dark scrim for crisp contrast
        val bg = background
        if (bg != null) {
            val scale = maxOf(w.toFloat() / bg.width, h.toFloat() / bg.height)
            val dw = bg.width * scale
            val dh = bg.height * scale
            val left = (w - dw) / 2f
            val top = (h - dh) / 2f
            canvas.drawBitmap(bg, null, RectF(left, top, left + dw, top + dh), null)
        } else {
            val bgPaint = Paint().apply {
                shader = LinearGradient(
                    0f, 0f, w.toFloat(), h.toFloat(),
                    0xFF1F1642.toInt(), 0xFF0A0C12.toInt(),
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)
        }
        canvas.drawColor(Color.argb(145, 8, 10, 16))
        val scrimPaint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, 0f, h.toFloat(),
                Color.argb(95, 0, 0, 0),
                Color.argb(155, 0, 0, 0),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), scrimPaint)

        // Safe content rectangle with comfortable horizontal/vertical padding
        val padX = (safe.width() * 0.055f).coerceIn(24f, 72f)
        val padY = (safe.height() * 0.045f).coerceIn(14f, 36f)
        val contentLeft = safe.left + padX
        val contentRight = safe.right - padX
        val contentWidth = (contentRight - contentLeft).toInt().coerceAtLeast(100)
        val contentTop = safe.top + padY
        val progressBarHeight = 4f
        val contentBottom = safe.bottom - padY - progressBarHeight - 10f
        val contentHeight = (contentBottom - contentTop).coerceAtLeast(100f)

        val currentSong = song
        val ko = Locale.getDefault().language == "ko"

        // 2. Top header: left-aligned song title · artist + font scale badge (avoids top-right ActionStrip)
        val headerSize = (contentHeight * 0.055f).coerceIn(18f, 30f)
        val headerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = mediumTypeface
            textSize = headerSize
            color = Color.argb(205, 255, 255, 255)
            setShadowLayer(4f, 0f, 2f, Color.argb(140, 0, 0, 0))
        }
        val headerText = if (currentSong != null) {
            val stateDot = if (isPlaying) "♪ " else "❚❚ "
            "$stateDot${currentSong.title}  ·  ${currentSong.artistText}  [${fontScale.badge()}]"
        } else {
            if (ko) "Prism 가사" else "Prism Lyrics"
        }
        val headerLayout = makeLayout(headerText, headerPaint, contentWidth, 1, Layout.Alignment.ALIGN_NORMAL)
        canvas.save()
        canvas.translate(contentLeft, contentTop)
        headerLayout.draw(canvas)
        canvas.restore()

        // Subtle song progress bar at the bottom of the safe area
        val durMs = (container?.player?.duration?.takeIf { it > 0L }) ?: ((currentSong?.durationSec ?: 0) * 1000L)
        if (durMs > 0L) {
            val pos = (container?.player?.lyricPosition ?: 0L).coerceIn(0L, durMs)
            val fraction = (pos.toFloat() / durMs.toFloat()).coerceIn(0f, 1f)
            val barTop = safe.bottom - padY - progressBarHeight
            val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(55, 255, 255, 255) }
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(210, 255, 255, 255) }
            val r = progressBarHeight / 2f
            canvas.drawRoundRect(contentLeft, barTop, contentRight, barTop + progressBarHeight, r, r, trackPaint)
            canvas.drawRoundRect(contentLeft, barTop, contentLeft + contentWidth * fraction, barTop + progressBarHeight, r, r, fillPaint)
        }

        val lyricsTop = contentTop + headerLayout.height + (contentHeight * 0.04f).coerceIn(12f, 28f)
        val lyricsHeight = (contentBottom - lyricsTop).coerceAtLeast(80f)

        // 3. Empty / loading / no-lyrics state
        val l = lyrics
        if (currentSong == null) {
            drawCenteredMessage(
                canvas, contentLeft, lyricsTop, contentWidth, lyricsHeight,
                if (ko) "Prism에서 음악을 재생하면\n여기에 큰 가사가 표시됩니다" else "Play a song in Prism\nto see lyrics here",
            )
            return
        }
        if (l == null || l.lines.isEmpty()) {
            val msg = when {
                loadingLyrics -> if (ko) "가사를 불러오는 중…" else "Loading lyrics…"
                else -> "${currentSong.title}\n${currentSong.artistText}"
            }
            drawCenteredMessage(canvas, contentLeft, lyricsTop, contentWidth, lyricsHeight, msg)
            return
        }

        // 4. Find current line and surrounding lines
        val pos = container?.player?.lyricPosition ?: 0L
        val lines = l.lines
        val rawIdx = CarLyricsCard.lineAt(lines, pos)
        val idx = when {
            rawIdx in lines.indices && !lines[rawIdx].isGap && lines[rawIdx].text.isNotBlank() -> rawIdx
            else -> {
                // Before the first line or during an instrumental break: preview upcoming line.
                val upcoming = lines.indexOfFirst { !it.isGap && it.text.isNotBlank() && it.timeMs >= pos }
                if (upcoming >= 0) upcoming else lines.indexOfLast { !it.isGap && it.text.isNotBlank() }
            }
        }
        if (idx !in lines.indices) {
            drawCenteredMessage(canvas, contentLeft, lyricsTop, contentWidth, lyricsHeight, "${currentSong.title}\n${currentSong.artistText}")
            return
        }

        val currentLine = lines[idx]
        val isUpcomingPreview = rawIdx < 0 || rawIdx != idx

        // Smooth slide-up offset when moving to a new line
        if (lastDrawnIdx != idx) {
            if (lastDrawnIdx >= 0 && idx > lastDrawnIdx) {
                slideOffset = (lyricsHeight * 0.14f).coerceIn(24f, 72f)
            } else {
                slideOffset = 0f
            }
            lastDrawnIdx = idx
        } else if (abs(slideOffset) > 0.5f) {
            slideOffset *= 0.72f
        } else {
            slideOffset = 0f
        }

        val prevLine = lines.take(idx).lastOrNull { !it.isGap && it.text.isNotBlank() }?.text
        val nextLines = lines.drop(idx + 1).filter { !it.isGap && it.text.isNotBlank() }.take(2).map { it.text }
        val translatedText = translation?.translations?.getOrNull(idx)?.trim()
            ?.takeIf { it.isNotEmpty() && !it.equals(currentLine.text.trim(), ignoreCase = true) }

        // 5. Build text layouts scaled to screen height and user font scale
        val targetMainSize = (lyricsHeight * 0.145f * fontScale.factor).coerceIn(30f, 96f)
        val mainPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = boldTypeface
            color = if (isUpcomingPreview) Color.argb(190, 255, 255, 255) else Color.WHITE
            setShadowLayer(8f, 0f, 3f, Color.argb(170, 0, 0, 0))
        }

        val mainText: CharSequence = if (!isUpcomingPreview && currentLine.isWordSynced && currentLine.words.isNotEmpty()) {
            val sungCount = currentLine.words.count { it.startMs <= pos }
            val full = currentLine.words.joinToString("") { it.text }.trimEnd()
            val sungLen = currentLine.words.take(sungCount).joinToString("") { it.text }.length.coerceAtMost(full.length)
            SpannableString(full).apply {
                setSpan(ForegroundColorSpan(Color.WHITE), 0, sungLen, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                setSpan(ForegroundColorSpan(Color.argb(125, 255, 255, 255)), sungLen, full.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        } else {
            currentLine.text
        }

        val maxMainHeight = lyricsHeight * (if (translatedText != null) 0.42f else 0.48f)
        var mainSize = targetMainSize
        var mainLayout: StaticLayout
        while (true) {
            mainPaint.textSize = mainSize
            mainLayout = makeLayout(mainText, mainPaint, contentWidth, 3)
            if ((mainLayout.lineCount <= 2 || mainLayout.height <= maxMainHeight) || mainSize <= 28f) break
            mainSize -= 3f
        }

        val prevPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = mediumTypeface
            textSize = (mainSize * 0.56f).coerceIn(18f, 44f)
            color = Color.argb(105, 255, 255, 255)
        }
        val prevLayout = prevLine?.let { makeLayout(it, prevPaint, contentWidth, 2) }

        val transPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = mediumTypeface
            textSize = (mainSize * 0.62f).coerceIn(20f, 48f)
            color = Color.argb(225, 195, 225, 255)
            setShadowLayer(4f, 0f, 2f, Color.argb(140, 0, 0, 0))
        }
        val transLayout = translatedText?.let { makeLayout(it, transPaint, contentWidth, 2) }

        val next1Paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = boldTypeface
            textSize = (mainSize * 0.64f).coerceIn(20f, 52f)
            color = Color.argb(185, 255, 255, 255)
            setShadowLayer(4f, 0f, 2f, Color.argb(120, 0, 0, 0))
        }
        val next1Layout = nextLines.getOrNull(0)?.let { makeLayout(it, next1Paint, contentWidth, 2) }

        val next2Paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = mediumTypeface
            textSize = (mainSize * 0.54f).coerceIn(18f, 42f)
            color = Color.argb(110, 255, 255, 255)
        }
        val next2Layout = nextLines.getOrNull(1)?.let { makeLayout(it, next2Paint, contentWidth, 1) }

        // 6. Vertical composition centered around the current line
        val gap = (lyricsHeight * 0.045f).coerceIn(12f, 34f)
        val transGap = (gap * 0.5f).coerceAtLeast(8f)

        val coreHeight = mainLayout.height +
            (transLayout?.let { transGap + it.height } ?: 0f) +
            (next1Layout?.let { gap + it.height } ?: 0f)
        val includePrev = prevLayout != null && (coreHeight + prevLayout.height + gap <= lyricsHeight)
        val includeNext2 = next2Layout != null && (coreHeight + (if (includePrev) prevLayout!!.height + gap else 0f) + next2Layout.height + gap <= lyricsHeight)

        val totalHeight = coreHeight +
            (if (includePrev) prevLayout!!.height + gap else 0f) +
            (if (includeNext2) next2Layout!!.height + gap else 0f)

        var y = lyricsTop + ((lyricsHeight - totalHeight) / 2f).coerceAtLeast(0f) + slideOffset

        canvas.save()
        canvas.clipRect(contentLeft, lyricsTop, contentRight, contentBottom)
        fun drawBlock(l: StaticLayout, afterGap: Float = gap) {
            canvas.save()
            canvas.translate(contentLeft, y)
            l.draw(canvas)
            canvas.restore()
            y += l.height + afterGap
        }

        if (includePrev) drawBlock(prevLayout!!)
        drawBlock(mainLayout, if (transLayout != null) transGap else gap)
        transLayout?.let { drawBlock(it) }
        next1Layout?.let { drawBlock(it) }
        if (includeNext2) drawBlock(next2Layout!!)
        canvas.restore()
    }

    private fun drawCenteredMessage(
        canvas: Canvas,
        left: Float,
        top: Float,
        width: Int,
        height: Float,
        message: String,
    ) {
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = boldTypeface
            textSize = (height * 0.10f).coerceIn(24f, 54f)
            color = Color.argb(215, 255, 255, 255)
            setShadowLayer(6f, 0f, 2f, Color.argb(140, 0, 0, 0))
        }
        val layout = makeLayout(message, paint, width, 4)
        val y = top + ((height - layout.height) / 2f).coerceAtLeast(0f)
        canvas.save()
        canvas.translate(left, y)
        layout.draw(canvas)
        canvas.restore()
    }
}
