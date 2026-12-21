package com.prism.music.data.prefs

import com.prism.music.R
import com.prism.music.tr
import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private val Context.dataStore by preferencesDataStore("prism_settings")

enum class ThemeMode(val label: String) { SYSTEM(tr(R.string.system)), LIGHT(tr(R.string.light)), DARK(tr(R.string.dark)) }
enum class ColorSource(val label: String) { ARTWORK(tr(R.string.widget_now_playing)), DYNAMIC(tr(R.string.wallpaper)), CUSTOM(tr(R.string.custom)) }
// CLEAR: see-through glass. Its own word (1.8.0): the shared "clear" is the verb ("Clear history"), and translations
// read it as "erase" (消去, Hapus…).
enum class GlassKind(val label: String) { REGULAR(tr(R.string.regular)), CLEAR(tr(R.string.glass_clear)) }
/** Appearance → Color → Spectrum: the split light through the app, or white light (neutral greys and ink, no accent). */
enum class LightStyle(val label: String) { SPECTRUM(tr(R.string.spectrum)), WHITE(tr(R.string.white_light)) }
/** Appearance → Color → Background (1.7.2): how much color the page itself carries. */
enum class SurfaceTint(val label: String) {
    /** As Prism always did: a hint of the accent in Spectrum, neutral in White light. */
    AUTO(tr(R.string.automatic_2)), NEUTRAL(tr(R.string.neutral)), ACCENT(tr(R.string.accent)), CUSTOM(tr(R.string.your_color))
}
/** Appearance → Color → Contrast (1.7.2): how firm secondary text, lines and the accent are. */
enum class ContrastLevel(val label: String, val minRatio: Float) { STANDARD(tr(R.string.standard), 4.5f), MEDIUM(tr(R.string.medium), 6f), HIGH(tr(R.string.high), 7.5f) }
/** Which of the cover's colors "Now playing" takes. */
enum class ArtworkSwatch(val label: String) { VIBRANT(tr(R.string.vibrant)), MUTED(tr(R.string.muted)), DOMINANT(tr(R.string.main_color)) }
/** How the "Now playing" color moves between songs. */
enum class ArtworkChange(val label: String, val ms: Int) { INSTANT(tr(R.string.at_once), 0), FADE(tr(R.string.fade), 900), SLOW(tr(R.string.slow_fade), 2400), ALBUM(tr(R.string.new_albums_only), 900) }
// AudioQuality is in :core (core/.../prefs/CoreSettings.kt), in this same package.
/** How lyrics show on Android Auto's player. */
enum class CarLyricsStyle(val label: String, val detail: String) {
    KARAOKE(tr(R.string.karaoke_2), tr(R.string.the_line_on_the_cover_art)),
    LINES(tr(R.string.line_by_line), tr(R.string.the_current_and_next_line_on)),
    TEXT(tr(R.string.title_only), tr(R.string.the_current_line_in_place_of)),
}

// LyricsSource is in :core (core/.../prefs/CoreSettings.kt), in this same package.

/** Tiles in Home's greeting section. */
enum class HomeShortcut(val label: String) {
    LIKED(tr(R.string.liked_songs)), DOWNLOADS(tr(R.string.downloads)), REPLAY(tr(R.string.replay_2)), LIBRARY(tr(R.string.library)),
    MOODS(tr(R.string.moods_genres)), SEARCH(tr(R.string.search)), EQUALIZER(tr(R.string.equalizer)), TOGETHER(tr(R.string.listen_together)),
}

/** A playlist pinned to Home's greeting tiles. */
@Serializable
data class PinnedPlaylist(val id: String, val title: String, val thumbnail: String? = null)

/** Where Autoplay finds what to play next. */
enum class AutoplaySource(val label: String) { MIXED(tr(R.string.both)), YOURS(tr(R.string.your_music)), YOUTUBE(tr(R.string.prism_music)) }

/** #461 (1.8.8.5): how much of your own music [AutoplaySource.MIXED] mixes in: about two in five (as before), or one in five. */
enum class OwnInMix(val label: String) { SOME(tr(R.string.own_in_mix_some)), LITTLE(tr(R.string.own_in_mix_little)) }

/** DIAL (Reddit, 1.7.9.1): pages of 3 × 3 square tiles, as YouTube Music's Speed dial, for any section's items. */
enum class SectionStyle(val label: String) { CAROUSEL(tr(R.string.carousel)), GRID(tr(R.string.grid)), LIST(tr(R.string.list)), HERO(tr(R.string.spotlight)), DIAL(tr(R.string.grid_3x3)) }

// ---------------------------------------------------------------- Look & layout

/**
 * The app's typeface. [PRISM] is Outfit, bundled with Prism (res/font, a variable font: every weight from one file).
 * The device fonts are used where the phone has them, with a fallback otherwise.
 */
/**
 * The app's typeface. Every one but System and Your font ships with Prism (res/font, SIL Open Font License), so it
 * looks the same on every phone; [face] is the typeface's own name. SERIF and MONO keep their stored names.
 */
enum class FontChoice(val label: String, val face: String? = null) {
    PRISM(tr(R.string.prism_s_own), tr(R.string.outfit)), CLEAN(tr(R.string.clean), tr(R.string.manrope)), GEOMETRIC(tr(R.string.geometric), tr(R.string.plus_jakarta_sans)), AIRY(tr(R.string.airy), tr(R.string.urbanist)),
    ROUNDED(tr(R.string.rounded), tr(R.string.nunito)), SERIF(tr(R.string.editorial), tr(R.string.fraunces)), MONO(tr(R.string.mono), tr(R.string.geist_mono)),
    /** Made to be told apart at a glance: low vision (1.7.7). */
    LEGIBLE(tr(R.string.legible), tr(R.string.atkinson_hyperlegible)),
    /** Weighted letters that don't flip or swap: dyslexia (1.7.7). Two weights, not variable. */
    DYSLEXIC(tr(R.string.dyslexia_friendly), tr(R.string.opendyslexic)),
    SYSTEM(tr(R.string.system)),
    /** A .ttf / .otf the listener imported (#12; `AppFonts.FontSlot`). */
    CUSTOM(tr(R.string.your_font_2));

    companion object {
        /**
         * A stored font name as it reads now: 1.7 dropped Google Sans and Condensed (both needed fonts only some phones
         * have), and picks of either move to Clean.
         */
        fun upgrade(name: String): String = when (name) { "GOOGLE_SANS", "CONDENSED" -> CLEAN.name; else -> name }
    }
}

/** How round cards, tiles and artwork are. */
enum class Corners(val label: String, val scale: Float) { SHARP(tr(R.string.sharp), 0.2f), SUBTLE(tr(R.string.subtle), 0.6f), ROUND(tr(R.string.round), 1f), EXTRA(tr(R.string.extra), 1.5f) }
/** A cover's shape (1.7.7): drawn by Prism ([com.prism.music.ui.theme.CoverShapes]), no library. */
enum class CoverShape(val label: String) {
    ROUNDED(tr(R.string.rounded)), SQUARE(tr(R.string.square)), CIRCLE(tr(R.string.circle)), SQUIRCLE(tr(R.string.squircle)), FLOWER(tr(R.string.flower)), COOKIE(tr(R.string.cookie)), ARCH(tr(R.string.arch)), SLANTED(tr(R.string.slanted)),
}
/** Prism's buttons (Play, Shuffle, dialogs' buttons), 1.7.7. */
enum class ButtonShape(val label: String) { PILL(tr(R.string.button_shape_fully_round)),ROUNDED(tr(R.string.rounded)), SQUARE(tr(R.string.square)) }

/** Lyrics, your way (1.7.5). Every default draws the lyrics as 1.7.4 did. Nested since 1.7.7 (see [ShapeLook]). */
data class LyricsLookPrefs(
    val style: LyricsStyle = LyricsStyle.PRISM,
    /** Focus blur's strength (0 off … 2 strong; 1 as before). It replaces the old on/off `lyricsBlur`, which it starts from. */
    val blurAmount: Float = 1f,
    /** Room between lines (0.6 tight … 1.8 airy; 1 as before). */
    val spacing: Float = 1f,
    /** How bright the lines not being sung are (0.2 … 1; 0.55 as before). */
    val othersAlpha: Float = 0.55f,
    val sungColor: LyricsColor = LyricsColor.WHITE,
    val sungCustom: Int = 0xFFFFD166.toInt(),
    val otherColor: LyricsColor = LyricsColor.WHITE,
    val otherCustom: Int = 0xFFB8C4FF.toInt(),
    val weight: LyricsWeight = LyricsWeight.LIGHT,
    /** Background vocals' size against their line (0.4 … 0.9; 0.6 as before). */
    val backingSize: Float = 0.6f,
    /** A soft shadow under the words, for photo and animated backgrounds. */
    val shadow: Boolean = false,
    val uppercase: Boolean = false,
    val ahead: LyricsAhead = LyricsAhead.ALL,
    val position: LyricsPosition = LyricsPosition.TOP,
    /** Translations and romanized lines: size (0.7 … 1.4 of before), color, italics and where they go. */
    val extraSize: Float = 1f,
    val extraColor: LyricsColor = LyricsColor.WHITE,
    val extraItalic: Boolean = false,
    val extraPlace: LyricsExtraPlace = LyricsExtraPlace.BELOW,
    val background: LyricsBackground = LyricsBackground.PLAYER,
    val immersiveBackground: LyricsBackground = LyricsBackground.PLAYER,
    /** [LyricsBackground.COLOR]'s colors; the second is a gradient's end (0: one color). */
    val bgColor: Int = 0xFF1B1530.toInt(),
    val bgColor2: Int = 0,
    /** The current-lyric strip and immersive mode draw the lyrics as the lyrics page does (style, colors, weight…). */
    val everywhere: Boolean = true,
    /** What an instrumental break shows on the lyrics page (#158): the three dots, or a music note. */
    val gapMark: LyricsGapMark = LyricsGapMark.DOTS,
    // 1.8.0 lyrics look (#253): the parts a Style used to fix, each the listener's own once picked. Unset (null), a
    // part is what [style] (now "Start from") gives it, so 1.7.9's looks, older Look codes and backups draw as they did.
    val motion: LyricsMotion? = null,
    val wordByWord: Boolean? = null,
    val card: Boolean? = null,
    val halo: Boolean? = null,
    val boldLines: Boolean? = null,
    /** L5 (1.8.9.5, I174): how fast the sung line's animation runs (0.5× … 2×; 1 as before). */
    val motionSpeed: Float = 1f,
) {
    // 1.8.0 lyrics look: each part as it's drawn.
    /** How the line being sung moves. */
    val motionNow: LyricsMotion get() = motion ?: style.motion
    /** Lines timed only as a whole get word timings of their own (by length), so they move word by word too. */
    val wordByWordNow: Boolean get() = wordByWord ?: style.wordByWord
    /** Bold card: the lines on the cover's color, the ones to come dark (only with that background; see [pageBackground]). */
    val cardNow: Boolean get() = card ?: (style == LyricsStyle.CARD)
    /** A glow round the sung words (Android 12 and later). */
    val haloNow: Boolean get() = halo ?: (style == LyricsStyle.GLOW)
    /** Bold card's type: at least Bold, whatever [weight] says, until a weight is picked. */
    val boldLinesNow: Boolean get() = boldLines ?: (style == LyricsStyle.CARD)
    /** The weight the lines are drawn in. */
    val weightNow: LyricsWeight get() = if (boldLinesNow && weight.weight < LyricsWeight.BOLD.weight) LyricsWeight.BOLD else weight
    /** The lines' size against the size setting: starting from Bold card, a tenth bigger. */
    val sizeScale: Float get() = if (style == LyricsStyle.CARD) 1.1f else 1f
    /** What's behind the lyrics page: Bold card brings its own color when the background is left as it is. */
    val pageBackground: LyricsBackground get() = if (cardNow && background == LyricsBackground.PLAYER) LyricsBackground.COVER_COLOR else background

    /**
     * The look started again from [template] ("Start from"): its animation, type, card and glow, every other choice
     * (colors, size, where the lines sit…) kept. Bold card brings its color back when another background hid it.
     */
    fun startFrom(template: LyricsStyle): LyricsLookPrefs = copy(
        style = template, motion = null, wordByWord = null, card = null, halo = null, boldLines = null,
        background = if (template == LyricsStyle.CARD && background != LyricsBackground.COVER_COLOR) LyricsBackground.PLAYER else background,
    )

    /** Bold card is drawn on the lyrics page. */
    val onCard: Boolean get() = cardNow && pageBackground == LyricsBackground.COVER_COLOR

    /** Whether a part [style] sets (animation, type, card, glow) was changed since it was picked. */
    val changedFromStart: Boolean get() = startFrom(style).let { t ->
        motionNow != t.motionNow || wordByWordNow != t.wordByWordNow || haloNow != t.haloNow || weightNow != t.weightNow || onCard != t.onCard
    }
}

// ---------------------------------------------------------------------------- 1.8.0 lyrics look (#253)

/** How the line being sung moves (1.8.0: a part of its own; 1.7.9's Styles each had one). */
enum class LyricsMotion(val label: String, val note: String) {
    GROW(tr(R.string.grows_bolder), tr(R.string.each_word_grows_bolder_as_it)),
    FILL(tr(R.string.color_fills), tr(R.string.color_fills_the_words_as_they)),
    SWEEP(tr(R.string.light_sweeps), tr(R.string.a_light_sweeps_through_the_words)),
    TYPEWRITER(tr(R.string.typewriter), tr(R.string.words_appear_as_they_re_sung)),
    NONE(tr(R.string.none), tr(R.string.no_animation_the_line_simply_brightens)),
}

/** The animation each Style starts with: Prism's words grow, Karaoke fills, Bold card and Glow sweep a light. */
val LyricsStyle.motion: LyricsMotion get() = when (this) {
    LyricsStyle.PRISM -> LyricsMotion.GROW
    LyricsStyle.KARAOKE -> LyricsMotion.FILL
    LyricsStyle.CARD, LyricsStyle.GLOW -> LyricsMotion.SWEEP
    LyricsStyle.TYPEWRITER -> LyricsMotion.TYPEWRITER
    LyricsStyle.CALM -> LyricsMotion.NONE
}

/** Whether a Style moves lines timed only as a whole word by word (Karaoke, Bold card and Typewriter did). */
val LyricsStyle.wordByWord: Boolean get() = this == LyricsStyle.KARAOKE || this == LyricsStyle.CARD || this == LyricsStyle.TYPEWRITER

/** An instrumental break on the lyrics page (1.7.8, #158). */
enum class LyricsGapMark(val label: String) { DOTS(tr(R.string.three_dots)), NOTE(tr(R.string.music_note)) }

/** How heavy all of Prism's text is, against its own weights (1.7.7). */
enum class TypeWeight(val label: String, val shift: Int) { LIGHT(tr(R.string.light), -100), REGULAR(tr(R.string.regular), 0), BOLD(tr(R.string.bold), 100) }
/** How far apart letters sit (1.7.7), in em added to each style's own. */
enum class TypeSpacing(val label: String, val em: Float) { TIGHT(tr(R.string.tight), -0.015f), NORMAL(tr(R.string.normal), 0f), WIDE(tr(R.string.wide), 0.03f) }

/** Customize Prism → Text (1.7.7): weight, spacing, and a font of its own for titles. Nested (see [ShapeLook]). */
data class TypeLook(
    val weight: TypeWeight = TypeWeight.REGULAR,
    val spacing: TypeSpacing = TypeSpacing.NORMAL,
    /** Page, section and hero titles in another font than the rest; null: the same font. */
    val titleFont: FontChoice? = null,
    /** The player's song title (and artist): how heavy (Reddit R7). */
    val playerTitleWeight: PlayerTitleWeight = PlayerTitleWeight.LIGHT,
    /** Prism 1.6's type (1.7.8, #155): bold headings, no thin titles, Material's sizes. */
    val classic: Boolean = false,
)

/**
 * The player's title weight. [LIGHT] is Prism's own (its large titles are light, and Text → Weight moves them); the
 * others set the title outright, and Bold makes the artist's name heavier too.
 */
enum class PlayerTitleWeight(val label: String, val title: androidx.compose.ui.text.font.FontWeight?, val artist: androidx.compose.ui.text.font.FontWeight?) {
    LIGHT(tr(R.string.light), null, null),
    REGULAR(tr(R.string.regular), androidx.compose.ui.text.font.FontWeight.Normal, null),
    BOLD(tr(R.string.bold), androidx.compose.ui.text.font.FontWeight.Bold, androidx.compose.ui.text.font.FontWeight.SemiBold),
}

/** Customize Prism → Icons & shapes (1.7.7). */
data class ShapeLook(
    /** Corners as a slider: 0 square … 2× round; null follows [AppSettings.corners] (Looks made before 1.7.7 name a step). */
    val cornerScale: Float? = null,
    /** Covers' shapes: songs in lists, albums and playlists, artists, and the player's cover. */
    val songs: CoverShape = CoverShape.ROUNDED,
    val albums: CoverShape = CoverShape.ROUNDED,
    val artists: CoverShape = CoverShape.CIRCLE,
    val player: CoverShape = CoverShape.ROUNDED,
    val button: ButtonShape = ButtonShape.PILL,
    /** Album and playlist pages' Play: outlined rather than filled. */
    val playOutlined: Boolean = false,
    /** The current tab's icon: in ink as before, the accent, or the light. */
    val tabTint: TabTint = TabTint.INK,
    /** u/BigCat211221 (1.8.8.5): the short line of light on the tab you're on (docked: along its top) left off. */
    val tabLineHidden: Boolean = false,
    /** Prism 1.6's switches, sliders and buttons (1.7.8, #155): Material's, in the accent. */
    val classicControls: Boolean = false,
)

/** The current tab's icon color (1.7.7). */
enum class TabTint(val label: String) { INK(tr(R.string.ink)), ACCENT(tr(R.string.accent)), LIGHT(tr(R.string.tab_tint_light)) }

/**
 * #614 (1.8.8.5): the parts of Prism Performance mode pauses that the listener may keep running. What it always pauses
 * (animations, the frost behind pages, the picture at the top of Home) costs little to lose and isn't listed.
 */
enum class PerformancePart(val label: String) {
    LOCK_SCREEN(tr(R.string.performance_part_lock_screen)),
    CANVAS(tr(R.string.canvas)),
    BACKGROUNDS(tr(R.string.performance_part_backgrounds)),
    GLASS(tr(R.string.performance_part_glass)),
    VISUALIZER(tr(R.string.visualizer)),
}

/**
 * How Prism behaves, added in 1.7.8 (not part of a Look). Nested (see [ShapeLook]). Every default keeps 1.7.7's way.
 */
data class BehaviorPrefs(
    /** Phones stay upright (#190); tablets keep their own layouts. */
    val lockPortrait: Boolean = false,
    /** Turning the phone's media volume all the way down pauses, turning it up again plays on (#157). */
    val pauseOnMute: Boolean = false,
    /** When a video goes picture-in-picture (#167). */
    val pip: PipMode = PipMode.AUTO,
    /** Swipe up on the player's lower half for the queue (or lyrics), down to close them (#200, #197). */
    val panelSwipes: Boolean = false,
    /** Home's Recently played: every song, or the albums and playlists they were played from (#196). */
    val recentShows: RecentShows = RecentShows.SONGS,
    /** The queue's order is locked: no drag handles, no swiping songs away (#159), so scrolling can't move anything. */
    val queueLocked: Boolean = false,
    /**
     * Scrolling back up the lyrics or the queue brings the player's controls back (as before, 1.7.9). Off, only a tap
     * or the bar at the bottom does (#214: scrolling up to an earlier chorus kept bringing them over the lyrics).
     */
    val scrollShowsControls: Boolean = true,
    /** Playlists' genre chips, each song's genre and Group by genre (1.7.9, Reddit); off, a playlist is just its songs in order. */
    val playlistGenres: Boolean = true,
    /** Artist pages (1.8.2): a short Wikipedia bio. Off, nothing is ever asked of Wikipedia. */
    val artistBio: Boolean = false,
    /** Artist pages (1.8.2): "You and this artist", from the plays on this phone. */
    val artistYou: Boolean = false,
    /** Artist pages (1.8.2): their top songs moved by what the listener plays. */
    val artistEssentials: Boolean = false,
    /** Artist pages (1.8.8.5, u/dreddykrueger): the listener's liked songs by them, when there are some. */
    val artistLiked: Boolean = false,
    /** Pages fade into each other (#227: off, a page swaps at once, so a tap can't land on the one fading out). */
    val screenFades: Boolean = true,
    /** #259 (1.7.9.2): the cover's swipes, double tap and long press work around the controls too. */
    val gesturesEverywhere: Boolean = false,
    /** #208 (1.7.9.2): pages slide in from the side and Back slides them away, instead of only fading. */
    val pageSlide: Boolean = false,
    /** #264 (1.8.0): on a tablet, the tabs along the bottom or down the side; phones always have them at the bottom. */
    val tabBarPosition: TabBarPosition = TabBarPosition.SIDE,
    /** #216 (1.8.1): explicit songs shown and played (as before), skipped when they'd play, or hidden too. */
    val explicitContent: ExplicitContent = ExplicitContent.SHOW,
    /** I294 (1.8.9.6, #810): a clean song plays as its explicit version (the same recording) when YouTube has one. Off by default. */
    val preferExplicit: Boolean = false,
    /** I296 (1.8.9.6, #810): a video tapped in search or Home opens as its song (no picture) when YouTube Music has one. Off by default. */
    val videoAsSong: Boolean = false,
    /** I335 (1.9.0, Reddit): songs by AI artists (a bundled community list, and YouTube's own "AI" label) are left out of what Prism picks. Off by default. */
    val skipAiSongs: Boolean = false,
    /** 1.9.0: the swipe feed (preview): a card on Explore opens songs new to the listener, each from its best part. Off by default. */
    val swipeFeed: Boolean = false,
    /**
     * #296 (1.8.1): history is paused until this time (0: not paused; Long.MAX_VALUE: until turned back on). See
     * [com.prism.music.data.HistoryPause].
     */
    val historyPausedUntil: Long = 0L,
    /** #263 (1.8.1): seconds a song must be heard to count as a play (10, as always, unless changed). */
    val playCountSeconds: Int = 10,
    /** #263: YouTube Music's history waits for the same; off, it's told as a song starts (as before). */
    val playCountOnAccount: Boolean = false,
    /**
     * 1.8.2: Prism's own lock screen while something plays. Off by default, and not part of a Look: turning it on asks
     * for a permission. See [com.prism.music.ui.lockscreen.LockScreenGate].
     */
    val lockScreen: Boolean = false,
    /** Which of the four layouts. Performance mode always uses [LockLayout.QUIET]. */
    val lockScreenLayout: LockLayout = LockLayout.COVER,
    val lockScreenVolume: Boolean = true,
    val lockScreenLike: Boolean = true,
    val lockScreenOutput: Boolean = true,
    /** 1.8.3 (D47, Reddit): a repeat button beside the controls. Off by default. */
    val lockScreenRepeat: Boolean = false,
    /** 1.8.3 (D47): the next three songs, to read only (the lock screen only controls what's playing). Off by default. */
    val lockScreenUpNext: Boolean = false,
    /** How long it stays once the music is paused, before Android's own lock screen takes over. */
    val lockScreenPaused: LockPaused = LockPaused.TEN_MINUTES,
    /** No title, artist, cover or lyrics while locked: someone picking the phone up only sees that music is playing. */
    val lockScreenHideSong: Boolean = false,
    /** #349 (1.8.2): Home's Quick picks as Prism makes them around your artists (as before), or YouTube Music's own. */
    val quickPicksSource: QuickPicksSource = QuickPicksSource.PRISM,
    /** #372: Speed dial's tiles from your own plays first, which change as you listen; off, YouTube's own come first, as before. */
    val speedDialYoursFirst: Boolean = false,
    /** When this sign-in's cookies were saved (0: before 1.8.2.1), for the diagnostics: Prism never renews them. */
    val accountSavedAt: Long = 0,
    /**
     * #159 (1.8.2): autoplay and radios leave out what's played this session ([com.prism.music.playback.SessionHeard]).
     * Off, as before: only what's in the queue and what was heard in the last hours is left out.
     */
    val autoplayNoRepeats: Boolean = false,
    /** #461 (1.8.8.5): with "When the queue ends" on Both, how much of the listener's own music goes in (Some, as before). */
    val ownInMix: OwnInMix = OwnInMix.SOME,
    /** 1.8.2: how radios and autoplay are tuned ([com.prism.music.data.foryou.RadioTune]); all at 0, as before. */
    val radioTune: com.prism.music.data.foryou.RadioTune = com.prism.music.data.foryou.RadioTune(),
    /** #299 (1.8.2): Autoplay leaves out songs longer than this many minutes (0: no limit, as before). */
    val autoplayMaxMinutes: Int = 0,
    /** #281 (1.8.2): with Data saver on, no music videos on mobile data ([com.prism.music.playback.VideoOnData]). */
    val noVideoOnData: Boolean = false,
    /** #282 (1.8.2): the cover's gestures work on the controls below the lyrics too, never on the lyrics themselves. */
    val gesturesUnderLyrics: Boolean = false,
    /** #280 (1.8.2): the player opens on the page it was closed on: the cover, the lyrics or the queue. */
    val playerRemembersPage: Boolean = false,
    /**
     * #280 (1.8.2): the lyrics' controls take a longer swipe to come and go, and after you've scrolled the lyrics go back to
     * the sung line sooner the nearer it is.
     */
    val lyricsSteady: Boolean = false,
    /** #344 (1.8.2): lyrics stored in the song's own file are a lyrics source, in its place in the listener's order. */
    val embeddedLyrics: Boolean = false,
    /** #207, #249 (1.8.2): folders Local files leaves out ([com.prism.music.data.local.LocalMusic.folderOf]). The files stay as they are. */
    val localSkipFolders: Set<String> = emptySet(),
    /** #298 (1.8.2): playlists whose new songs download by themselves, by [com.prism.music.download.PlaylistDownloads.keepKey]. */
    val keptPlaylists: Set<String> = emptySet(),
    /** #406 (1.8.4): swiping a song row adds it to the queue (as before); off, a row is just a row. */
    val rowSwipes: Boolean = true,
    /**
     * #404 (1.8.4): every song's lyrics this many ms earlier (positive) or later (negative), on top of each song's own
     * nudge; within [LYRICS_OFFSET_MS].
     */
    val lyricsOffsetMs: Int = 0,
    /** #416 (1.8.4): with the last queue shuffled, the next list a song is tapped in plays shuffled too. */
    val keepShuffle: Boolean = false,
    /** D57 (1.8.4): what the Shuffle button steps through. */
    val shuffleButton: ShuffleButton = ShuffleButton.SHUFFLE_AND_SMART,
    /** Q1 (1.8.8.5): where Add to queue puts songs (at the end, as before, or next, in the order added). */
    val addToQueue: AddToQueue = AddToQueue.AT_THE_END,
    /** Q2 (1.8.8.5, #453): a song tapped in a list plays the list from it (as before), or plays now and keeps the queue. */
    val tapSong: TapSong = TapSong.PLAYS_THE_LIST,
    /** I96 (1.8.9, #668 #671): shuffled, a tap on a song already played starts a new shuffle from it (as before), or keeps the order. */
    val playedTap: PlayedTap = PlayedTap.NEW_SHUFFLE,
    /** I231 (1.8.9.5, #767): shuffled, a tap on a song down "Next from" skips the ones above it (off: they play after it, as before). */
    val queueTapSkips: Boolean = false,
    /** PR #400 (1.8.4): a lyric line too long for the car's title. */
    val carLyricsLines: CarLyricsLines = CarLyricsLines.ONE_LINE,
    /** L3 (1.8.9.5, #700): the car's lyric card also shows the translated line while lyric translation is on. Off by default. */
    val carTranslation: Boolean = false,
    /**
     * #616 (1.8.8.5): "Keep the screen on in the car", for cars without Android Auto: the screen stays on while music
     * plays through the Bluetooth device marked as the car ([carDeviceKey]). Off by default. See [com.prism.music.ui.carKeepsScreenOn].
     */
    val carScreenOn: Boolean = false,
    /** #616: the car's Bluetooth output, by [com.prism.music.data.HeadphoneEq.keyOf] ("bt:<address>"); "" for none marked. */
    val carDeviceKey: String = "",
    /** #616: that device's name, as it was when marked (shown on the Car page). */
    val carDeviceName: String = "",
    /** I262 (1.8.9.6, #791): the folders Android Auto's root lists, by id ("home,foryou,recent,library"), in the listener's order; "" is the usual four. */
    val carFolders: String = "",
    /**
     * #484 (1.8.8.5): "Keep the screen on in the player": the screen stays on while the full player is open and music
     * plays. Off by default. See [com.prism.music.ui.player.playerKeepsScreenOn].
     */
    val playerScreenOn: Boolean = false,
    /**
     * #422 (1.8.8.5): a music video fills the screen by itself while the phone or tablet is sideways (on: as before).
     * Off, it stays in the player; its full-screen button still fills the screen. See [com.prism.music.ui.player.SidewaysVideo].
     */
    val sidewaysVideoFull: Boolean = true,
    /** D54 (1.8.4): a button above the mini player that scrolls a list to the playing song while it's off screen. */
    val locatePlaying: Boolean = false,
    /** 1.8.5: a notice on the 1st that last month's recap is ready (the Home card shows either way). */
    val recapNotify: Boolean = false,
    /** 1.8.5: a notice when a milestone is reached (the Milestones list shows them either way). */
    val milestoneNotify: Boolean = false,
    /** 1.8.5: "Finish the lyric", a small game from your top songs' saved lyrics, on Replay. */
    val finishLyric: Boolean = false,
    /** 1.8.5: laying the phone screen-down pauses; picking it up within a few minutes plays on. */
    val faceDownPause: Boolean = false,
    /** I287 (1.8.9.6): picking the phone up leaves the music paused (needs [faceDownPause]). */
    val faceDownStayPaused: Boolean = false,
    /** I287 (1.8.9.6): how long the phone lies face down before the pause: 0 Low (long), 1 Medium (as before), 2 High (short). */
    val faceDownSensitivity: Int = 1,
    /** I41 (1.8.9.5, #627): pause the music instead of lowering it while navigation or another app speaks, then resume. */
    val pauseOnDuck: Boolean = false,
    /**
     * I297 (1.8.9.6, #812): holding next or previous in the car seeks through the song by the hold step
     * ([AppSettings.holdSeekSeconds]) instead of skipping song after song. Off by default. See [com.prism.music.playback.CarHoldSeek].
     */
    val carHoldSeeks: Boolean = false,
    /** #464 (1.8.5): with the lyrics open, a tap on the small cover plays or pauses and a long press closes them; off, a tap closes them. */
    val lyricsCoverPlays: Boolean = false,
    /**
     * #336 (1.8.7): "Smoother scrolling", the phone's activity asks the screen for its fastest refresh rate at the current
     * resolution ([com.prism.music.ui.FastDisplayMode]). Off by default (it costs battery); Performance mode reads it as off.
     */
    val smoothScrolling: Boolean = false,
    /**
     * I139 (1.8.9.5, #691 #688): "Screen speed", what the phone's screen is asked for ([com.prism.music.ui.FastDisplayMode]).
     * Until it's set it follows [smoothScrolling] (on = Fastest), so "Phone decides" is today's off.
     */
    val screenSpeed: ScreenSpeed = ScreenSpeed.PHONE,
    /**
     * 1.8.7.6: "I've supported Prism". On, every support ask is off for good ([com.prism.music.ui.support.SupportAsks]).
     * Nothing checks it: it is the listener's word. Off by default, never part of a Look.
     */
    val supported: Boolean = false,
    /**
     * #614 (1.8.8.5): the parts Performance mode leaves running, picked under its switch. Empty by default: it pauses
     * all of them, as before. Read by [AppSettings.effective] and the lock screen's layout.
     */
    val performanceKeeps: Set<PerformancePart> = emptySet(),
    /** I55 (1.8.9): re-read Spotify playlists and Liked Songs daily on mobile data too, not only Wi-Fi. Off by default. */
    val spotifyMobileData: Boolean = false,
    /**
     * Phone/desktop sync (plan-sync.md D3): Looks and the settings that mean the same on both devices are kept the same
     * across the devices this one syncs with. On by default (D3, the owner's word 14 Dec 2026); per-device settings never
     * sync. Settings → Speakers & TVs → Sync.
     */
    val syncLookSettings: Boolean = true,
    /** 1.8.6: Canvas's choices beyond Off / On the cover / Full screen ([CanvasPrefs.enabled], [CanvasPrefs.fillsBackground]). */
    val canvas: CanvasPrefs = CanvasPrefs(),
    /**
     * 1.8.7.6: this phone's first run wrote a new install's own defaults ([NewInstall]): those in a Look are part of how
     * Prism comes here (Prism's own Look holds them). Not a setting anyone changes; read here so that Looks sees the
     * moment it is set.
     */
    val newInstallLook: Boolean = false,
) {
    companion object {
        /** #404: how far [lyricsOffsetMs] goes either way. */
        val LYRICS_OFFSET_MS = -500..500
    }
}

/**
 * 1.8.6 Canvas (plan-canvas §3.1, §3.6, §3.7, §11a R1): how a song's canvas is chosen and shown. Nested in
 * [BehaviorPrefs] (`behavior.canvas`); all off by default, and none of it is part of a Look. Whether Canvas is on, and on
 * the cover or full screen, is [enabled] and [fillsBackground] here.
 */
data class CanvasPrefs(
    /**
     * A song's animated cover (Apple/Tidal motion art) plays. On by default, as before; apart from [useVideos], so Canvas
     * can be the animated covers alone, the loops from videos alone, or both.
     */
    val covers: Boolean = true,
    /** A song without an animated cover may show a short silent loop cut from its music video. */
    val useVideos: Boolean = false,
    /** When a song has both: false, the animated cover first (as before); true, the music video's loop first. */
    val videoFirst: Boolean = false,
    /** Full screen only: the controls stay up (by default they fade after a few seconds and come back on a tap). */
    val keepControls: Boolean = false,
    /** 1.8.7, Full screen only: the line being sung stays over the picture while the controls are away. */
    val lyrics: Boolean = false,
    /** Loops from videos at 480p, in place of 1080p full screen and 720p on the cover. */
    val lighter: Boolean = false,
    /** Loops from videos may be fetched over mobile data ("Use mobile data for" → "Canvas from videos"). */
    val videosOnCellular: Boolean = false,
    /** Animated cover art (motion artwork / video covers) over the sleeve; Canvas's Off / On the cover / Full screen are this and [fillsBackground]. */
    val enabled: Boolean = true,
    /** An animated cover fills the whole player behind everything, not only the cover. */
    val fillsBackground: Boolean = false,
    /**
     * I336 (1.9.0, #831): with the cover not edge to edge, the loop still plays in the edge-to-edge banner at the top that
     * "Edge to edge at the top" gives it, over a cover that stays square the rest of the time. Off by default; not a look.
     */
    val edgeCover: Boolean = false,
    val onCellular: Boolean = true,
    /** Downloaded songs save their animated cover too. */
    val withDownloads: Boolean = true,
    /** ...on mobile data as well (off: they're saved once on Wi-Fi). */
    val withDownloadsCellular: Boolean = false,
    /**
     * 1.8.7.6, "Spotify's canvas first": signed in to Spotify with the web-player session, a song's canvas is asked of
     * Spotify before Prism's animated covers ([com.prism.music.data.canvas.SpotifyCanvasSource]). Off by default, not
     * part of a Look; unofficial.
     */
    val spotifyFirst: Boolean = false,
    /** The one-time offer of [spotifyFirst] (after a session sign-in) was answered, or the switch was set by hand. */
    val spotifyOffered: Boolean = false,
    /**
     * #550 (1.8.8.5), "Move in battery saver": Canvas and animated covers keep moving with battery saver on (by default
     * they hold their frame then, [com.prism.music.ui.player.canvasMoves]). Heat, Reduce motion and Performance mode
     * still hold them. Off by default, not part of a Look.
     */
    val movesInSaver: Boolean = false,
    /**
     * #596 (1.8.8.5), Immersive mode's "Canvas source": the player's canvas (as before) or one kind of its own, where
     * the song has it ([com.prism.music.data.canvas.immersiveCanvas]). Not part of a Look.
     */
    val immersiveSource: ImmersiveCanvasSource = ImmersiveCanvasSource.SAME,
    /** I138 (1.8.9.5, #690): how bright the canvas shows, scaling its dark wash ([com.prism.music.ui.player.canvasScrim]); 1 = as before. */
    val brightness: Float = 1f,
)

/** #596 (1.8.8.5): what Immersive mode's canvas is ([CanvasPrefs.immersiveSource]). */
enum class ImmersiveCanvasSource {
    SAME, SPOTIFY, COVER, VIDEO;

    val label: String
        get() = when (this) {
            SAME -> tr(R.string.immersive_canvas_same)
            SPOTIFY -> tr(R.string.spotify_canvas)
            COVER -> tr(R.string.animated_cover)
            VIDEO -> tr(R.string.immersive_canvas_video)
        }
}

/** Gestures on the player's cover and on the mini player (1.8.7: moved out of [AppSettings] into a group of their own). */
data class GesturePrefs(
    /** I37 (1.8.9.5, #624): a single tap on the player's cover. Nothing by default; Cover layout and full-screen video still use a tap for the controls. */
    val coverTap: PlayerGesture = PlayerGesture.NONE,
    val coverSwipeLeft: PlayerGesture = PlayerGesture.NEXT,
    val coverSwipeRight: PlayerGesture = PlayerGesture.PREVIOUS,
    val coverSwipeUp: PlayerGesture = PlayerGesture.QUEUE,
    val coverDoubleTap: PlayerGesture = PlayerGesture.SEEK_SIDES,
    val coverLongPress: PlayerGesture = PlayerGesture.NONE,
    val miniSwipeLeft: PlayerGesture = PlayerGesture.NEXT,
    val miniSwipeRight: PlayerGesture = PlayerGesture.PREVIOUS,
    val miniSwipeDown: PlayerGesture = PlayerGesture.STOP,
    /** Swiping the mini player up (#149, 1.7.7): it did nothing before, so opening the player changes no habit. */
    val miniSwipeUp: PlayerGesture = PlayerGesture.OPEN,
)

/** Crossfade (1.8.7: moved out of [AppSettings] into a group of their own). */
data class MixPrefs(
    /** Crossfade: songs fade into each other when one runs into the next (after Spotify's), instead of stopping and starting. */
    val on: Boolean = false,
    /** How long a crossfade lasts, in seconds, when it isn't [auto]. */
    val seconds: Int = 6,
    /** Crossfade works out the best length for each pair of songs, from how one ends and the next begins. */
    val auto: Boolean = true,
    /** DJ-style: lines up the songs' beats and plays the incoming song at the outgoing one's tempo during the crossfade. */
    val beatMatch: Boolean = false,
    /**
     * An album's songs never cross into each other, wherever they sit side by side (#247; an album playing through
     * already didn't). Off as before: a playlist or shuffle putting two of an album's songs together blends them.
     */
    val keepAlbums: Boolean = false,
    /** Tempo analysis (a 1–4 MB download per song) may use mobile data, not only Wi-Fi. */
    val tempoOnCellular: Boolean = false,
    /**
     * 1.8.8 (plan-mix §3.2): "Automix", the fourth Crossfade choice. With [on], Prism picks a DJ-style move for each pair
     * of songs (bass swap, filter out, echo out, cut on the beat, or a blend); it implies [auto] and beat matching. Off by
     * default; Crossfade's Off keeps it, for when Crossfade comes back.
     */
    val automix: Boolean = false,
)

/** Home: its sections, header, greeting tiles and buttons (1.8.7: moved out of [AppSettings] into a group of their own). */
data class HomePrefs(
    val layout: List<HomeSectionConfig> = HomeSections.initial,
    val header: HomeHeader = HomeHeader.GREETING,
    val headerHeight: HomeHeaderHeight = HomeHeaderHeight.MEDIUM,
    /** The picture behind a PICTURE header: a background design's name, or "PHOTO|<file>" (as backgrounds keep theirs). */
    val headerPicture: String = "AURORA",
    /** Kinds of YouTube Music's sections left off Home ([HomeSections.KIND_VIDEOS], [HomeSections.KIND_PODCASTS]; 1.7.6). */
    val hideKinds: Set<String> = emptySet(),
    val shortcuts: List<HomeShortcut> = listOf(HomeShortcut.LIKED, HomeShortcut.DOWNLOADS, HomeShortcut.REPLAY),
    /** Recently played albums added after the shortcuts. */
    val recentTiles: Int = 3,
    /** Playlists shown as tiles after the shortcuts. */
    val playlists: List<PinnedPlaylist> = emptyList(),
    val customizeButton: Boolean = true,
    /** Settings, Home screen, Continue line: the Continue line under Home's greeting. */
    val continueLine: Boolean = true,
    /** The round Customize button at the top of Home (beside Podcasts); separate from the one at the bottom. */
    val customizeTopButton: Boolean = true,
    /** The Podcasts button at the top of Home. Off, Podcasts opens from a Library tile instead (#28). */
    val podcastsButton: Boolean = true,
    /** I196 (1.8.9.5, #730): how many rows Home's Speed dial has (3 as before, or 5 or 6). */
    val speedDialRows: Int = 3,
    /**
     * I316 (1.9.0, #826): "YouTube's Home only". On, Home shows only what YouTube Music sends (see [AppSettings.homeAsShown]); the
     * sections below stay stored as the listener set them, so turning it off puts everything back. Off by default.
     */
    val youtubeOnly: Boolean = false,
)

/** Library's views, columns, tabs and tiles (1.8.7: moved out of [AppSettings] into a group of their own). */
data class LibraryPrefs(
    val view: LibraryView = LibraryView.LIST,
    /** Library tabs shown their own way (1.7.6: "PLAYLISTS", "ALBUMS", "ARTISTS"); the rest as [view]. */
    val views: Map<String, LibraryView> = emptyMap(),
    /** How many covers across Library's grid (1.7.6). */
    val columns: LibraryColumns = LibraryColumns.AUTO,
    /** Song counts, owners and years under Library's playlists, albums and artists (1.7.6). */
    val subtitles: Boolean = true,
    val startTab: String = "PLAYLISTS",
    /** Library's tiles that show, in order (the rest are hidden). */
    val tiles: List<LibraryTile> = LibraryTile.initial,
    /** Library → Playlists shows your playlists above the tiles (Liked songs, Downloads…) instead of below them. */
    val playlistsFirst: Boolean = false,
    /** I167 (1.8.9.5, #711): Library tabs hidden ("SONGS", "ALBUMS", "ARTISTS", "HISTORY"; Playlists always shows). */
    val hiddenTabs: Set<String> = emptySet(),
    /** I168 (1.8.9.5): Library → Playlists' folders after the playlists instead of first (pinned ones stay on top). */
    val foldersLast: Boolean = false,
    /** I285 (1.8.9.6, #799): the Library tab the listener was last on, for "Open Library on" → "Last used". */
    val lastTab: String = "PLAYLISTS",
    /** I167 (1.8.9.6): Library → Playlists' action buttons hidden ("LINK", "FOLDER", "SMART"); default shows all three. */
    val hideButtons: Set<String> = emptySet(),
    /** I318 (1.8.9.6, #659, #750): how a playlist's total length shows in its header (default keeps days). */
    val playlistLength: PlaylistLengthFormat = PlaylistLengthFormat.DAYS_AND_HOURS,
    /**
     * Sync 1b (1.9.0, plan-sync.md): "Keep Prism's playlists in your YouTube account": each Prism playlist kept in step
     * with a private YouTube playlist (data.mirror.PlaylistMirror). Off as Prism comes.
     */
    val mirror: Boolean = false,
    /** Sync 1b (D2): the one question at pairing was answered, or the switch was set by hand: it isn't asked again. */
    val mirrorOffered: Boolean = false,
)

/** How a playlist's total length is shown in its header (I318, #659, #750). */
enum class PlaylistLengthFormat(val label: String) {
    DAYS_AND_HOURS(tr(R.string.playlist_length_days_hours)),
    HOURS_AND_MINUTES(tr(R.string.playlist_length_hours_minutes)),
}

/**
 * Lyrics: where they come from, how they're shown and saved (1.8.7: moved out of [AppSettings] into a group of their own;
 * the look of the lines is [AppSettings.lyricsLook]).
 */
data class LyricsPrefs(
    val onPlayer: Boolean = true,
    val order: List<LyricsSource> = defaultLyricsOrder,
    /** Lyric sources the listener turned off: never asked (#51). */
    val off: Set<LyricsSource> = emptySet(),
    /** A translation under each lyric line (machine translation, asked of Google Translate), when the song isn't in it. */
    val translate: Boolean = false,
    /** Language code to translate lyrics into; blank means the phone's language. */
    val translateTo: String = "",
    /** Show each line's translation in place of the original in the player's lyrics (#552), when translations are on. */
    val translateOnly: Boolean = false,
    /** Lyrics saved into music files keep each word's timing, as enhanced LRC (Reddit, 1.7.9.2; off: lines, as before). */
    val fileWords: Boolean = false,
    /** Lyrics saved into music files carry the translation under each line (Reddit, 1.7.9.2). */
    val fileTranslation: Boolean = false,
    val blur: Boolean = true,
    /** The thin line of split light under the line being sung (lyrics page and immersive). */
    val progressLine: Boolean = true,
    /** A glass button beside Sing under the open lyrics: where they come from; a tap picks another source (1.7.9). */
    val sourceButton: Boolean = false,
    /**
     * Sing's button under the open lyrics (Reddit, 1.8.8: a switch to hide it). On as it comes: it hides a button that's
     * there today. Sing itself stays in the player's menu and buttons.
     */
    val singButton: Boolean = true,
    val scale: Float = 1f,
    /** Lyrics are looked up on mobile data as each song starts; off, only once the lyrics are opened (#95). */
    val onMobileData: Boolean = true,
    val align: LyricsAlign = LyricsAlign.START,
    /** The current-lyric line on the player (#121): where it sits, and whether a long line may take two lines. */
    val stripAlign: LyricsAlign = LyricsAlign.START,
    val stripTwoLines: Boolean = false,
    /** The lyrics' font: "" = the app's, else a [FontChoice] name (CUSTOM = its own imported file, [fontName]). */
    val font: String = "",
    val fontName: String = "",
    /** L1 (1.8.9.5, I193): the sung line as a caption over a music video in the player. Off by default. */
    val onVideos: Boolean = false,
    /** L2 (1.8.9.5): a small bubble with the sung line over other apps while Prism plays (needs "Display over other apps"). Off by default. */
    val floating: Boolean = false,
    /** L2: where the bubble was left ("x,y" in px of the screen; blank: its starting place). Set by dragging it. */
    val floatingPlace: String = "",
    /** I317 (1.8.9.6, #830): floating lyrics text size multiplier (0.8..1.6; 1f = 100%, today's exact size). */
    val floatingSize: Float = 1f,
    /**
     * 1.9.0 Karaoke (preview): Sing scores the singer's pitch through the microphone against the song's own vocals, while
     * Sing plays the backing ([com.prism.music.playback.karaoke.Karaoke]). Off by default; nothing heard is kept or sent.
     */
    val singScore: Boolean = false,
)

/** The player's layout, background, title, times, buttons and handle (1.8.7: moved out of [AppSettings] into a group of their own). */
data class PlayerPrefs(
    /** Shuffle and repeat buttons either side of the player's transport, always (not only with the queue up). */
    val shuffleRepeat: Boolean = false,
    val background: PlayerBackground = PlayerBackground.MESH,
    /**
     * 0..1: how much of the player's background shows through its darkening (blurred cover and your background); below
     * 0, down to [com.prism.music.ui.player.BACKDROP_SHOW_MIN], it darkens on to black (#309, 1.8.1).
     */
    val backdropShow: Float = 0.35f,
    val artCorners: Int = 20,
    val layout: PlayerLayout = PlayerLayout.STANDARD,
    /** The parts under the title, in this order (what's switched off elsewhere still hides). */
    val deck: List<DeckPart> = DeckPart.entries,
    val buttons: List<PlayerButton> = PlayerButton.DEFAULT,
    val titleAlign: PlayerTitleAlign = PlayerTitleAlign.START,
    val titleSize: PlayerTitleSize = PlayerTitleSize.MEDIUM,
    /** A title too long for the line scrolls across (off: it's cut short with "…"). */
    val titleScroll: Boolean = true,
    val times: PlayerTimes = PlayerTimes.BOTH,
    /** How soft the blurred cover is (0.5 … 1.5; 1 as before). */
    val blur: Float = 1f,
    /** The grey handle at the player's top (Reddit, 1.7.9.1); a swipe down closes the player with or without it. */
    val handle: Boolean = true,
    /** The dark band behind three-button navigation on the player (#250, 1.7.9.1); off, the player shows through it. */
    val navBand: Boolean = true,
    /** #591 (1.8.8.5): the Vinyl layout's tonearm as it was, or with its head bent in toward the spindle as on a real turntable. */
    val tonearm: TonearmStyle = TonearmStyle.CLASSIC,
    /** #805 (1.8.9.6): a music video in full screen covers the whole screen (cropped) instead of fitting inside black bars. */
    val videoFillFullscreen: Boolean = false,
    /** I321 (1.8.9.6, #622): shows "Playing from <playlist>" on the player and in the queue; tapping opens the playlist. */
    val showPlayingFromPlaylist: Boolean = false,
    /** I302 (1.9.0, #815): the "Blurred cover" background drawn sharp (the cover itself, dimmed) instead of blurred. Off: blurred, as before. */
    val coverSharp: Boolean = false,
)

/** #591: the Vinyl layout's tonearm. */
enum class TonearmStyle(val label: String) { CLASSIC(tr(R.string.tonearm_classic)), TURNTABLE(tr(R.string.tonearm_turntable)) }
/**
 * What a new install comes with on (owner, 2026-11-13), by stored name: written once at the first run
 * (`SettingsRepository.setOnboarded`), each only where nothing was ever stored, so people updating keep what they have
 * and the data classes' defaults stay as they are.
 */
object NewInstall {
    /** Canvas full screen, fade on pause and play, "You and this artist", Replay's "Finish the lyric", the album pages' full-width picture, and (1.8.7, owner 2026-11-14) Canvas's "Keep lyrics showing". */
    val on: List<String> = listOf("canvas_fills_background", "pause_fade", "artist_you", "finish_lyric", "album_hero_cover", "canvas_lyrics")

    /**
     * Motion kept apart: the mini player's cover flying into the player and back, and the player's background fading into
     * the next cover. These may be dropped after a smoothness check on a budget phone.
     */
    val motion: List<String> = listOf("cover_flight", "cover_flight_back", "backdrop_fade")

    /**
     * Another platform's own new-install defaults beside [on] (Prism for Windows: the player bar's Previous button,
     * owner 2026-12-14). Empty on the phone. Set before a settings store is made: the first run and the look resets write
     * them in the same change as the rest.
     */
    @Volatile var platformOn: List<String> = emptyList()

    /** How Prism comes on a phone without [BehaviorPrefs.newInstallLook]: the data classes' defaults. */
    internal val comes: AppSettings by lazy { AppSettings() }

    /**
     * How Prism comes on a phone whose first run wrote these (1.8.7.6): the five that are in a Look on (`NewInstallLookTest`
     * checks this against what the store reads as with only the marker).
     */
    internal val lookComes: AppSettings by lazy {
        val d = AppSettings()
        d.copy(
            view = d.view.copy(coverFlight = true, coverFlightBack = true, backdropFade = true, albumHeroCover = true),
            behavior = d.behavior.copy(canvas = d.behavior.canvas.copy(fillsBackground = true), newInstallLook = true),
        )
    }
}

/**
 * How Prism comes on this phone (1.8.7.6): the data classes' defaults, with a new install's own defaults that are in a
 * Look on where this phone's first run wrote them ([BehaviorPrefs.newInstallLook]). What Settings' changed dots, reset
 * lines and setter resets compare with, as Reset look and "Reset this page" put back.
 */
fun AppSettings.asItComes(): AppSettings = if (behavior.newInstallLook) NewInstall.lookComes else NewInstall.comes

/** The three stored flags behind Settings' two Canvas switches ([CanvasKinds]), as they are stored. */
data class CanvasStored(val enabled: Boolean, val covers: Boolean, val videos: Boolean)

/**
 * Settings → Player's two switches (owner, 2026-11-13: "keep these options separate"): "Animated covers" and "Canvas"
 * (the loops from music videos), over the three flags stored as always: [CanvasPrefs.enabled] (what the rest of
 * Prism reads), [CanvasPrefs.covers] and [CanvasPrefs.useVideos]. The rule: enabled == (covers || videos), so nobody's
 * stored choice changes meaning. Written in one go by `SettingsRepository.setCanvasKinds`.
 */
data class CanvasKinds(val covers: Boolean, val videos: Boolean) {
    val any: Boolean get() = covers || videos

    /** What is stored for this pair, from what is stored now ([was]). Both off: Canvas off, the two flags kept as they are. */
    fun toStored(was: CanvasStored): CanvasStored = if (any) CanvasStored(true, covers, videos) else was.copy(enabled = false)

    companion object {
        /** What the two switches show for what is stored: each is on only while Canvas as a whole is on. */
        fun shown(stored: CanvasStored): CanvasKinds = CanvasKinds(stored.enabled && stored.covers, stored.enabled && stored.videos)
        fun shown(s: AppSettings): CanvasKinds = shown(CanvasStored(s.behavior.canvas.enabled, s.behavior.canvas.covers, s.behavior.canvas.useVideos))
    }
}

/** D57 (1.8.4): the Shuffle button goes off → shuffle → Smart Shuffle → off (as before), or only on and off. */
enum class ShuffleButton(val label: String) {
    SHUFFLE_AND_SMART(tr(R.string.shuffle_button_both)), SHUFFLE_ONLY(tr(R.string.shuffle_button_only)),
}

/**
 * Q1 (1.8.8.5, #428 #554 #568 #589 #599): Add to queue puts songs after everything already coming (as before), or next,
 * in the order added, as Spotify does: the first added plays next, the next after it, then the list carries on.
 */
enum class AddToQueue(val label: String) {
    AT_THE_END(tr(R.string.add_to_queue_at_the_end)), NEXT_IN_ORDER(tr(R.string.add_to_queue_next_in_order)),
}

/** Q2 (1.8.8.5, #453): a song tapped in a list plays the list from it (as before), or plays now with the queue kept after it. */
enum class TapSong(val label: String) {
    PLAYS_THE_LIST(tr(R.string.tap_song_plays_the_list)), KEEPS_THE_QUEUE(tr(R.string.tap_song_keeps_the_queue)),
}

/** I96 (1.8.9): shuffled, a song already played, tapped: the queue is shuffled afresh from it, or goes on as it was. */
enum class PlayedTap(val label: String) {
    NEW_SHUFFLE(tr(R.string.played_tap_new_shuffle)), KEEP_ORDER(tr(R.string.played_tap_keep_order)),
}

/** PR #400 (1.8.4): a long lyric line on the car's player stays on one line, wraps onto a second, or shows the next line underneath. */
enum class CarLyricsLines(val label: String) {
    ONE_LINE(tr(R.string.car_lines_one)),
    WRAP_TWO(tr(R.string.car_lines_wrap_two)),
    NEXT_LINE(tr(R.string.car_lines_next)),
}

/**
 * D55 (1.8.4): which pages have their picture across the whole width. Kept as two switches ([AppSettings.playlistHeroCover],
 * as always, and [ViewLook.albumHeroCover]), so what was stored before 1.8.4 reads as it did: on is [PLAYLISTS].
 */
enum class FullWidthPictures(val label: String) {
    OFF(tr(R.string.off)), PLAYLISTS(tr(R.string.playlists)), ALBUMS_AND_PLAYLISTS(tr(R.string.full_width_albums_and_playlists));

    companion object {
        /** Albums only come with playlists: there's no "albums only". */
        fun of(playlists: Boolean, albums: Boolean) = when { !playlists -> OFF; albums -> ALBUMS_AND_PLAYLISTS; else -> PLAYLISTS }
    }
}

/** The lock screen's layouts (1.8.2). */
enum class LockLayout(val label: String, val detail: String) {
    COVER(tr(R.string.lock_screen_layout_cover), tr(R.string.lock_screen_layout_cover_detail)),
    FULL(tr(R.string.lock_screen_layout_full), tr(R.string.lock_screen_layout_full_detail)),
    LYRICS(tr(R.string.lock_screen_layout_lyrics), tr(R.string.lock_screen_layout_lyrics_detail)),
    QUIET(tr(R.string.lock_screen_layout_quiet), tr(R.string.lock_screen_layout_quiet_detail)),
}

/** How long the lock screen stays once the music is paused (1.8.2). */
enum class LockPaused(val label: String) {
    OFF(tr(R.string.lock_screen_paused_off)),
    TEN_MINUTES(tr(R.string.lock_screen_paused_ten)),
    UNTIL_SLEEP(tr(R.string.lock_screen_paused_sleep)),
}

/** Whose Quick picks Home shows (#349). */
enum class QuickPicksSource(val label: String) { PRISM(tr(R.string.quick_picks_from_prism)), YOUTUBE(tr(R.string.quick_picks_from_youtube)) }

/**
 * Explicit songs (#216, 1.8.1): YouTube Music marks them "E". [SHOW] is as before; [SKIP] leaves them out of what plays
 * (radios, autoplay, mixes, the queue) while they stay listed; [HIDE] also leaves them out of search and the song lists.
 */
enum class ExplicitContent(val label: String) { SHOW(tr(R.string.explicit_show)), SKIP(tr(R.string.explicit_skip)), HIDE(tr(R.string.explicit_hide)) }

/** Where the tabs sit on a tablet or a wide window (#264); phones always have them at the bottom. Side = as before 1.8.0. */
enum class TabBarPosition(val label: String) { SIDE(tr(R.string.down_the_side)), BOTTOM(tr(R.string.at_the_bottom)) }
/**
 * Prism TV's settings and the phone's desk mode (1.8.0): how Prism behaves on a TV, and the ambient screen both share
 * (not part of a Look). Nested (see [ShapeLook]).
 */
data class TvPrefs(
    /** On a TV, minutes with no remote while music plays before the ambient screen (0: never, -1: keep the player on). */
    val ambientMinutes: Int = 3,
    /** Phones: while music plays and the phone is charging, the ambient screen instead of the phone sleeping (#265). */
    val deskMode: Boolean = false,
    /** How large lyrics are on the TV (1 = as designed). */
    val lyricsScale: Float = 1f,
    /** This TV has shown Prism TV's welcome (sign in with the phone) once: also for a TV that had the phone app before. */
    val welcomed: Boolean = false,
    /**
     * The TV Home's rows, in order, shown or hidden (the owner, 1.8.0: "You should be able to customize the
     * homescreen"). Keyed as the phone's Home sections where the rows are the same kind ([HomeSections]), plus the TV's
     * own now-playing hero. Empty: Home as it comes (see `TvHomeLayout`).
     */
    val homeLayout: List<HomeSectionConfig> = emptyList(),
    /**
     * How dark the background behind the TV's player and lyrics is (1.8.1, Reddit: "options on TV to change background
     * opacity, especially in lyrics mode"): [DIM_LIGHTER] (a music video shows through more) to [DIM_DARKEST]; 0 is
     * Prism as it comes.
     */
    val backdropDim: Int = 0,
    /** #636 (1.8.9): pure black resting screen on TV (off by default: cover, song and lyrics). */
    val ambientBlack: Boolean = false,
    /** I293 (#807): what the TV's player and lyrics sit on: the cover's color mesh (as it comes) or the blurred cover itself. */
    val backdropStyle: TvBackdropStyle = TvBackdropStyle.MESH,
) {
    companion object {
        const val DIM_LIGHTER = -1
        const val DIM_DARKEST = 3

        /** Black laid over the cover's backdrop at [dim]: none as it comes (and lighter: the cover's own can't be). */
        fun coverShade(dim: Int): Float = when (dim.coerceIn(DIM_LIGHTER, DIM_DARKEST)) { 1 -> 0.25f; 2 -> 0.5f; 3 -> 0.75f; else -> 0f }

        /** How much of the shade over a music video (its lyrics' scrim) stays, at [dim]: 1 as it comes. */
        fun videoShade(dim: Int): Float = when (dim.coerceIn(DIM_LIGHTER, DIM_DARKEST)) { -1 -> 0.6f; 1 -> 1.2f; 2 -> 1.4f; 3 -> 1.6f; else -> 1f }
    }
}

/** I293 (#807): the picture behind the TV's player and lyrics ([TvPrefs.backdropStyle]). */
enum class TvBackdropStyle(val label: String) { MESH(tr(R.string.color_mesh)), BLURRED(tr(R.string.blurred_cover)) }

/** Picture-in-picture for a playing video (1.7.8, #167). */
enum class PipMode(val label: String) { AUTO(tr(R.string.when_you_leave_prism)), MENU(tr(R.string.only_with_its_button)) }

/** What Home's Recently played lists (1.7.8, #196). */
enum class RecentShows(val label: String) { SONGS(tr(R.string.songs)), COLLECTIONS(tr(R.string.albums_playlists)) }

/** The player's look, added in 1.7.8 (part of a Look). Nested (see [ShapeLook]). Every default keeps 1.7.7's look. */
data class ViewLook(
    /** The player's controls while the lyrics or the queue are open (#193, #197). */
    val panelPlayer: PanelPlayer = PanelPlayer.AUTO_HIDE,
    /** The queue's "Played" and "Up next" headings (#197). */
    val queueHeadings: Boolean = true,
    /** #275 (1.8.1.1): the DJ button in the queue's header (off: more room there; DJ can be one of the player's buttons). */
    val queueDjChip: Boolean = true,
    /** The cast mark after the output's name under the player (#149, R13). */
    val castMark: Boolean = true,
    /** Immersive mode shows the playing video behind the lyrics instead of the cover (#170). */
    val immersiveVideo: Boolean = false,
    /** Full-bleed artwork: the cover cropped to fill the screen, or shown whole with a blurred fill around it (#175). */
    val bleedFit: BleedFit = BleedFit.FILL,
    /** Opening the player, the mini player's cover flies into place (#199); off, the player slides up as before. */
    val coverFlight: Boolean = false,
    /** Over a playing video, the controls hide after a few seconds; a tap brings them back (#166). */
    val videoControlsHide: Boolean = false,
    /** A mark on the progress bar where the crossfade into the next song starts (A6). */
    val crossfadeMark: Boolean = false,
    /** While a crossfade plays, the cover dissolves into the next song's over the blend (A6). */
    val blendCovers: Boolean = false,
    /** The player's bottom row in one glass capsule (1.7), or as separate buttons as in 1.6 (#155). */
    val buttonsPill: Boolean = true,
    /** #231 (1.7.9.2): the mini player's progress in the split light (as before), your accent, ink or the cover's color. */
    val miniProgressColor: ScrubberColor = ScrubberColor.SPECTRUM,
    /** #231: how strongly Fill tints the card (0.22 = Prism's, up to nearly solid). */
    val miniFillStrength: Float = 0.22f,
    /** #601 (1.8.8.5): the whole mini player tinted in the cover's color at [miniFillStrength], whatever its progress shows. */
    val miniCoverColor: Boolean = false,
    /** #601 (1.8.9): a slightly larger cover on the Card mini player (off by default). */
    val miniLargeCover: Boolean = false,
    /** #231: the split-light ring around the player's play button. */
    val playRing: Boolean = true,
    /** Reddit (1.8.1): play / pause on the mini player; off, a tap on it opens the player and its swipes still skip. */
    val miniPlayButton: Boolean = true,
    /** Reddit (1.7.9.2): on album, playlist and artist pages, the playing song's bars and title in the page's picture color. */
    val playingInPageColor: Boolean = false,
    /** 1.8.0: what's on the player and what's in its ⋯ menu ([PlayerParts]). */
    val parts: PlayerParts = PlayerParts(),
    /**
     * 1.8.1 (the owner's): with Crossfade on and a blend planned, the progress bar's end tapers as the song fades out and
     * the next song's bar grows in as it fades in, along the crossfade's own curve ([CrossfadeCurve.gains]).
     */
    val crossfadeShape: Boolean = false,
    /** #310 (1.8.1): the album's name under each song in Downloads (as before); off, just the artist. */
    val downloadsAlbums: Boolean = true,
    /** #289 (1.8.1): with more than one artist, each name under the player's title opens its own page (off: a menu asks which). */
    val artistLinks: Boolean = false,
    /** #283 (1.8.1): the "Now playing" background fades into the next song's cover (at "Between songs"' pace) instead of cutting. */
    val backdropFade: Boolean = false,
    /** #286 (1.8.1): what the Replay card's bars show: this year's months (as before), the last weeks or the last days. */
    val replayGraph: ReplayGraph = ReplayGraph.MONTHS,
    /** #287 (1.8.1): Replay and Rewind stories in your app font, instead of Prism's poster type. */
    val replayStoryFont: Boolean = false,
    /** #223 (1.8.2): with [coverFlight], closing the player the cover flies back into the mini player. */
    val coverFlightBack: Boolean = false,
    /** #293 (1.8.2): the buttons on a music video (fit, full-bleed, picture-in-picture, full screen) wait for a tap on it. */
    val videoButtonsHide: Boolean = false,
    /** #293 (1.8.2): over a full-bleed cover or video, smaller controls, the picture reaching further down and fading later. */
    val bleedRoomy: Boolean = false,
    /** #331 (1.8.2): each song's length in the queue. */
    val queueLengths: Boolean = false,
    /** #294, #331 (1.8.2): songs already played can be dragged among themselves too. */
    val queuePlayedMoves: Boolean = false,
    /** #294 (1.8.2): no × on each song (swipe it away, or its ⋯) and no Queue button in the bottom row while the queue's open. */
    val queueTidy: Boolean = false,
    /** #252, #326 (1.8.2): how the glass looks, and where else it goes. */
    val glass: GlassLook = GlassLook(),
    /** #338 (1.8.2): how dark [PlayerBackground.GRADIENT] gets toward the bottom (0 nearly the same color all the way, 1 black). */
    val gradientDepth: Float = 0.7f,
    /** D53 (1.8.4): Prism's lock screen takes the player's background, progress bar and accent. */
    val lockScreenPlayerLook: Boolean = false,
    /** D55 (1.8.4): album pages have their picture across the whole width too ([AppSettings.fullWidthPictures]). */
    val albumHeroCover: Boolean = false,
    /** #488, #559 (1.8.8.5): the queue's and the song lists' rows plain (as before), with thin lines, or in turn lighter. */
    val listRows: ListRows = ListRows.PLAIN,
    /** I184 (1.8.9.5, #725): the tab bar's color: as it is today, or the accent. */
    val navBarTint: NavBarTint = NavBarTint.USUAL,
)

/** I184 (1.8.9.5): the tab bar's color ([ViewLook.navBarTint]). */
enum class NavBarTint(val label: String) {
    USUAL(tr(R.string.nav_bar_tint_usual)),
    ACCENT(tr(R.string.nav_bar_tint_accent)),
}

/** I139 (1.8.9.5): what the screen is asked for ([BehaviorPrefs.screenSpeed]). PHONE is today's "Smoother scrolling" off. */
enum class ScreenSpeed(val label: String) {
    PHONE(tr(R.string.screen_speed_phone)),
    FASTEST(tr(R.string.screen_speed_fastest)),
    HZ60(tr(R.string.screen_speed_60)),
}

/** #488, #559 (1.8.8.5): how rows in the queue and in song lists are set apart. */
enum class ListRows(val label: String) { PLAIN(tr(R.string.list_rows_plain)), LINES(tr(R.string.list_rows_lines)), ALTERNATING(tr(R.string.list_rows_alternating)) }

/**
 * #252, #326 (1.8.2). [blur] and [frost] are multiples of what Prism draws, so at their defaults (1) the glass is what it
 * was in 1.8.1; [more] is off. All of it needs Android 12's blur, except that [more]'s cards and chips use no blur at all.
 */
data class GlassLook(
    /** How strongly Frosted Glass and Liquid Glass · Regular blur what's behind them. Clear's blur is fixed. */
    val blur: Float = 1f,
    /** How much of the glass's own milky or dark veil is laid over what's behind it (0 none). */
    val frost: Float = 1f,
    /** #326: the look on cards, chips, round buttons and the Undo bars too. */
    val more: Boolean = false,
) {
    companion object {
        val BLUR_RANGE = 0.3f..2f
        val FROST_RANGE = 0f..2f
    }
}

/** The Replay card's bars (#286): one for each month of this year so far, each of the last 12 weeks, or the last 14 days. */
enum class ReplayGraph(val label: String, val count: Int) {
    MONTHS(tr(R.string.replay_graph_months), 12), WEEKS(tr(R.string.replay_graph_weeks), 12), DAYS(tr(R.string.replay_graph_days), 14),
}

// 1.8.0 player editor
/**
 * A part of the player that can be hidden or shown ("What's on the player", 1.8.0). Only play / pause always stays.
 * Parts that had a switch of their own keep it ([AppSettings.shows]); the rest are kept in [PlayerParts.hidden].
 */
enum class PlayerPart(val label: String) {
    HANDLE(tr(R.string.handle_at_the_top)), FROM_ALBUM(tr(R.string.from_the_album)), COVER(tr(R.string.cover)),
    TITLE(tr(R.string.title)), ARTIST(tr(R.string.artist)), LIKE(tr(R.string.widget_like)), MENU(tr(R.string.song_menu)),
    LYRIC_LINE(tr(R.string.current_lyric)), PROGRESS(tr(R.string.progress_bar)), TIMES(tr(R.string.times)),
    QUALITY(tr(R.string.stream_quality)), BEST_PART(tr(R.string.best_part)), PREV_NEXT(tr(R.string.previous_and_next)),
    /** Shown only while Crossfade is on (Settings → Sound): the mark where the next song comes in, and the covers blending. */
    CROSSFADE_MARK(tr(R.string.crossfade_mark)), BLEND_COVERS(tr(R.string.cover_and_title_blend_too)),
    SHUFFLE_REPEAT(tr(R.string.shuffle_repeat)), VOLUME(tr(R.string.volume)), BUTTONS(tr(R.string.buttons)),
    OUTPUT(tr(R.string.output_device)), NAV_BAND(tr(R.string.band_behind_the_navigation_buttons));

    companion object {
        /** The parts with no switch of their own before 1.8.0: hidden ones are kept by name in [PlayerParts.hidden]. */
        val NEW = setOf(COVER, TITLE, ARTIST, LIKE, MENU, PROGRESS, PREV_NEXT, BUTTONS)
        /** Only on the player (and in the editor) while Crossfade is on. */
        val CROSSFADE = setOf(CROSSFADE_MARK, BLEND_COVERS)
    }
}

/** The ⋯ menu's groups, in the menu's order (1.8.0). */
enum class MenuGroup(val label: String) { SONG(tr(R.string.this_song)), LYRICS(tr(R.string.lyrics)), PLAYING(tr(R.string.playing_now)), HELP(tr(R.string.help)) }

/**
 * An action in the player's ⋯ menu (1.8.0), in its group's order. Any of them can be one of the four quick tiles or be
 * hidden ("Edit this menu"); a hidden one folds under "More" at the menu's end, never gone. "Player settings" and "Edit
 * this menu" aren't here: they always stay. [fromPlayer] actions only show while their part of the player is hidden;
 * a [foldable] one of them can still go under "More" while the player has another way to it ([menuFolds]).
 */
enum class MenuAction(val group: MenuGroup, val fromPlayer: Boolean = false, val foldable: Boolean = !fromPlayer) {
    ADD_TO_PLAYLIST(MenuGroup.SONG),
    /** 1.8.3: the listener's own tags on the song. */
    TAGS(MenuGroup.SONG),
    RADIO(MenuGroup.SONG), DOWNLOAD(MenuGroup.SONG), ALBUM(MenuGroup.SONG), ARTIST(MenuGroup.SONG),
    CREDITS(MenuGroup.SONG),
    /** #211 (1.8.2): its plays and dates. */
    DETAILS(MenuGroup.SONG),
    VERSION(MenuGroup.SONG),
    /** #305 (1.8.1): a cover of the listener's choosing for the song. */
    COVER(MenuGroup.SONG),
    NOT_FOR_ME(MenuGroup.SONG),
    SING(MenuGroup.LYRICS), LYRICS_SOURCE(MenuGroup.LYRICS), LYRICS_TIMING(MenuGroup.LYRICS), SYNC_LYRICS(MenuGroup.LYRICS),
    SHARE_LYRICS_LRCLIB(MenuGroup.LYRICS), REPORT_WRONG_LYRICS(MenuGroup.LYRICS), TRANSLATE(MenuGroup.LYRICS),
    ROMANIZE(MenuGroup.LYRICS), LYRICS_AGAIN(MenuGroup.LYRICS), LYRICS_INTO_FILE(MenuGroup.LYRICS),
    /** 1.8.9.5 (L1): "Lyrics on music videos", on or off, shown while a music video plays. */
    LYRICS_ON_VIDEOS(MenuGroup.LYRICS),
    /** #345: "Show lyrics" can be folded away while the current lyric (or a cover gesture) opens them too. */
    OPEN_LYRICS(MenuGroup.PLAYING, true, foldable = true), OPEN_QUEUE(MenuGroup.PLAYING, true), VIDEO_SWITCH(MenuGroup.PLAYING, true),
    PREVIOUS(MenuGroup.PLAYING, true), NEXT(MenuGroup.PLAYING, true), DJ(MenuGroup.PLAYING, true), EQUALIZER(MenuGroup.PLAYING, true),
    SLEEP(MenuGroup.PLAYING), SPEED_PITCH(MenuGroup.PLAYING), OUTPUT(MenuGroup.PLAYING), IMMERSIVE(MenuGroup.PLAYING),
    VIDEO_DOWNLOAD(MenuGroup.PLAYING), LISTEN_TOGETHER(MenuGroup.PLAYING), BEST_PART(MenuGroup.PLAYING),
    /** 1.8.7.6: "Spotify canvas" for this song, on or off: Spotify's own loop, apart from the animated cover and Prism Canvas. */
    SPOTIFY_CANVAS(MenuGroup.PLAYING),
    /** "Animated cover" for this song, on or off (names are stored). */
    ANIMATED_COVER(MenuGroup.PLAYING),
    /** 1.8.6: "Canvas" for this song, on or off: its loop from the music video, apart from its animated cover. */
    CANVAS(MenuGroup.PLAYING),
    /** 1.8.6 Canvas, for one song: another part of its video's loop, which source it uses, and "Not this video". */
    CANVAS_PART(MenuGroup.PLAYING),
    /** Which video the song's loop is cut from, picked by the listener (owner, 2026-11-13: as a song has "Play a different version"). */
    CANVAS_VIDEO(MenuGroup.PLAYING),
    CANVAS_USE(MenuGroup.PLAYING), CANVAS_NOT_THIS_VIDEO(MenuGroup.PLAYING),
    SAVE_ANIMATED_COVER(MenuGroup.PLAYING),
    STATS(MenuGroup.HELP), MARK_STUTTER(MenuGroup.HELP);

    companion object {
        /** The tiles as the menu always had them. */
        val DEFAULT_TILES = listOf(RADIO, DOWNLOAD, ADD_TO_PLAYLIST, SLEEP)
        const val MAX_TILES = 4
    }
}

/**
 * What's on the player and in its ⋯ menu (1.8.0), in one value (AppSettings is at its slot limit). Every default is the
 * player and the menu as 1.7.9 had them. The menu's choices aren't part of a Look.
 */
data class PlayerParts(
    /** Hidden parts of [PlayerPart.NEW] (the others keep their own switches). */
    val hidden: Set<PlayerPart> = emptySet(),
    /** Menu actions folded under "More". */
    val menuHidden: Set<MenuAction> = emptySet(),
    /** The quick tiles, in order (up to [MenuAction.MAX_TILES]). */
    val menuTiles: List<MenuAction> = MenuAction.DEFAULT_TILES,
)

/** Whether [part] is on the player (each part that had its own switch still reads it). */
fun AppSettings.shows(part: PlayerPart): Boolean = when (part) {
    PlayerPart.HANDLE -> player.handle
    PlayerPart.FROM_ALBUM -> showPlayingFrom
    PlayerPart.LYRIC_LINE -> lyrics.onPlayer
    PlayerPart.TIMES -> player.times != PlayerTimes.NONE
    PlayerPart.QUALITY -> showQuality
    PlayerPart.BEST_PART -> bestPartButton
    PlayerPart.SHUFFLE_REPEAT -> player.shuffleRepeat
    // With Prism's own volume the slider is the only way to change it: shown whatever a Look says (a Look applied
    // after picking it could hide it, and then it couldn't be brought back: canHide below).
    PlayerPart.VOLUME -> !hideVolumeBar || volumeControl == VolumeControl.PRISM
    PlayerPart.OUTPUT -> showOutputDevice
    PlayerPart.NAV_BAND -> player.navBand
    PlayerPart.CROSSFADE_MARK -> view.crossfadeMark
    PlayerPart.BLEND_COVERS -> view.blendCovers
    else -> part !in view.parts.hidden
}

/** Prism's own volume (#116) has no buttons of its own: its slider stays while it's picked. */
fun AppSettings.canHide(part: PlayerPart): Boolean = !(part == PlayerPart.VOLUME && volumeControl == VolumeControl.PRISM)

/**
 * The ⋯ button shows unless hidden, and even then while nothing else on the player opens the menu: a long press on the
 * title or the artist does while either shows, and a gesture set to the song menu does.
 */
fun AppSettings.showsMenuButton(wide: Boolean = false): Boolean = shows(PlayerPart.MENU) ||
    (!shows(PlayerPart.TITLE) && !shows(PlayerPart.ARTIST) &&
        // The wide player's cover (a tablet, a phone on its side) only seeks and skips: no gesture opens the menu there.
        (wide || PlayerGesture.MENU !in listOf(gestures.coverTap, gestures.coverSwipeLeft, gestures.coverSwipeRight, gestures.coverSwipeUp, gestures.coverDoubleTap, gestures.coverLongPress)))

/** The player's cover is drawn: shown, or (hidden) once it's shrinking into the header over the lyrics or the queue. */
fun AppSettings.drawsCover(collapsedPastHalf: Boolean): Boolean = shows(PlayerPart.COVER) || collapsedPastHalf

/**
 * A podcast episode's ⋯ menu gets what its hidden parts did too: with the row hidden, the queue (the episode keeps its
 * back / ahead skips whatever previous & next are set to, and its speed is in the menu already).
 */
fun AppSettings.episodeMenuFromPlayer(): List<MenuAction> = listOfNotNull(MenuAction.OPEN_QUEUE.takeIf { !shows(PlayerPart.BUTTONS) })

/** The bottom row's buttons as they show on the player (none while the row is hidden). */
fun AppSettings.rowButtons(): List<PlayerButton> =
    if (!shows(PlayerPart.BUTTONS)) emptyList() else player.buttons.filter { it != PlayerButton.VIDEO || showVideoSwitch }

/**
 * The ⋯ menu's [MenuAction.fromPlayer] actions: what the player no longer shows, so hiding never takes a feature away.
 * (Shuffle and repeat live in the queue, which is either on the row or here.)
 */
fun AppSettings.menuFromPlayer(): List<MenuAction> {
    val row = rowButtons()
    return listOfNotNull(
        MenuAction.OPEN_LYRICS.takeIf { PlayerButton.LYRICS !in row },
        MenuAction.OPEN_QUEUE.takeIf { PlayerButton.QUEUE !in row },
        MenuAction.VIDEO_SWITCH.takeIf { PlayerButton.VIDEO !in row && showVideoSwitch },
        MenuAction.PREVIOUS.takeIf { !shows(PlayerPart.PREV_NEXT) },
        MenuAction.NEXT.takeIf { !shows(PlayerPart.PREV_NEXT) },
        MenuAction.DJ.takeIf { PlayerButton.DJ in player.buttons && PlayerButton.DJ !in row },
        MenuAction.EQUALIZER.takeIf { PlayerButton.EQUALIZER in player.buttons && PlayerButton.EQUALIZER !in row },
    )
}

/**
 * #345: the player opens its lyrics without the menu's "Show lyrics": a tap on the current lyric, a swipe up on the
 * controls ("Swipe up for the queue"), or a gesture on the cover (while the cover's there, or gestures work anywhere).
 */
fun AppSettings.lyricsElsewhere(): Boolean = shows(PlayerPart.LYRIC_LINE) || behavior.panelSwipes ||
    ((shows(PlayerPart.COVER) || behavior.gesturesEverywhere) &&
        PlayerGesture.LYRICS in listOf(gestures.coverTap, gestures.coverSwipeLeft, gestures.coverSwipeRight, gestures.coverSwipeUp, gestures.coverDoubleTap, gestures.coverLongPress))

/**
 * The [MenuAction.fromPlayer] actions the listener may fold under "More" now (#345): "Show lyrics" while the lyrics are
 * reachable another way ([lyricsElsewhere]); while it's the only way, it stays in the menu whatever was picked.
 */
fun AppSettings.menuFolds(): Set<MenuAction> = setOfNotNull(MenuAction.OPEN_LYRICS.takeIf { lyricsElsewhere() })

/** The ⋯ menu laid out (1.8.0): the quick tiles, each group's shown actions, and the hidden ones folded under "More". */
data class MenuLayout(val tiles: List<MenuAction>, val groups: List<Pair<MenuGroup, List<MenuAction>>>, val more: List<MenuAction>)

/**
 * [available]: the actions this song has (a file on the phone has no radio…), in any order. [folds]: the actions from
 * the player that may be folded away now ([menuFolds]).
 */
fun PlayerParts.menuLayout(available: Collection<MenuAction>, folds: Set<MenuAction> = emptySet()): MenuLayout {
    val here = available.toSet()
    val tiles = menuTiles.filter { it in here }.distinct().take(MenuAction.MAX_TILES)
    // An action from the player isn't folded away (it's there because its part is hidden), unless the player has
    // another way to it (#345).
    fun folds(a: MenuAction) = (!a.fromPlayer || a in folds) && a in menuHidden
    val rest = MenuAction.entries.filter { it in here && it !in tiles }
    return MenuLayout(
        tiles,
        MenuGroup.entries.map { g -> g to rest.filter { it.group == g && !folds(it) } }.filter { it.second.isNotEmpty() },
        rest.filter(::folds),
    )
}

/**
 * How music sounds, added in 1.7.8 (A1–A5, R12; not part of a Look). Nested (see [ShapeLook]). Every default keeps
 * 1.7.7's sound.
 */
data class SoundPrefs(
    /** How the two songs' volumes cross in a crossfade (A1). */
    val crossfadeCurve: CrossfadeCurve = CrossfadeCurve.EQUAL_POWER,
    /** Normalize volume's level, in LUFS (A2). */
    val normalizeTarget: Int = -14,
    /** An album playing through keeps its own song-to-song levels: one level for the whole album (A2). */
    val normalizeAlbums: Boolean = false,
    /** Songs' speed each time Prism starts (A4, R12): 0.5–2. */
    val musicSpeed: Float = 1f,
    /** Songs' pitch each time Prism starts, in semitones (A4, R12): −12 … +12. */
    val musicPitch: Int = 0,
    /** Skip silence in podcast episodes (A4); [AppSettings.skipSilence] is for songs. */
    val skipSilenceEpisodes: Boolean = false,
    /** The sleep timer fades the music out over this many seconds before it pauses (A5); 0 stops at once. */
    val sleepFadeSeconds: Int = 0,
    /** Pausing and playing fade the sound out and in over a moment instead of cutting (A5). */
    val pauseFade: Boolean = false,
    /**
     * #314 (1.8.1): your own MP3/AAC/Ogg files on the phone that match songs play in place of the stream and show in
     * Downloads ("Use your own song files"). Off by default; doesn't need lossless playback.
     */
    val ownLossyFiles: Boolean = false,
    /**
     * 1.8.8 (#481, plan-mix §2): "Blend when I skip". Next, Previous and a tap in the queue blend into the chosen song over
     * 1.5 s instead of cutting, and a new queue fades out over 200 ms. Off by default; works with Crossfade off too.
     */
    val skipBlend: Boolean = false,
    /** I103 (1.8.9.5, D4): "Compatible equalizer", the plain 5-band Equalizer in place of DynamicsProcessing. Off by default. */
    val eqCompatible: Boolean = false,
)

/** The longest fixed crossfade, in seconds (#351; it was 12). [com.prism.music.playback.MixEngine] and its tail player are good for it. */
const val MAX_CROSSFADE_SECONDS = 30

/** How a crossfade's two volumes cross (1.7.8, A1). */
enum class CrossfadeCurve(val label: String, val detail: String) {
    EQUAL_POWER(tr(R.string.smooth), tr(R.string.equal_power_the_loudness_holds_all)),
    LINEAR(tr(R.string.straight), tr(R.string.one_goes_down_as_the_other)),
    S_CURVE(tr(R.string.gentle), tr(R.string.slow_at_both_ends_quicker_in)),
    DJ_CUT(tr(R.string.dj_cut), tr(R.string.both_play_at_full_then_a));

    /** The (incoming, outgoing) volumes at [p] (0 … 1) of the way through the blend. */
    fun gains(p: Float): Pair<Float, Float> {
        val x = p.coerceIn(0f, 1f)
        return when (this) {
            EQUAL_POWER -> kotlin.math.sin(x * Math.PI / 2).toFloat() to kotlin.math.cos(x * Math.PI / 2).toFloat()
            LINEAR -> x to 1f - x
            S_CURVE -> (x * x * (3 - 2 * x)).let { it to 1f - it }
            DJ_CUT -> ((x - 0.42f) / 0.16f).coerceIn(0f, 1f).let {
                kotlin.math.sin(it * Math.PI / 2).toFloat() to kotlin.math.cos(it * Math.PI / 2).toFloat()
            }
        }
    }
}

/** Normalize volume's levels (A2): the loudness each one brings songs to. */
val NORMALIZE_TARGETS = listOf(-8 to tr(R.string.loud), -11 to tr(R.string.louder), -14 to tr(R.string.standard), -16 to tr(R.string.quieter), -23 to tr(R.string.broadcast))

/** The player's controls over the lyrics and the queue (1.7.8). */
enum class PanelPlayer(val label: String, val detail: String) {
    AUTO_HIDE(tr(R.string.hide_after_a_moment), tr(R.string.as_now_they_come_back_when)),
    ALWAYS(tr(R.string.always_shown), tr(R.string.the_controls_stay_under_the_lyrics)),
    HIDDEN(tr(R.string.full_screen), tr(R.string.lyrics_and_the_queue_get_the)),
    /** #230 (1.7.9.2): the controls stay, smaller (progress, play and the buttons), so they're less in the way of scrolling. */
    SMALL(tr(R.string.small), tr(R.string.progress_play_and_the_buttons_stay_smaller)),
}

/** Full-bleed artwork's fit (1.7.8, #175). */
enum class BleedFit(val label: String) { FILL(tr(R.string.fill_the_screen)), FIT(tr(R.string.whole_cover)) }

/** How much room rows and sections get. */
enum class UiDensity(val label: String, val scale: Float) { COMPACT(tr(R.string.compact), 0.7f), COMFORTABLE(tr(R.string.comfortable), 1f), ROOMY(tr(R.string.roomy), 1.3f) }

/** The big page titles (Library, Replay, Settings…). */
enum class TitleSize(val label: String) { LARGE(tr(R.string.large)), MEDIUM(tr(R.string.medium)), SMALL(tr(R.string.small)) }

/** Width of album / playlist cards in carousels. */
enum class CardSize(val label: String, val widthDp: Int) { SMALL(tr(R.string.small), 124), MEDIUM(tr(R.string.medium), 152), LARGE(tr(R.string.large), 184) }

enum class NavBarStyle(val label: String) { FLOATING(tr(R.string.floating)), DOCKED(tr(R.string.docked)), MINIMAL(tr(R.string.minimal)) }
enum class NavLabels(val label: String) { ALWAYS(tr(R.string.always)), SELECTED(tr(R.string.selected)), NEVER(tr(R.string.never)), WORDS(tr(R.string.words_only)) }

/** A tab's own name as kept: one line, no separators, short enough for the bar. */
fun cleanTabName(name: String) = name.replace(Regex("[|=\\n\\r]"), " ").trim().take(18)

/** "HOME=Start|LIBRARY=Mine": tabs given their own names (a shared Look's are cleaned the same way). */
fun parseTabNames(v: String): Map<NavTab, String> = v.split('|').mapNotNull { part ->
    val tab = NavTab.entries.firstOrNull { it.name == part.substringBefore('=') } ?: return@mapNotNull null
    cleanTabName(part.substringAfter('=', "")).takeIf { it.isNotEmpty() }?.let { tab to it }
}.toMap()
/** The tab bar's height (1.7.6): its floating, docked and minimal heights. */
enum class NavBarSize(val label: String, val floating: Int, val docked: Int, val minimal: Int) {
    COMPACT(tr(R.string.compact), 56, 54, 48), STANDARD(tr(R.string.standard), 64, 60, 54), TALL(tr(R.string.tall), 72, 68, 60),
}
/** What's behind the tabs (1.7.6): the glass as it is, lighter so the page shows through, or solid. */
enum class NavBarFill(val label: String) { GLASS(tr(R.string.as_the_glass)), LIGHT(tr(R.string.see_through)), SOLID(tr(R.string.solid)) }

/** Tabs the bottom bar can hold. */
/** The sections along the top of Local files, in the order the listener picked (#29). */
enum class LocalSection(val label: String) {
    SONGS(tr(R.string.songs)), FAVOURITES(tr(R.string.favorites)), ARTISTS(tr(R.string.artists)), ALBUMS(tr(R.string.albums)),
    ADDED_SONGS(tr(R.string.recently_added)), ADDED_ALBUMS(tr(R.string.added_albums)), DOWNLOADS(tr(R.string.downloads)),
}

enum class NavTab(val label: String) {
    HOME(tr(R.string.home)), SEARCH(tr(R.string.search)), LIBRARY(tr(R.string.library)), REPLAY(tr(R.string.replay_2)), SETTINGS(tr(R.string.settings)), LOCAL(tr(R.string.local_files)),
    // 1.7.6: any of these pages as a tab too.
    DOWNLOADS(tr(R.string.downloads)), LIKED(tr(R.string.liked_songs)), PODCASTS(tr(R.string.podcasts));

    companion object {
        /** The most tabs the bar holds (labels still fit on a phone). */
        const val MAX = 6
    }
}

enum class MiniPlayerStyle(val label: String) { CARD(tr(R.string.card)), SLIM(tr(R.string.slim)), PILL(tr(R.string.pill)) }
enum class MiniProgress(val label: String) { LINE(tr(R.string.line)), FILL(tr(R.string.fill)), NONE(tr(R.string.none)) }

/** What's behind the full player. */
enum class PlayerBackground(val label: String) {
    MESH(tr(R.string.color_mesh)), BLUR(tr(R.string.blurred_cover)),
    /** The background picked for Home in Appearance → Backgrounds, in its dark version. */
    APPEARANCE(tr(R.string.your_background)),
    THEME(tr(R.string.theme)), BLACK(tr(R.string.black)),
    /**
     * #320 (1.8.1): a white player, its type and controls dark (for the light theme; the lyrics and the queue keep their
     * dark blurred cover). Only when picked.
     */
    WHITE(tr(R.string.white)),
    /**
     * #232, #338 (1.8.2): the cover's own colors as a solid gradient, nothing blurred, deepening down the screen
     * ([ViewLook.gradientDepth]). Only when picked.
     */
    GRADIENT(tr(R.string.cover_gradient)),
    /**
     * I125 (#682, 1.8.9.5): the cover's main color in lighter and darker shades, nothing blurred, deepening down the
     * screen ([ViewLook.gradientDepth]). Only when picked.
     */
    ONE_COLOR(tr(R.string.one_color)),
    /** I272 (#797): [BLACK] while the phone is in dark mode, [WHITE] in light mode ([resolve]). Only when picked. */
    FOLLOW_PHONE(tr(R.string.follow_the_phone));

    /** What is drawn: [FOLLOW_PHONE] becomes Black or White by the phone's mode; every other pick is itself. */
    fun resolve(phoneDark: Boolean): PlayerBackground = if (this == FOLLOW_PHONE) (if (phoneDark) BLACK else WHITE) else this
}
enum class TransportStyle(val label: String) { GLYPHS(tr(R.string.classic)), BUTTON(tr(R.string.transport_filled_play)), OUTLINE(tr(R.string.rings)) }
/** How wide the player's cover is: [extra] is how far it reaches into each side margin. */
enum class CoverSize(val label: String, val extra: Float) { STANDARD(tr(R.string.standard), 0f), LARGE(tr(R.string.large), 18f), FULL(tr(R.string.full_width), 30f) }
/** Immersive mode's cover: [zoom] 1 fills the screen (its sides cut off), 0 shows all of it across the width. */
/** How much of the queue is loaded ahead while a song plays: the next song's first seconds, or whole songs. */
enum class Preload(val label: String, val songs: Int) { START(tr(R.string.next_song_s_start), 0), NEXT(tr(R.string.next_song), 1), NEXT3(tr(R.string.next_3_songs), 3) }

/** Where immersive mode's lyrics go: a line at a time high, in the middle or low on the screen, or all of them over it. */
enum class ImmersiveLyrics(val label: String) { HIGH(tr(R.string.high)), MIDDLE(tr(R.string.middle)), LOW(tr(R.string.low)), FULL(tr(R.string.full_screen)) }
enum class ImmersiveArt(val label: String, val zoom: Float) { FILL(tr(R.string.fill_the_screen), 1f), ZOOMED(tr(R.string.zoomed_out), 0.4f), WHOLE(tr(R.string.whole_cover), 0f) }
/** [WAVE] (1.7.4): the song's own loudness, drawn from its scan, as the bar (a plain line until the song's been scanned). */
enum class ScrubberStyle(val label: String) {
    HAIRLINE(tr(R.string.hairline)), BOLD(tr(R.string.bold)), THUMB(tr(R.string.thumb)), WAVE(tr(R.string.waveform)),
    /** A filled bar and knob with thin strands flowing over the played part (#151, after One UI's; 1.7.7). */
    RIBBONS(tr(R.string.ribbons)),
}

// ---------------------------------------------------------------------------- The player, your way (1.7.4)

/** How the player is laid out: presets that reuse the same pieces (cover, deck, lyrics), each still tweakable. */
enum class PlayerLayout(val label: String, val note: String) {
    STANDARD(tr(R.string.standard), tr(R.string.the_cover_then_everything_under_it)),
    COVER(tr(R.string.cover), tr(R.string.a_big_cover_tap_it_for)),
    LYRICS(tr(R.string.lyrics), tr(R.string.opens_on_the_lyrics_a_small)),
    MINIMAL(tr(R.string.minimal), tr(R.string.the_title_and_play_gestures_do)),
    VINYL(tr(R.string.vinyl), tr(R.string.the_cover_as_a_record_s)),
    CASSETTE(tr(R.string.cassette), tr(R.string.the_cover_on_a_tape_whose)),
}

/** The knob at the progress bar's playhead ([AUTO]: a dot with the Thumb style, none with the others). */
enum class ScrubberThumb(val label: String) { AUTO(tr(R.string.with_the_style)), NONE(tr(R.string.none)), DOT(tr(R.string.dot)), LINE(tr(R.string.line)), RING(tr(R.string.ring)) }

/** How the visualizer moves with the music (1.7.4). */
enum class VisualizerStyle(val label: String, val note: String) {
    OFF(tr(R.string.off), tr(R.string.nothing_moves_with_the_music)),
    BARS(tr(R.string.bars), tr(R.string.along_the_bottom_of_the_player)),
    WAVE(tr(R.string.wave), tr(R.string.a_soft_wave_behind_the_title)),
    RING(tr(R.string.ring), tr(R.string.around_the_cover)),
    PULSE(tr(R.string.pulse), tr(R.string.the_progress_bar_pulses_with_the)),
    GLOW(tr(R.string.glow), tr(R.string.the_background_breathes_with_the_music)),
}

/** The parts under the player's title, in the order the listener arranged them. */
enum class DeckPart(val label: String) { STRIP(tr(R.string.current_lyric)), SCRUBBER(tr(R.string.progress_bar)), TRANSPORT(tr(R.string.controls)), VOLUME(tr(R.string.volume)), BUTTONS(tr(R.string.buttons)) }

/** What a button in the player's bottom row does: the listener picks three to six, in order. */
enum class PlayerButton(val label: String) {
    LYRICS(tr(R.string.lyrics)), VIDEO(tr(R.string.video)), QUEUE(tr(R.string.up_next)), OUTPUT(tr(R.string.play_on)), SLEEP(tr(R.string.sleep_timer)), LIKE(tr(R.string.widget_like)),
    DISLIKE(tr(R.string.not_for_me)), ADD_TO_PLAYLIST(tr(R.string.add_to_playlist)), SHARE(tr(R.string.share)), SING(tr(R.string.sing)), DJ(tr(R.string.dj_mode)),
    EQUALIZER(tr(R.string.equalizer)), DOWNLOAD(tr(R.string.download)), RADIO(tr(R.string.start_radio)), SPEED(tr(R.string.speed));

    companion object {
        /** As 1.7 had it: lyrics, the music video and the queue. */
        val DEFAULT = listOf(LYRICS, VIDEO, QUEUE)
        const val MIN = 3
        const val MAX = 6
    }
}

/**
 * The buttons beside previous / play / next in the media session, in order: the phone's notification and lock screen
 * show the first two, Android Auto and other controllers show them all.
 */
enum class SessionButton(val label: String) {
    LIKE(tr(R.string.widget_like)), SHUFFLE(tr(R.string.shuffle)), REPEAT(tr(R.string.repeat)), CAR_LYRICS(tr(R.string.lyrics)), RADIO(tr(R.string.start_radio)),
    DISLIKE(tr(R.string.not_for_me)), BACK_10(tr(R.string.back_10_s)), AHEAD_30(tr(R.string.ahead_30_s));

    companion object {
        /** As 1.7 had them (like and shuffle beside play on the phone). */
        val DEFAULT = listOf(LIKE, SHUFFLE, REPEAT, CAR_LYRICS, RADIO, DISLIKE)
    }
}

/** The progress bar's color. */
enum class ScrubberColor(val label: String) { SPECTRUM(tr(R.string.your_light)), ACCENT(tr(R.string.accent)), WHITE(tr(R.string.white)), COVER(tr(R.string.from_the_cover)) }

// ---------------------------------------------------------------------------- Lyrics, your way (1.7.5)

/** How the line being sung is drawn. [PRISM] is the lyrics as 1.7 drew them. */
enum class LyricsStyle(val label: String, val note: String) {
    PRISM(tr(R.string.prism_s_own), tr(R.string.each_word_grows_bolder_as_it)),
    KARAOKE(tr(R.string.classic_karaoke), tr(R.string.color_fills_the_words_as_they)),
    CARD(tr(R.string.bold_card), tr(R.string.big_bold_lines_on_the_cover)),
    GLOW(tr(R.string.glow), tr(R.string.the_sung_words_glow)),
    TYPEWRITER(tr(R.string.typewriter), tr(R.string.words_appear_as_they_re_sung)),
    CALM(tr(R.string.calm), tr(R.string.no_animation_the_line_simply_brightens)),
}

/** What the player's volume slider changes (#116): the phone's media volume (as before), or Prism's own. */
enum class VolumeControl(val label: String) { PHONE(tr(R.string.the_phone_s_volume)), PRISM(tr(R.string.prism_s_own_volume)) }

/** A color for lyrics: white, your light, the accent, the cover's, or one of your own. */
enum class LyricsColor(val label: String) { WHITE(tr(R.string.white)), SPECTRUM(tr(R.string.your_light)), ACCENT(tr(R.string.accent)), COVER(tr(R.string.from_the_cover)), CUSTOM(tr(R.string.your_color)) }

/** How heavy the lyrics are; the sung word grows two steps bolder (Prism and Bold card). [LIGHT] as 1.7. */
enum class LyricsWeight(val label: String, val weight: Int) { THIN(tr(R.string.thin), 200), LIGHT(tr(R.string.light), 300), REGULAR(tr(R.string.regular), 400), MEDIUM(tr(R.string.medium), 500), BOLD(tr(R.string.bold), 700) }

/** Where the line being sung settles on the lyrics page ([fraction] of the way down). [TOP] as 1.7. */
enum class LyricsPosition(val label: String, val note: String, val fraction: Float) {
    TOP(tr(R.string.near_the_top), tr(R.string.the_most_lines_ahead_show), 0f),
    THIRD(tr(R.string.a_third_down), tr(R.string.a_few_sung_lines_stay_in), 0.28f),
    MIDDLE(tr(R.string.in_the_middle), tr(R.string.centered_as_on_a_lyric_sheet), 0.42f),
}

/** How many of the lines to come show on the lyrics page. [ALL] as 1.7. */
enum class LyricsAhead(val label: String, val lines: Int) { ALL(tr(R.string.all), Int.MAX_VALUE), THREE(tr(R.string.three), 3), ONE(tr(R.string.one), 1), NONE(tr(R.string.none), 0) }

/** Where a translation or romanized line goes. */
enum class LyricsExtraPlace(val label: String) { BELOW(tr(R.string.under_the_line)), ABOVE(tr(R.string.over_the_line)) }

/**
 * What's behind the lyrics: on the lyrics page [PLAYER] is the player's own background (as 1.7), in immersive mode it's
 * the cover filling the screen (as 1.7).
 */
enum class LyricsBackground(val label: String, val note: String) {
    PLAYER(tr(R.string.as_now), tr(R.string.the_player_s_background_or_the)),
    DARK(tr(R.string.plain_dark), tr(R.string.nothing_but_the_words)),
    BLUR(tr(R.string.blurred_cover), tr(R.string.the_cover_soft_and_dimmed)),
    CANVAS(tr(R.string.animated_cover), tr(R.string.the_song_s_moving_cover_when)),
    COVER_COLOR(tr(R.string.the_cover_s_color), tr(R.string.one_color_taken_from_the_cover)),
    COLOR(tr(R.string.your_colors), tr(R.string.a_color_or_two_as_a)),
}
enum class PlayerTitleAlign(val label: String) { START(tr(R.string.left)), CENTER(tr(R.string.centered)) }
enum class PlayerTitleSize(val label: String, val scale: Float) { SMALL(tr(R.string.small), 0.82f), MEDIUM(tr(R.string.medium), 1f), LARGE(tr(R.string.large), 1.2f) }
/** The times under the progress bar. */
enum class PlayerTimes(val label: String) { BOTH(tr(R.string.player_times_both)),ELAPSED(tr(R.string.elapsed)), LEFT(tr(R.string.time_left)), NONE(tr(R.string.none)) }

/** What a gesture on the player's cover (or the mini player) does. */
enum class PlayerGesture(val label: String) {
    NEXT(tr(R.string.next_song)), PREVIOUS(tr(R.string.previous_song)), SEEK_BACK(tr(R.string.back_10_s)), SEEK_AHEAD(tr(R.string.ahead_10_s)),
    /** Double tap only: the cover's left half goes back, its right half ahead (#79). */
    SEEK_SIDES(tr(R.string.seek_by_side)),
    PLAY_PAUSE(tr(R.string.play_pause_2)), LIKE(tr(R.string.widget_like)), QUEUE(tr(R.string.up_next)), LYRICS(tr(R.string.lyrics)),
    FULL_BLEED(tr(R.string.edge_to_edge_cover)), IMMERSIVE(tr(R.string.immersive_mode)),
    SLEEP(tr(R.string.sleep_timer)), VIDEO(tr(R.string.video)),
    SING(tr(R.string.sing)), MENU(tr(R.string.song_menu)), STOP(tr(R.string.stop)),
    /** Mini player only (#149, 1.7.7): what a tap does, for swiping up. */
    OPEN(tr(R.string.open_the_player)),
    NONE(tr(R.string.nothing));

    companion object {
        /** The choices offered for a gesture ([double]: double tap, which also has [SEEK_SIDES]; [mini]: the mini player). */
        fun choices(double: Boolean = false, mini: Boolean = false): List<PlayerGesture> = entries.filter {
            when (it) {
                SEEK_SIDES -> double
                STOP, OPEN -> mini
                LYRICS, FULL_BLEED, IMMERSIVE, VIDEO, SING -> !mini
                else -> true
            }
        }
    }
}
enum class LyricsAlign(val label: String) { START(tr(R.string.left)), CENTER(tr(R.string.center)) }
/** Lyrics in a script the listener can't read, in Latin letters too: under each line, or in its place. */
enum class RomanizeMode(val label: String) { OFF(tr(R.string.off)), UNDER(tr(R.string.under_each_line)), INSTEAD(tr(R.string.instead)) }
enum class LibraryView(val label: String) { GRID(tr(R.string.grid)), LIST(tr(R.string.list)) }
/** The top of Home (1.7.6): the greeting as before, only its buttons, or the greeting over a picture. */
enum class HomeHeader(val label: String, val note: String) {
    GREETING(tr(R.string.greeting), tr(R.string.the_date_and_a_hello_as)),
    NONE(tr(R.string.just_the_buttons), tr(R.string.no_greeting_home_starts_with_its)),
    PICTURE(tr(R.string.a_picture), tr(R.string.your_photo_or_a_design_behind)),
    NOW_PLAYING(tr(R.string.widget_now_playing), tr(R.string.the_playing_cover_frosted_behind_it)),
}
enum class HomeHeaderHeight(val label: String, val dp: Int) { SHORT(tr(R.string.short_text), 200), MEDIUM(tr(R.string.medium), 260), TALL(tr(R.string.tall), 340) }

/** What Search shows before you type (1.7.6), in the listener's order; the ones left out are hidden. */
enum class SearchSection(val label: String) {
    // The shortcut tiles (Recognize, Find by lyrics, Podcasts, Your files) went before release: the search box has
    // Recognize, a line of lyrics finds its song, and podcasts and your files are searched with everything else.
    RECENT(tr(R.string.recent)), ARTISTS(tr(R.string.your_artists)), MOODS(tr(R.string.moods_genres)),
    /** One line leading to the Explore page (1.8.2). A list arranged before it came doesn't have it; Arrange offers it. */
    EXPLORE(tr(R.string.explore));

    companion object {
        fun parse(v: String?): List<SearchSection> =
            v?.split(',')?.mapNotNull { n -> entries.firstOrNull { it.name == n } }?.distinct()?.takeIf { it.isNotEmpty() } ?: entries.toList()
    }
}

/** Covers across Library's grid: Auto fits as many as the width allows (as before 1.7.6). */
enum class LibraryColumns(val label: String, val count: Int) { AUTO(tr(R.string.auto), 0), TWO("2", 2), THREE("3", 3), FOUR("4", 4) }

/** "PLAYLISTS=GRID|ALBUMS=LIST": Library tabs shown their own way. */
fun parseLibraryViews(v: String): Map<String, LibraryView> = v.split('|').mapNotNull { part ->
    val tab = part.substringBefore('=').takeIf { it in setOf("PLAYLISTS", "ALBUMS", "ARTISTS") } ?: return@mapNotNull null
    LibraryView.entries.firstOrNull { it.name == part.substringAfter('=', "") }?.let { tab to it }
}.toMap()
/** The tiles at the top of Library's Playlists tab (Reddit 1.7: "let me reorder or hide them"); shown in the order kept. */
enum class LibraryTile(val label: String) {
    LIKED(tr(R.string.liked_songs)), DOWNLOADS(tr(R.string.downloads)), LOCAL(tr(R.string.local_files)), REPLAY(tr(R.string.replay_2)),
    /** Library's own History tab as a tile (#136, 1.7.7); not shown until ticked. */
    HISTORY(tr(R.string.history)), PODCASTS(tr(R.string.podcasts)),
    TOGETHER(tr(R.string.listen_together)), BLEND(tr(R.string.blend)), RECOGNIZED(tr(R.string.recognized)), NEW_PLAYLIST(tr(R.string.new_playlist)), IMPORT(tr(R.string.import_playlists)),
    /** The account's uploads (#332, 1.8.2): only for an account that has some, added once when Prism finds them ([withUploads]). */
    UPLOADS(tr(R.string.uploads)),
    /** Songs in the song cache whole (#159, 1.8.2); not shown until ticked. */
    SAVED(tr(R.string.saved_while_playing)),
    /** #565 (1.8.8.5): Library's Artists tab as a tile, shown only when there are artists; not shown until ticked. */
    ARTISTS(tr(R.string.your_artists));

    companion object {
        /** A new install's tiles: all but those added later, so nobody's Library changes on its own. */
        val initial = entries - HISTORY - UPLOADS - SAVED - ARTISTS

        /** What the tile editor offers: Uploads only to an account that has some. */
        fun offered(hasUploads: Boolean) = if (hasUploads) entries else entries - UPLOADS

        /** [tiles] with Uploads, after Local files (or Downloads, or Liked songs) when those are shown; last otherwise. */
        fun withUploads(tiles: List<LibraryTile>): List<LibraryTile> {
            if (UPLOADS in tiles) return tiles
            val after = listOf(LOCAL, DOWNLOADS, LIKED).firstOrNull { it in tiles } ?: return tiles + UPLOADS
            return tiles.toMutableList().apply { add(indexOf(after) + 1, UPLOADS) }
        }
    }
}

@Serializable
data class HomeSectionConfig(
    val key: String,
    val title: String,
    val visible: Boolean = true,
    val style: SectionStyle = SectionStyle.CAROUSEL,
    /** The listener's own name for it (1.7.6); null keeps its own. */
    val name: String? = null,
    /** A pinned album's, playlist's or artist's picture (1.7.6), for Customize Home's list. */
    val art: String? = null,
    /** A pinned album or playlist as one tile (cover, name, play) in place of its songs (1.8.3, D48). Off by default. */
    val tile: Boolean = false,
) {
    /** What Home calls it: the listener's name for it, else [default] (or its own title). */
    fun titled(default: String = title) = name ?: default
}

@Serializable
data class EqSettings(
    val enabled: Boolean = false,
    val preset: String = "Flat",
    /** Gains in dB for the 10 ISO bands (31Hz .. 16kHz). */
    val bands: List<Float> = List(10) { 0f },
    val bassBoost: Int = 0,      // 0..1000
    val virtualizer: Int = 0,    // 0..1000
    val loudnessGainMb: Int = 0, // millibels
    val preampDb: Float = 0f,
)

object HomeSections {
    const val GREETING = "local:greeting"
    const val QUICK_PICKS = "local:quick_picks"
    const val RECENT = "local:recent"
    const val LIKED = "local:liked"
    const val DOWNLOADS = "local:downloads"
    const val REPLAY = "local:replay"
    const val GENRES = "local:genres"
    /** YouTube Music's Speed dial (#53): your go-to songs, albums, playlists and artists as big tiles, nine to a page. */
    const val SPEED_DIAL = "local:speed_dial"
    const val MOODS = "yt:moods"
    /** Prism's own mixes: the time-of-day mix, Daily Mixes, Release Radar. */
    const val MADE_FOR_YOU = "local:made_for_you"
    /** Release Radar's new albums, singles and EPs from the listener's artists. */
    const val NEW_RELEASES = "local:new_releases"
    /** Made on the phone from your own plays: your month's most played, what you used to play, likes gone quiet, mixes. */
    const val ON_REPEAT = "local:on_repeat"
    const val REPEAT_REWIND = "local:repeat_rewind"
    const val FORGOTTEN = "local:forgotten"
    /** Was its own section ("Mixes from your music"); its mixes are in Made for you now ([mergeYourMixes]). */
    const val YOUR_MIXES = "local:your_mixes"
    /**
     * Prism's holiday mixes (1.8.0): "Thanksgiving" through November, "Holiday music" through December, and not on Home
     * at all outside them ([inSeason]). Moved, renamed or hidden like any other section.
     */
    const val SEASONAL = "local:holiday"
    /**
     * Discover (1.8.2): songs never played, new each Monday; songs never played by artists you love; what you played a
     * year ago today. Not on anyone's Home until added from Customize Home, so an existing or new Home stays as it was.
     */
    const val NEW_TO_YOU = "local:new_to_you"
    const val DEEP_CUTS = "local:deep_cuts"
    const val ON_THIS_DAY = "local:on_this_day"
    /** Music files on this phone (1.8.9.6, #791). Not on anyone's Home until added from Customize Home. */
    const val LOCAL_FILES = "local:local_files"
    /** A search bar on Home that opens Search (1.8.9.6, #791). Not on anyone's Home until added from Customize Home. */
    const val SEARCH = "local:search"
    /** A holiday mix pinned on its own: "pin:holiday:<mix key>". */
    const val HOLIDAY_PIN = "holiday"
    const val YT_PREFIX = "yt:shelf:"
    /** One of YouTube Music's own shelves, by its title (the phone's Home and the TV's name it the same). */
    fun shelfKey(title: String) = YT_PREFIX + title.trim().lowercase()
    /** GREETING's key predates the rename: the section is only the shortcut tiles. */
    const val TILES_TITLE = "Shortcut tiles"
    /** Release Radar's section: not "New releases", which is YouTube's own shelf on Home too. */
    const val NEW_RELEASES_TITLE = "New from your artists"

    /**
     * Prism's own sections by their title in the listener's language (1.7.9). The stored title is the English default
     * (a rename is [HomeSectionConfig.name]), so it's swapped as the layout is read and saved back unchanged in meaning.
     */
    fun inYourLanguage(s: HomeSectionConfig): HomeSectionConfig {
        val id = when (s.key) {
            REPLAY -> com.prism.music.R.string.section_replay_teaser
            GREETING -> com.prism.music.R.string.section_shortcut_tiles
            QUICK_PICKS -> com.prism.music.R.string.quick_picks
            MADE_FOR_YOU -> com.prism.music.R.string.made_for_you
            NEW_RELEASES -> com.prism.music.R.string.section_new_from_your_artists
            RECENT -> com.prism.music.R.string.recently_played
            GENRES -> com.prism.music.R.string.your_top_genres
            MOODS -> com.prism.music.R.string.moods_genres
            LIKED -> com.prism.music.R.string.liked_songs
            DOWNLOADS -> com.prism.music.R.string.downloads
            SPEED_DIAL -> com.prism.music.R.string.section_speed_dial
            ON_REPEAT -> com.prism.music.R.string.section_on_repeat
            REPEAT_REWIND -> com.prism.music.R.string.section_repeat_rewind
            FORGOTTEN -> com.prism.music.R.string.section_forgotten_favorites
            SEASONAL -> com.prism.music.R.string.section_holiday_music
            NEW_TO_YOU -> com.prism.music.R.string.section_new_to_you
            DEEP_CUTS -> com.prism.music.R.string.section_deep_cuts
            ON_THIS_DAY -> com.prism.music.R.string.section_on_this_day
            LOCAL_FILES -> com.prism.music.R.string.local_files
            SEARCH -> com.prism.music.R.string.search
            else -> return s
        }
        return s.copy(title = com.prism.music.tr(id))
    }

    /** An album, playlist, artist or mix pinned to Home as a section of its own (1.7.6): "pin:album:<id>". */
    const val PIN_PREFIX = "pin:"
    fun pinKey(kind: String, id: String) = "$PIN_PREFIX$kind:$id"

    /** Sections made from rules over your own listening (1.7.6). */
    const val LIKED_MONTH = "rule:liked_month"
    const val UNPLAYED_DOWNLOADS = "rule:unplayed_downloads"
    const val YEAR_PREFIX = "rule:year:"
    fun yearKey(year: Int) = "$YEAR_PREFIX$year"

    /** Kinds of YouTube Music's own sections that can be left off Home (1.7.6). */
    const val KIND_VIDEOS = "VIDEOS"
    const val KIND_PODCASTS = "PODCASTS"

    /** I316: whether a Home section is YouTube Music's own (its shelves, Moods, Quick picks, Speed dial), not made by Prism. */
    fun isYouTubes(key: String) = key.startsWith(YT_PREFIX) || key == MOODS || key == QUICK_PICKS || key == SPEED_DIAL

    val defaults = listOf(
        HomeSectionConfig(REPLAY, "Replay teaser", style = SectionStyle.HERO),
        HomeSectionConfig(GREETING, TILES_TITLE, style = SectionStyle.HERO),
        HomeSectionConfig(QUICK_PICKS, "Quick picks", style = SectionStyle.LIST),
        HomeSectionConfig(MADE_FOR_YOU, "Made for you"),
        HomeSectionConfig(NEW_RELEASES, NEW_RELEASES_TITLE),
        HomeSectionConfig(RECENT, "Recently played"),
        HomeSectionConfig(GENRES, "Your top genres", style = SectionStyle.GRID),
        HomeSectionConfig(MOODS, "Moods & genres", style = SectionStyle.GRID),
        HomeSectionConfig(LIKED, "Liked songs"),
        HomeSectionConfig(DOWNLOADS, "Downloads", visible = false),
        HomeSectionConfig(SPEED_DIAL, "Speed dial", style = SectionStyle.GRID),
        HomeSectionConfig(ON_REPEAT, "On repeat"),
        HomeSectionConfig(REPEAT_REWIND, "Repeat rewind"),
        HomeSectionConfig(FORGOTTEN, "Forgotten favorites"),
        HomeSectionConfig(SEASONAL, "Holiday music"),
        HomeSectionConfig(NEW_TO_YOU, "New to you"),
        HomeSectionConfig(DEEP_CUTS, "Deep cuts"),
        HomeSectionConfig(ON_THIS_DAY, "On this day"),
        HomeSectionConfig(LOCAL_FILES, "Local files"),
        HomeSectionConfig(SEARCH, "Search"),
    )

    /** What a fresh install's Home shows (and what Reset goes back to). */
    val initial = listOf(
        HomeSectionConfig(REPLAY, "Replay teaser", style = SectionStyle.HERO),
        HomeSectionConfig(GREETING, TILES_TITLE, style = SectionStyle.HERO),
        HomeSectionConfig(QUICK_PICKS, "Quick picks", style = SectionStyle.LIST),
        HomeSectionConfig(SEASONAL, "Holiday music"),
        HomeSectionConfig(MADE_FOR_YOU, "Made for you"),
        HomeSectionConfig(NEW_RELEASES, NEW_RELEASES_TITLE),
        HomeSectionConfig(ON_REPEAT, "On repeat"),
        HomeSectionConfig("${YT_PREFIX}mixed for you", "Mixed for you"),
    )

    /**
     * Sections added in a later Prism, put into an existing layout once (after Quick picks, or at the top), so people
     * who customized Home before still get them; removing them afterwards sticks.
     */
    fun withNewSections(
        layout: List<HomeSectionConfig>,
        sections: List<HomeSectionConfig> = listOf(HomeSectionConfig(MADE_FOR_YOU, "Made for you"), HomeSectionConfig(NEW_RELEASES, NEW_RELEASES_TITLE)),
        after: String = QUICK_PICKS,
    ): List<HomeSectionConfig> {
        val add = sections.filter { n -> layout.none { it.key == n.key } }
        if (add.isEmpty()) return layout
        val at = layout.indexOfFirst { it.key == after }.let { if (it < 0) layout.indexOfFirst { it.key == QUICK_PICKS } else it }
            .let { if (it < 0) minOf(1, layout.size) else it + 1 }
        return layout.toMutableList().apply { addAll(at, add) }
    }

    /**
     * "Mixes from your music" is part of Made for you now: a layout with both keeps Made for you where it was; one with
     * only the old section gets Made for you in its place (shown or hidden, in its style, as it was).
     */
    fun mergeYourMixes(layout: List<HomeSectionConfig>): List<HomeSectionConfig> {
        val old = layout.indexOfFirst { it.key == YOUR_MIXES }
        if (old < 0) return layout
        if (layout.any { it.key == MADE_FOR_YOU }) return layout.filterNot { it.key == YOUR_MIXES }
        return layout.toMutableList().apply { this[old] = this[old].copy(key = MADE_FOR_YOU, title = "Made for you") }
    }

    /**
     * What Home shows of [layout] on [date]: the holiday section and holiday mixes pinned on their own only in their
     * season (they stay in the layout, where the listener put them, for next year).
     */
    fun inSeason(layout: List<HomeSectionConfig>, date: java.time.LocalDate): List<HomeSectionConfig> = layout.filter { s ->
        when {
            s.key == SEASONAL -> com.prism.music.data.seasonal.HolidayMixes.on(date).isNotEmpty()
            s.key.startsWith(pinKey(HOLIDAY_PIN, "")) ->
                com.prism.music.data.seasonal.HolidayMixes.byId(com.prism.music.data.seasonal.HolidayMixes.PREFIX + s.key.removePrefix(pinKey(HOLIDAY_PIN, "")))?.shownOn(date) == true
            else -> true
        }
    }

    /**
     * The Replay card heads Home (1.7), as on a fresh install: an older layout's Replay teaser moves to the top as the
     * card (Spotlight), shown or hidden as it was; a layout without one gets it.
     */
    fun replayOnTop(layout: List<HomeSectionConfig>): List<HomeSectionConfig> {
        val replay = layout.firstOrNull { it.key == REPLAY } ?: HomeSectionConfig(REPLAY, "Replay teaser")
        return listOf(replay.copy(style = SectionStyle.HERO)) + layout.filterNot { it.key == REPLAY }
    }
}

/** The order lyric sources are tried in on a fresh install. */
val defaultLyricsOrder = listOf(
    LyricsSource.KUGOU, LyricsSource.QQ, LyricsSource.APPLE, LyricsSource.LYRICSPLUS, LyricsSource.BINI, LyricsSource.YTMUSIC,
    LyricsSource.NETEASE, LyricsSource.LRCLIB, LyricsSource.UNISON, LyricsSource.GENIUS, LyricsSource.EMBEDDED,
)

/** "Room for sung songs" at its last step: no limit (#238). */
const val SING_ROOM_UNLIMITED = Int.MAX_VALUE

/** [AppSettings] fields its text ([AppSettings.toString]) never shows: the sign-in and who is signed in. */
private val HIDDEN_IN_TEXT = setOf("cookie", "visitorData", "dataSyncId", "accountName", "accountEmail", "accountAvatar")

data class AppSettings(
    val onboarded: Boolean = false,
    // Account
    override val cookie: String = "",
    override val visitorData: String = "",
    override val dataSyncId: String = "",
    /** Which of the Google accounts signed in on this phone's session requests go out as (X-Goog-AuthUser). */
    override val authUser: Int = 0,
    /** Discord shows what's playing (Settings → Discord). Off until the listener signs in to Discord there. */
    val discordPresence: Boolean = false,
    val accountName: String = "",
    val accountEmail: String = "",
    val accountAvatar: String = "",
    // Appearance
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val pureBlack: Boolean = false,
    val colorSource: ColorSource = ColorSource.CUSTOM,
    val accent: Int = 0xFF3A86FF.toInt(),
    val lightStyle: LightStyle = LightStyle.SPECTRUM,
    /** The accent as picked (true), or tuned by Prism for dark and light pages (false, as before 1.7.2). */
    val accentExact: Boolean = false,
    /** A different accent on light pages; 0 = the same as [accent]. */
    val accentLight: Int = 0,
    /** The split light's colors: a [com.prism.music.ui.theme.SpectrumPresets] key, or "CUSTOM" for [spectrumStops]. */
    val spectrumPreset: String = "PRISM",
    val spectrumStops: List<Int> = emptyList(),
    /** The split light in hard bands (as the logo's bars) instead of a blend. */
    val spectrumBands: Boolean = false,
    val surfaceTint: SurfaceTint = SurfaceTint.AUTO,
    /** 0 none … 1 Prism's usual hint … 3 strong. */
    val surfaceTintStrength: Float = 1f,
    val surfaceColor: Int = 0xFF3A86FF.toInt(),
    val contrast: ContrastLevel = ContrastLevel.STANDARD,
    val artworkSwatch: ArtworkSwatch = ArtworkSwatch.VIBRANT,
    /** Keep the cover's color lively (a floor on its saturation). */
    val artworkVivid: Boolean = false,
    val artworkChange: ArtworkChange = ArtworkChange.FADE,
    /**
     * Artist, album and playlist pages (and menus) take their accent from their picture instead of the listener's.
     * Off by default (owner, 2026-10-22): the accent picked on the Color page shows on every page.
     */
    val pageColors: Boolean = false,
    val liquidGlass: Boolean = false,
    val glassKind: GlassKind = GlassKind.REGULAR,
    /** Blurred, non-refractive glass. Mutually exclusive with Liquid Glass. */
    // Aura × Spectrum (1.7): floating glass (tab bar, mini player) blurs what's behind it.
    val frostedGlass: Boolean = true,
    /** Taps and swipes on player controls give a little buzz. */
    val haptics: Boolean = true,
    /** Artwork runs edge to edge at the top of the player, dissolving into the backdrop. */
    // Aura × Spectrum: the cover framed, with a glow of its own color.
    val fullBleedArtwork: Boolean = false,
    /** A music video fills the top of the player edge to edge, as YouTube Music's does (#120), instead of a box. */
    val videoFullBleed: Boolean = false,
    /** Immersive mode (the player's ⋯ menu): the cover fills the screen, lyrics play over it, everything else hides. */
    val immersivePlayer: Boolean = false,
    val immersiveArt: ImmersiveArt = ImmersiveArt.ZOOMED,
    val immersiveLyrics: ImmersiveLyrics = ImmersiveLyrics.LOW,
    /** Immersive mode keeps previous / play / next on screen instead of only after a tap. */
    val immersiveControls: Boolean = false,
    /** How much of what's queued is loaded ahead while a song plays ([Preload]). */
    val preload: Preload = Preload.START,
    /** Songs are loaded ahead ([preload]: a start or whole songs) on mobile data too (else only on Wi-Fi). */
    val preloadCellular: Boolean = false,
    val hideVolumeBar: Boolean = true,
    /** "Playing from …" above the artwork in the player. */
    val showPlayingFrom: Boolean = true,
    /** Each screen's background (screen name -> "STYLE", "PHOTO|path" or "COLOR|#RRGGBB"); missing means the default. */
    val backdrops: Map<String, String> = emptyMap(),
    /** How much the theme color washes over custom backgrounds (0 = none). */
    val backdropDim: Float = 0.35f,
    val backdropMotion: Boolean = true,
    // Lyrics
    override val preferSynced: Boolean = true,
    /** Pass over sources whose lyrics star out swear words when another has them in full. */
    override val skipCensored: Boolean = true,
    /** Romanized lyrics (Lyrics → Display). */
    val romanize: RomanizeMode = RomanizeMode.UNDER,
    /** Also scripts of the phone's own language (off: a Korean phone isn't shown Korean in Latin letters). */
    val romanizeAll: Boolean = false,
    /** Sing gets songs ready (downloads them whole) on mobile data too. */
    val singOnCellular: Boolean = false,
    /** Settings → Lyrics → Sing: the playing and next songs are got ready even while Sing is off, so it starts at once. */
    val singAlwaysReady: Boolean = false,
    /** How much room Sing's separated vocals may take, in MB; [SING_ROOM_UNLIMITED] for no limit (#238). */
    val singCacheMb: Int = 1024,
    /** DJ mode's energy curve (picked in the queue, where DJ mode is switched on for the queue playing). */
    val djFlow: com.prism.music.playback.DjFlow = com.prism.music.playback.DjFlow.STEADY,
    /** A notification when an artist the listener starred puts something out (Release Radar). */
    val releaseNotifications: Boolean = true,
    /** A notification on 1 December when the year's Rewind is ready. */
    val rewindNotification: Boolean = true,
    /** Prism Connect: control Prism from a browser on the same Wi-Fi (off until switched on; paired browsers only). */
    val webRemote: Boolean = false,
    /** Prism Connect: other Prism devices on the Wi-Fi can find this one and move what they're playing here. */
    val handoffAvailable: Boolean = false,
    /** Lyrics on Android Auto's player (the car's Lyrics button flips this too). */
    val carLyrics: Boolean = true,
    val carLyricsStyle: CarLyricsStyle = CarLyricsStyle.TEXT,
    /** Also on the phone's own media controls (notification, lock screen) when not in the car. */
    val carLyricsOnPhone: Boolean = false,
    /**
     * The song's title and artist stay as they are and the lyrics show only on the cover (Karaoke and Line by line):
     * the car's small media card reads as usual, while its full player shows the lyric card big.
     */
    val carLyricsKeepTitle: Boolean = false,
    /** Android Auto shows Home and Library as cover tiles under section headings (like Spotify's), not plain lists. */
    val autoGrid: Boolean = true,
    /** Shared links as youtube.com / youtu.be ones instead of music.youtube.com (Reddit R9; albums stay YouTube Music's). */
    val shareYoutubeLinks: Boolean = false,
    // Playback
    val showNerdStats: Boolean = false,
    /** The stream's quality (codec and bitrate, or "Downloaded") under the player's scrubber. */
    val showQuality: Boolean = true,
    /** Videos played as songs get a square cover: the thumbnail's black bars trimmed and its middle cut square (#92). */
    val squareVideoCovers: Boolean = true,
    /** A "Best part" button by the scrubber in a song's first seconds, to skip to its most replayed stretch. */
    val bestPartButton: Boolean = true,
    /** The Song / Video switch on the player. Off, the player stays audio only. */
    val showVideoSwitch: Boolean = true,
    /** Holding previous / next seeks back / forward this many seconds, again every moment it's held (0 = off). */
    val holdSeekSeconds: Int = 10,
    override val audioQuality: AudioQuality = AudioQuality.HIGH,
    override val cellularQuality: AudioQuality = AudioQuality.HIGH,
    /** Ask for songs as the signed-in account so Music Premium's 256 kbps streams come (StreamResolver.premiumFormats). */
    override val premiumStream: Boolean = false,
    val autoplay: Boolean = true,
    /** Where Autoplay's songs come from: your own music, YouTube Music's radio, or both (offline it's always yours). */
    val autoplaySource: AutoplaySource = AutoplaySource.MIXED,
    /** Home's Replay card look ([com.prism.music.ui.screens.ReplayCardStyle] name). */
    val replayCard: String = "WASH",
    /** Autoplay and radios play songs: music videos swap for their song, and videos with no song version are left out (#39). */
    val radioSongsOnly: Boolean = true,
    /**
     * "Songs, not videos" everywhere (#80): with [radioSongsOnly], a music video in any queue (search, albums, playlists,
     * Liked songs, downloads) plays as its song, the video kept for the Video button; without a song it plays as it is.
     */
    val songsEverywhere: Boolean = false,
    /** The player's right-hand time shows the song's length instead of the time left (#82; tapping it switches). */
    val showTrackLength: Boolean = false,
    /** Playback diagnostics (Settings → About): a log of what the audio did, for chasing stutters ([AudioDiagnostics]). */
    val audioDiagnostics: Boolean = false,
    /** Search opens with the keyboard up (#71). */
    val searchKeyboard: Boolean = false,
    /** Double-tapping the left or right of the player's cover seeks back / ahead this many seconds (#79); 0 = off. */
    val doubleTapSeekSeconds: Int = 10,
    /** Swiping Prism away from Recents stops the music (#45); off, it keeps playing in the background. */
    val stopOnSwipeAway: Boolean = false,
    /**
     * Data saver, on mobile data (#40): smaller pictures, no artist header photos or animated covers, and covers
     * and lyrics only fetched for what's on screen. Wi-Fi is unaffected.
     */
    override val dataSaver: Boolean = false,
    /** With a music video showing, the next song plays as its video too (until switched back to the song). */
    val videoContinues: Boolean = true,
    /** Lossless playback: always the best stream, hi-res output, and the lossless add-on when it's on. */
    override val lossless: Boolean = true,
    /** The lossless add-on: play matching FLAC/WAV/AIFF files on the phone instead of the stream. */
    val losslessLocal: Boolean = false,
    val normalize: Boolean = true,
    val skipSilence: Boolean = false,
    override val videoMaxHeight: Int = 1080,
    /**
     * The country YouTube Music is asked as (ISO code, e.g. "US"); blank follows the phone. Where YouTube Music
     * isn't offered, asking as a country where it is brings Home, charts and search back.
     */
    override val contentCountry: String = "",
    // Storage & downloads
    val cacheSizeMb: Int = 4096,
    val downloadWifiOnly: Boolean = true,
    val downloadLikes: Boolean = true,
    /**
     * Smart Downloads' picks: the songs you're most likely to play are downloaded ahead. Off on a new install (#339,
     * 1.8.1.1: Home offers it once); listeners who had it on before keep it ([addNewHomeSections]).
     */
    val smartDownloads: Boolean = false,
    /** Space smart downloads may fill, in GB (before 1.6.3; now part of [offlineGb]). */
    val smartDownloadGb: Float = 1f,
    /**
     * Smart Downloads' space, in GB: its picks plus the songs you've streamed (the song cache), which used to be two
     * settings. Phones that had them start with their sum.
     */
    val offlineGb: Float = 5f,
    /** Smart Downloads may download its picks on mobile data too. */
    val smartDownloadsCellular: Boolean = false,
    // Audio effects
    val eq: EqSettings = EqSettings(bassBoost = 32, virtualizer = 6, loudnessGainMb = 39),
    /** Prism Spatial, the software spatializer. */
    val spatial: Boolean = false,
    val spatialAmount: Float = 0.75f,
    // Home
    val autoAddSections: Boolean = true,
    /** Search's page before you type (1.7.6): its sections, in order. */
    val searchSections: List<SearchSection> = SearchSection.entries.toList(),
    /** Search's chips in the listener's order (#224, 1.7.9.2): SearchFilter names and "PHONE"; the first is where Search opens. Empty: Prism's order. */
    val searchChips: List<String> = emptyList(),
    /** Replay shows listening time as hours and minutes (20h 4m) instead of minutes (1,204 min). */
    val replayHours: Boolean = true,
    /** Home's headline; blank means good morning / afternoon / evening. */
    val greetingText: String = "",
    val greetingShowName: Boolean = true,
    /** Tapping a song in Quick picks starts a radio from it (as on YouTube Music), instead of playing Quick picks in order (#38). */
    val quickPicksRadio: Boolean = true,
    /** Home's Speed dial shows only YouTube's own tiles, without the albums and songs Prism adds from your plays (#131). */
    val speedDialYouTubeOnly: Boolean = false,
    // Interface
    val fontChoice: FontChoice = FontChoice.PRISM,
    /** The imported app font's name, and when it (or the lyrics font) was last imported, so the UI picks it up. */
    val appFontName: String = "",
    val fontStamp: Long = 0,
    val textScale: Float = 1f,
    val corners: Corners = Corners.ROUND,
    /**
     * Shapes (1.7.7), in one value: AppSettings is at the JVM's limit of a method's arguments (its copy and default
     * constructors), so new groups of settings go in nested classes like this one.
     */
    val shapes: ShapeLook = ShapeLook(),
    /** Weight, letter spacing and a title font (1.7.7). */
    val type: TypeLook = TypeLook(),
    /** 1.7.8's player look and behaviour options. */
    val view: ViewLook = ViewLook(),
    val sound: SoundPrefs = SoundPrefs(),
    val behavior: BehaviorPrefs = BehaviorPrefs(),
    /** The gestures on the player's cover and on the mini player. */
    val gestures: GesturePrefs = GesturePrefs(),
    /** Crossfade. */
    val mix: MixPrefs = MixPrefs(),
    /** Home. */
    val home: HomePrefs = HomePrefs(),
    /** Library. */
    val library: LibraryPrefs = LibraryPrefs(),
    /** Lyrics. */
    val lyrics: LyricsPrefs = LyricsPrefs(),
    /** The player. */
    val player: PlayerPrefs = PlayerPrefs(),
    /** Prism TV and the phone's desk mode (1.8.0). */
    val tv: TvPrefs = TvPrefs(),
    val uiDensity: UiDensity = UiDensity.COMFORTABLE,
    val titleSize: TitleSize = TitleSize.LARGE,
    val cardSize: CardSize = CardSize.MEDIUM,
    val reduceMotion: Boolean = false,
    // Navigation
    // Aura × Spectrum: a floating glass capsule.
    val navStyle: NavBarStyle = NavBarStyle.FLOATING,
    val navLabels: NavLabels = NavLabels.ALWAYS,
    val navHideOnScroll: Boolean = true,
    val navTabs: List<NavTab> = listOf(NavTab.HOME, NavTab.LIBRARY, NavTab.SEARCH, NavTab.REPLAY),
    /** Tabs given their own names (1.7.6); the rest keep theirs. */
    val tabNames: Map<NavTab, String> = emptyMap(),
    val navBarSize: NavBarSize = NavBarSize.STANDARD,
    val navBarFill: NavBarFill = NavBarFill.GLASS,
    /** Swiping sideways across a tab's page goes to the tab beside it (1.7.6, off by default). */
    val swipeTabs: Boolean = false,
    /** The mini player and the floating tab bar as one piece of glass (1.7.6). */
    val miniPlayerJoined: Boolean = false,
    /** Local files' sections, shown in this order. */
    val localSections: List<LocalSection> = LocalSection.entries.toList(),
    /** Local files → Songs' order (a name from the page's sort list). */
    val localSort: String = "TITLE",
    val startTab: NavTab = NavTab.HOME,
    val miniPlayerStyle: MiniPlayerStyle = MiniPlayerStyle.CARD,
    val miniSkipButtons: Boolean = true,
    /** The mini player's previous button (off by default: swiping right goes back too). */
    val miniPrevButton: Boolean = false,
    val miniProgress: MiniProgress = MiniProgress.LINE,
    // Player look
    val coverSize: CoverSize = CoverSize.STANDARD,
    // Aura × Spectrum (1.7): a solid play button, ringed in split light.
    val transportStyle: TransportStyle = TransportStyle.BUTTON,
    val scrubberStyle: ScrubberStyle = ScrubberStyle.HAIRLINE,
    val artShrinkOnPause: Boolean = true,
    val showOutputDevice: Boolean = true,
    /** Lyrics, your way (1.7.5), in one value since 1.7.7 ([LyricsLookPrefs]); read as `lyricsStyle` etc. below. */
    val lyricsLook: LyricsLookPrefs = LyricsLookPrefs(),
    // GitHub requests picked for 1.7.5.
    /** #111: a liked song and its liked music video show once, as the song (Liked songs, Library, the car). */
    val mergeLikedVideos: Boolean = true,
    /** #115: the status bar stays hidden in Prism (a swipe from the top shows it for a moment). */
    val hideStatusBar: Boolean = false,
    /** #116: what the player's volume slider changes, and Prism's own level (0 … 1) when it's Prism's. */
    val volumeControl: VolumeControl = VolumeControl.PHONE,
    val appVolume: Float = 1f,
    // The player, your way (1.7.4). Every default is the player as 1.7 had it.
    /** Vinyl: the tonearm swings onto the record while it plays. */
    val vinylTonearm: Boolean = true,
    /** The buttons beside play in the notification, on the lock screen and in Android Auto, in order. */
    val sessionButtons: List<SessionButton> = SessionButton.DEFAULT,
    val scrubberColor: ScrubberColor = ScrubberColor.SPECTRUM,
    /**
     * The color mesh behind the player: how fast it drifts (0 still, as before, … 1) and how strong its colors are
     * (0.4 soft … 1.6 rich; 1 as before).
     */
    val meshSpeed: Float = 0f,
    val meshIntensity: Float = 1f,
    /** The progress bar's thickness (0.6 thin … 2 thick; 1 as the style draws it) and the knob at the playhead. */
    val scrubberThickness: Float = 1f,
    val scrubberThumb: ScrubberThumb = ScrubberThumb.AUTO,
    /** The volume bar takes the progress bar's style and thickness (Reddit, 1.7.9.1); off, its own height as before. */
    val volumeMatchesProgress: Boolean = false,
    /** The status bar hidden only while the player is open, with its lyrics and queue (Reddit, 1.7.9.1). */
    val hideStatusBarPlayer: Boolean = false,
    /**
     * The visualizer (off by default: it's the one part of the player that works on every frame): moves with the music
     * Prism plays (its own sound, so no microphone), only while the player is on screen.
     */
    val visualizer: VisualizerStyle = VisualizerStyle.OFF,
    val visualizerColor: ScrubberColor = ScrubberColor.SPECTRUM,
    // Gestures on the player's cover and on the mini player.
    // Library & Replay
    /** Playlist pages open with their picture edge to edge, like an artist page. */
    val playlistHeroCover: Boolean = true,
    /** Artist, album and playlist pages sit on frosted glass made from their picture (Apple Music's look). */
    // Aura × Spectrum (1.7): ambient color from what's playing behind every page.
    val frostedPages: Boolean = true,
    val replayThemeColors: Boolean = false,
    /**
     * Performance mode (1.7.6): Prism drawn as lightly as 1.6 was, for slower phones ([effective]). Every feature stays;
     * only the effects that cost the phone the most each frame are paused, and the listener's own choices come back
     * when it's off.
     */
    val performanceMode: Boolean = false,
    val performanceOffered: Boolean = false,
) : CoreSettings {
    override val isLoggedIn: Boolean get() = cookie.contains("SAPISID")

    /**
     * The generated data-class text, with the sign-in and the account's identity left out, so settings written to a log
     * or a crash report never carry the cookie (hardening from the desktop review, 1.8.9.6). Each value hidden shows only
     * whether it is set.
     */
    override fun toString(): String = javaClass.declaredFields
        .filter { !java.lang.reflect.Modifier.isStatic(it.modifiers) && !it.isSynthetic }
        .joinToString(", ", prefix = javaClass.simpleName + "(", postfix = ")") { f ->
            f.isAccessible = true
            val v = f.get(this)
            if (f.name in HIDDEN_IN_TEXT) "${f.name}=${if (v is String && v.isEmpty()) "" else "<hidden>"}" else "${f.name}=$v"
        }
    /** :core's name for [BehaviorPrefs.embeddedLyrics] ([LyricsSettings]); a getter, so no slot in the constructor. */
    override val embeddedLyrics: Boolean get() = behavior.embeddedLyrics

    // The lyrics' look, read as before (1.7.7 moved them into [lyricsLook]; see [LyricsLookPrefs]).
    val lyricsStyle: LyricsStyle get() = lyricsLook.style
    val lyricsBlurAmount: Float get() = lyricsLook.blurAmount
    val lyricsSpacing: Float get() = lyricsLook.spacing
    val lyricsOthersAlpha: Float get() = lyricsLook.othersAlpha
    val lyricsSungColor: LyricsColor get() = lyricsLook.sungColor
    val lyricsSungCustom: Int get() = lyricsLook.sungCustom
    val lyricsOtherColor: LyricsColor get() = lyricsLook.otherColor
    val lyricsOtherCustom: Int get() = lyricsLook.otherCustom
    val lyricsWeight: LyricsWeight get() = lyricsLook.weight
    val lyricsBackingSize: Float get() = lyricsLook.backingSize
    val lyricsShadow: Boolean get() = lyricsLook.shadow
    val lyricsUppercase: Boolean get() = lyricsLook.uppercase
    val lyricsAhead: LyricsAhead get() = lyricsLook.ahead
    val lyricsPosition: LyricsPosition get() = lyricsLook.position
    val lyricsExtraSize: Float get() = lyricsLook.extraSize
    val lyricsExtraColor: LyricsColor get() = lyricsLook.extraColor
    val lyricsExtraItalic: Boolean get() = lyricsLook.extraItalic
    val lyricsExtraPlace: LyricsExtraPlace get() = lyricsLook.extraPlace
    val lyricsBackground: LyricsBackground get() = lyricsLook.background
    val immersiveBackground: LyricsBackground get() = lyricsLook.immersiveBackground
    val lyricsBgColor: Int get() = lyricsLook.bgColor
    val lyricsBgColor2: Int get() = lyricsLook.bgColor2
    val lyricsEverywhere: Boolean get() = lyricsLook.everywhere
    val lyricsGapMark: LyricsGapMark get() = lyricsLook.gapMark

    /**
     * What Prism draws with: these settings, or with [performanceMode] the lighter look. Blurred glass, frosted pages
     * and the frost behind every page, moving and illustrated backgrounds (plain pages instead), animated covers, the
     * visualizer, the drifting color mesh, focus blur and glow in the lyrics, the picture at the top of Home, and
     * motion (as Reduce motion). Nothing stored changes.
     */
    /**
     * I316 (1.9.0, #826): Home as it is drawn. With [HomePrefs.youtubeOnly] off this is the settings as they are. On, it is
     * the same settings seen through Home's own switches: every section that isn't YouTube Music's (Prism's mixes, Replay,
     * shortcuts, pins, rules...) hidden, videos left off, podcasts kept, Quick picks and Speed dial as YouTube sends them.
     * Nothing stored changes, so turning it off puts back exactly what the listener had set.
     */
    fun homeAsShown(): AppSettings {
        if (!home.youtubeOnly) return this
        return copy(
            home = home.copy(
                layout = home.layout.map { if (HomeSections.isYouTubes(it.key)) it else it.copy(visible = false) },
                hideKinds = home.hideKinds + HomeSections.KIND_VIDEOS - HomeSections.KIND_PODCASTS,
            ),
            behavior = behavior.copy(quickPicksSource = QuickPicksSource.YOUTUBE),
            speedDialYouTubeOnly = true,
        )
    }

    fun effective(): AppSettings {
        if (!performanceMode) return this
        // #614 (1.8.8.5): the parts the listener keeps running stay as they chose them.
        fun paused(part: PerformancePart) = part !in behavior.performanceKeeps
        val glass = paused(PerformancePart.GLASS)
        val canvas = paused(PerformancePart.CANVAS)
        val moving = paused(PerformancePart.BACKGROUNDS)
        val visualizerPaused = paused(PerformancePart.VISUALIZER)
        return copy(
            liquidGlass = liquidGlass && !glass,
            frostedGlass = frostedGlass && !glass,
            frostedPages = frostedPages && !glass,
            // Your own photo stays (owner, 1.8.1): a still picture costs next to nothing; the drawn and moving ones pause.
            // A solid color too (#413, 1.8.4): one flat fill, lighter than any of them.
            backdrops = if (!moving) backdrops else backdrops.filterValues { it.substringBefore('|').let { word -> word == "PHOTO" || word == "COLOR" } },
            backdropMotion = backdropMotion && !moving,
            // #614: only force Reduce motion when every motion part is paused; otherwise each paused part stops through its own field.
            reduceMotion = reduceMotion || (canvas && moving && visualizerPaused),
            // 1.8.6: no loops cut from music videos either (Canvas is off here; this keeps a reader of the nested value honest).
            // 1.8.7 (#336): no fast refresh rate asked of the screen either.
            // 1.8.7.6: Spotify's canvas first pauses too (it no longer hangs on Canvas being on).
            behavior = behavior.copy(
                canvas = if (!canvas) behavior.canvas else behavior.canvas.copy(enabled = false, fillsBackground = false, useVideos = false, spotifyFirst = false),
                smoothScrolling = false,
                screenSpeed = if (behavior.screenSpeed == ScreenSpeed.FASTEST) ScreenSpeed.PHONE else behavior.screenSpeed,
            ),
            visualizer = if (visualizerPaused) VisualizerStyle.OFF else visualizer,
            meshSpeed = if (moving) 0f else meshSpeed,
            player = player.copy(background = when {
                glass && player.background == PlayerBackground.BLUR -> PlayerBackground.MESH
                moving && player.background == PlayerBackground.APPEARANCE -> PlayerBackground.MESH
                else -> player.background
            }),
            lyrics = lyrics.copy(blur = lyrics.blur && !glass),
            lyricsLook = lyricsLook.copy(
                blurAmount = if (glass) 0f else lyricsLook.blurAmount,
                shadow = false,
                halo = false,
                background = when {
                    glass && lyricsBackground == LyricsBackground.BLUR -> LyricsBackground.PLAYER
                    canvas && lyricsBackground == LyricsBackground.CANVAS -> LyricsBackground.PLAYER
                    else -> lyricsBackground
                },
                immersiveBackground = if (canvas && immersiveBackground == LyricsBackground.CANVAS) LyricsBackground.PLAYER else immersiveBackground,
            ),
            // I119: keep HomeHeader.PICTURE (still photo, cheap like PHOTO backdrops); only drop NOW_PLAYING.
            home = home.copy(header = if (home.header == HomeHeader.NOW_PLAYING) HomeHeader.GREETING else home.header),
            view = view.copy(crossfadeShape = false, glass = if (glass) GlassLook() else view.glass),
        )
    }

    /** Whether Performance mode is pausing [part] now (#614: the listener may keep some running). */
    fun performancePauses(part: PerformancePart): Boolean = performanceMode && part !in behavior.performanceKeeps

    /**
     * #326: the glass look on cards, chips and round buttons. Asked for here too, not only through [effective], because the
     * settings pages are given the settings as stored, and they'd draw it under Performance mode otherwise.
     */
    val glassEverywhere: Boolean get() = view.glass.more && !performancePauses(PerformancePart.GLASS)

    /** D55 (1.8.4): the pages with their picture across the whole width. */
    val fullWidthPictures: FullWidthPictures get() = FullWidthPictures.of(playlistHeroCover, view.albumHeroCover)

    /** The lyric sources Prism asks, in the listener's order: the ones turned off are left out (#51). */
    override val lyricsSources: List<LyricsSource> get() = lyrics.order.filter(::lyricsSourceOn).ifEmpty { lyrics.order.filter { it != LyricsSource.EMBEDDED && it != LyricsSource.USER } }

    /** Whether [src] is asked: every source until it's switched off, but a file's own lyrics only once they're switched on (#344), and per-song user sync is never a global source. */
    fun lyricsSourceOn(src: LyricsSource) = when (src) {
        LyricsSource.USER -> false
        LyricsSource.EMBEDDED -> behavior.embeddedLyrics
        else -> src !in lyrics.off
    }
}

/** [writer]: where the settings' writes run, one at a time (tests hold it back to line writes up). */
class SettingsRepository(
    private val context: Context,
    scope: CoroutineScope,
    writer: kotlinx.coroutines.CoroutineDispatcher = kotlinx.coroutines.Dispatchers.IO,
) : CurrentSettings {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private object K {
        val onboarded = booleanPreferencesKey("onboarded")
        /**
         * 1.8.7.6: this phone's first run wrote a new install's own defaults ([NewInstall]), so those in a Look are how
         * Prism comes here: Prism's own Look, and any Look that doesn't set them, keeps them on ([putLook]).
         */
        val newInstallLook = booleanPreferencesKey("new_install_look")
        val cookie = stringPreferencesKey("cookie")
        val visitorData = stringPreferencesKey("visitor_data")
        val dataSyncId = stringPreferencesKey("data_sync_id")
        val authUser = intPreferencesKey("auth_user")
        val discordPresence = booleanPreferencesKey("discord_presence")
        val accountName = stringPreferencesKey("account_name")
        val accountEmail = stringPreferencesKey("account_email")
        val accountAvatar = stringPreferencesKey("account_avatar")
        val themeMode = stringPreferencesKey("theme_mode")
        val pureBlack = booleanPreferencesKey("pure_black")
        val colorSource = stringPreferencesKey("color_source")
        val accent = intPreferencesKey("accent")
        val liquidGlass = booleanPreferencesKey("liquid_glass")
        val glassKind = stringPreferencesKey("glass_kind")
        val lightStyle = stringPreferencesKey("light_style")
        val accentExact = booleanPreferencesKey("accent_exact")
        val accentLight = intPreferencesKey("accent_light")
        val spectrumPreset = stringPreferencesKey("spectrum_preset")
        val spectrumStops = stringPreferencesKey("spectrum_stops")
        val spectrumBands = booleanPreferencesKey("spectrum_bands")
        val surfaceTint = stringPreferencesKey("surface_tint")
        val surfaceTintStrength = floatPreferencesKey("surface_tint_strength")
        val surfaceColor = intPreferencesKey("surface_color")
        val contrast = stringPreferencesKey("contrast_level")
        val artworkSwatch = stringPreferencesKey("artwork_swatch")
        val artworkVivid = booleanPreferencesKey("artwork_vivid")
        val artworkChange = stringPreferencesKey("artwork_change")
        // A new key with the new default (your accent): "page_colors" was only ever in unreleased 1.7.2 test builds,
        // where it defaulted to the picture's color, so those settings are left behind on purpose.
        val pageColors = booleanPreferencesKey("page_picture_accent")

        /** Everything Appearance → Color's "Reset colors" puts back. */
        val colors: List<Preferences.Key<*>> by lazy {
            listOf(
                colorSource, accent, lightStyle, accentExact, accentLight, spectrumPreset, spectrumStops, spectrumBands,
                surfaceTint, surfaceTintStrength, surfaceColor, contrast, artworkSwatch, artworkVivid, artworkChange, pageColors, playingInPageColor,
            )
        }
        val frostedGlass = booleanPreferencesKey("frosted_glass")
        val haptics = booleanPreferencesKey("haptics")
        val fullBleedArtwork = booleanPreferencesKey("full_bleed_artwork")
        val videoFullBleed = booleanPreferencesKey("video_full_bleed")
        val immersivePlayer = booleanPreferencesKey("immersive_player")
        val immersiveArt = stringPreferencesKey("immersive_art")
        val immersiveLyrics = stringPreferencesKey("immersive_lyrics")
        val immersiveControls = booleanPreferencesKey("immersive_controls")
        val playerShuffleRepeat = booleanPreferencesKey("player_shuffle_repeat")
        val preload = stringPreferencesKey("preload")
        val preloadCellular = booleanPreferencesKey("preload_cellular")
        val canvasEnabled = booleanPreferencesKey("canvas_enabled")
        val canvasOnCellular = booleanPreferencesKey("canvas_on_cellular")
        val hideVolumeBar = booleanPreferencesKey("hide_volume_bar")
        val showPlayingFrom = booleanPreferencesKey("show_playing_from")
        val spatial = booleanPreferencesKey("soft_spatial")
        val spatialAmount = floatPreferencesKey("soft_spatial_amount")
        val lyricsBlur = booleanPreferencesKey("lyrics_blur")
        val lyricsProgressLine = booleanPreferencesKey("lyrics_progress_line")
        val lyricsSourceButton = booleanPreferencesKey("lyrics_source_button")
        val lyricsSingButton = booleanPreferencesKey("lyrics_sing_button")
        val backdrops = stringPreferencesKey("backdrops")
        val backdropDim = floatPreferencesKey("backdrop_dim")
        val backdropMotion = booleanPreferencesKey("backdrop_motion")
        val lyricsOnPlayer = booleanPreferencesKey("lyrics_on_player")
        val lyricsOrder = stringPreferencesKey("lyrics_order")
        val lyricsOff = stringPreferencesKey("lyrics_off")
        val preferSynced = booleanPreferencesKey("prefer_synced")
        val skipCensored = booleanPreferencesKey("skip_censored")
        val lyricsTranslate = booleanPreferencesKey("lyrics_translate")
        val lyricsTranslateTo = stringPreferencesKey("lyrics_translate_to")
        val lyricsTranslateOnly = booleanPreferencesKey("lyrics_translate_only")
        val lyricsFileWords = booleanPreferencesKey("lyrics_file_words")
        val lyricsFileTranslation = booleanPreferencesKey("lyrics_file_translation")
        val romanize = stringPreferencesKey("romanize_lyrics")
        val romanizeAll = booleanPreferencesKey("romanize_all")
        val singOnCellular = booleanPreferencesKey("sing_cellular")
        val singAlwaysReady = booleanPreferencesKey("sing_always_ready")
        val singCacheMb = intPreferencesKey("sing_cache_mb")
        val djFlow = stringPreferencesKey("dj_flow")
        val releaseNotifications = booleanPreferencesKey("release_notifications")
        val rewindNotification = booleanPreferencesKey("rewind_notification")
        val webRemote = booleanPreferencesKey("web_remote")
        val handoffAvailable = booleanPreferencesKey("handoff_available")
        val lyricsScale = floatPreferencesKey("lyrics_scale")
        val carLyrics = booleanPreferencesKey("car_lyrics")
        val carLyricsStyle = stringPreferencesKey("car_lyrics_style")
        val carLyricsOnPhone = booleanPreferencesKey("car_lyrics_on_phone")
        val carLyricsKeepTitle = booleanPreferencesKey("car_lyrics_keep_title")
        val autoGrid = booleanPreferencesKey("auto_grid")
        val shareYoutubeLinks = booleanPreferencesKey("share_youtube_links")
        val showNerdStats = booleanPreferencesKey("nerd_stats")
        val showQuality = booleanPreferencesKey("show_quality")
        val squareVideoCovers = booleanPreferencesKey("square_video_covers")
        val lyricsOnMobileData = booleanPreferencesKey("lyrics_on_mobile_data")
        val bestPartButton = booleanPreferencesKey("best_part_button")
        val showVideoSwitch = booleanPreferencesKey("show_video_switch")
        val holdSeekSeconds = intPreferencesKey("hold_seek_seconds")
        val canvasWithDownloads = booleanPreferencesKey("canvas_with_downloads")
        val canvasWithDownloadsCellular = booleanPreferencesKey("canvas_with_downloads_cellular")
        val audioQuality = stringPreferencesKey("audio_quality")
        val cellularQuality = stringPreferencesKey("cellular_quality")
        val premiumStream = booleanPreferencesKey("premium_stream")
        val autoplay = booleanPreferencesKey("autoplay")
        val autoplaySource = stringPreferencesKey("autoplay_source")
        val replayCard = stringPreferencesKey("replay_card")
        val radioSongsOnly = booleanPreferencesKey("radio_songs_only")
        val songsEverywhere = booleanPreferencesKey("songs_everywhere")
        val showTrackLength = booleanPreferencesKey("show_track_length")
        val audioDiagnostics = booleanPreferencesKey("audio_diagnostics")
        val searchKeyboard = booleanPreferencesKey("search_keyboard")
        val doubleTapSeekSeconds = intPreferencesKey("double_tap_seek_seconds")
        val stopOnSwipeAway = booleanPreferencesKey("stop_on_swipe_away")
        val dataSaver = booleanPreferencesKey("data_saver")
        val videoContinues = booleanPreferencesKey("video_continues")
        val lossless = booleanPreferencesKey("lossless")
        val losslessLocal = booleanPreferencesKey("lossless_local")
        val normalize = booleanPreferencesKey("normalize")
        val skipSilence = booleanPreferencesKey("skip_silence")
        val mix = booleanPreferencesKey("mix")
        val mixSeconds = intPreferencesKey("mix_seconds")
        val mixAuto = booleanPreferencesKey("mix_auto")
        val mixBeatMatch = booleanPreferencesKey("mix_beat_match")
        val mixKeepAlbums = booleanPreferencesKey("mix_keep_albums")
        val mixTempoOnCellular = booleanPreferencesKey("mix_tempo_cellular")
        /** 1.8.8 ([MixPrefs.automix]). */
        val mixAutomix = booleanPreferencesKey("mix_automix")
        val contentCountry = stringPreferencesKey("content_country")
        val videoMaxHeight = intPreferencesKey("video_max_height")
        val cacheSizeMb = intPreferencesKey("cache_size_mb")
        val downloadWifiOnly = booleanPreferencesKey("download_wifi_only")
        val downloadLikes = booleanPreferencesKey("download_likes")
        val smartDownloads = booleanPreferencesKey("smart_downloads")
        val smartDownloadGb = floatPreferencesKey("smart_download_gb")
        val offlineGb = floatPreferencesKey("offline_gb")
        val smartDownloadsCellular = booleanPreferencesKey("smart_downloads_cellular")
        val eq = stringPreferencesKey("eq")
        val homeLayout = stringPreferencesKey("home_layout")
        val autoAddSections = booleanPreferencesKey("auto_add_sections")
        val homeHideKinds = stringPreferencesKey("home_hide_kinds")
        val searchSections = stringPreferencesKey("search_sections")
        val searchChips = stringPreferencesKey("search_chips")
        val homeHeader = stringPreferencesKey("home_header")
        val homeHeaderHeight = stringPreferencesKey("home_header_height")
        val homeHeaderPicture = stringPreferencesKey("home_header_picture")
        val replayHours = booleanPreferencesKey("replay_hours")
        val greetingText = stringPreferencesKey("greeting_text")
        val greetingShowName = booleanPreferencesKey("greeting_show_name")
        val homeShortcuts = stringPreferencesKey("home_shortcuts")
        val homeRecentTiles = intPreferencesKey("home_recent_tiles")
        val homePlaylists = stringPreferencesKey("home_playlists")
        val homeCustomizeButton = booleanPreferencesKey("home_customize_button")
        val homeContinue = booleanPreferencesKey("home_continue")
        val quickPicksRadio = booleanPreferencesKey("quick_picks_radio")
        val speedDialYouTubeOnly = booleanPreferencesKey("speed_dial_youtube_only")
        val homeCustomizeTopButton = booleanPreferencesKey("home_customize_top_button")
        val homePodcastsButton = booleanPreferencesKey("home_podcasts_button")
        val fontChoice = stringPreferencesKey("font_choice")
        val appFontName = stringPreferencesKey("app_font_name")
        val fontStamp = longPreferencesKey("font_stamp")
        val lyricsFont = stringPreferencesKey("lyrics_font")
        val lyricsFontName = stringPreferencesKey("lyrics_font_name")
        val textScale = floatPreferencesKey("text_scale")
        val corners = stringPreferencesKey("corners")
        val cornerScale = floatPreferencesKey("corner_scale")
        val songShape = stringPreferencesKey("cover_shape_songs")
        val albumShape = stringPreferencesKey("cover_shape_albums")
        val artistShape = stringPreferencesKey("cover_shape_artists")
        val playerShape = stringPreferencesKey("cover_shape_player")
        val buttonShape = stringPreferencesKey("button_shape")
        val playOutlined = booleanPreferencesKey("play_outlined")
        val typeClassic = booleanPreferencesKey("type_classic")
        val controlsClassic = booleanPreferencesKey("controls_classic")
        val tabTint = stringPreferencesKey("tab_icon_tint")
        val tabLineHidden = booleanPreferencesKey("tab_line_hidden")
        val typeWeight = stringPreferencesKey("type_weight")
        val typeSpacing = stringPreferencesKey("type_spacing")
        val titleFont = stringPreferencesKey("title_font")
        val playerTitleWeight = stringPreferencesKey("player_title_weight")
        val uiDensity = stringPreferencesKey("ui_density")
        val titleSize = stringPreferencesKey("title_size")
        val cardSize = stringPreferencesKey("card_size")
        val reduceMotion = booleanPreferencesKey("reduce_motion")
        val navStyle = stringPreferencesKey("nav_style")
        val navLabels = stringPreferencesKey("nav_labels")
        val navHideOnScroll = booleanPreferencesKey("nav_hide_on_scroll")
        val navTabs = stringPreferencesKey("nav_tabs")
        val tabNames = stringPreferencesKey("tab_names")
        val navBarSize = stringPreferencesKey("nav_bar_size")
        val navBarFill = stringPreferencesKey("nav_bar_fill")
        val swipeTabs = booleanPreferencesKey("swipe_tabs")
        val miniPlayerJoined = booleanPreferencesKey("mini_player_joined")
        val localSections = stringPreferencesKey("local_sections")
        val localSort = stringPreferencesKey("local_sort")
        val startTab = stringPreferencesKey("start_tab")
        val miniPlayerStyle = stringPreferencesKey("mini_player_style")
        val miniSkipButtons = booleanPreferencesKey("mini_skip_buttons")
        val miniPrevButton = booleanPreferencesKey("mini_prev_button")
        val miniProgress = stringPreferencesKey("mini_progress")
        val miniProgressColor = stringPreferencesKey("mini_progress_color")
        val miniFillStrength = floatPreferencesKey("mini_fill_strength")
        val miniCoverColor = booleanPreferencesKey("mini_cover_color")
        val miniLargeCover = booleanPreferencesKey("mini_large_cover")
        val playRing = booleanPreferencesKey("play_ring")
        val miniPlayButton = booleanPreferencesKey("mini_play_button")
        val playingInPageColor = booleanPreferencesKey("playing_page_color")
        val playerBackground = stringPreferencesKey("player_background")
        val playerBackdropShow = floatPreferencesKey("player_backdrop_show")
        val playerArtCorners = intPreferencesKey("player_art_corners")
        val transportStyle = stringPreferencesKey("transport_style")
        val coverSize = stringPreferencesKey("cover_size")
        val scrubberStyle = stringPreferencesKey("scrubber_style")
        val artShrinkOnPause = booleanPreferencesKey("art_shrink_on_pause")
        val showOutputDevice = booleanPreferencesKey("show_output_device")
        val lyricsAlign = stringPreferencesKey("lyrics_align")
        val playerLayout = stringPreferencesKey("player_layout")
        val vinylTonearm = booleanPreferencesKey("vinyl_tonearm")
        val vinylTonearmStyle = stringPreferencesKey("vinyl_tonearm_style")
        val playerDeck = stringPreferencesKey("player_deck")
        val playerButtons = stringPreferencesKey("player_buttons")
        val sessionButtons = stringPreferencesKey("session_buttons")
        val scrubberColor = stringPreferencesKey("scrubber_color")
        val playerTitleAlign = stringPreferencesKey("player_title_align")
        val playerTitleSize = stringPreferencesKey("player_title_size")
        val playerTitleScroll = booleanPreferencesKey("player_title_scroll")
        val playerTimes = stringPreferencesKey("player_times")
        val meshSpeed = floatPreferencesKey("mesh_speed")
        val meshIntensity = floatPreferencesKey("mesh_intensity")
        val playerBlur = floatPreferencesKey("player_blur")
        val canvasFillsBackground = booleanPreferencesKey("canvas_fills_background")
        val scrubberThickness = floatPreferencesKey("scrubber_thickness")
        val scrubberThumb = stringPreferencesKey("scrubber_thumb")
        val volumeMatchesProgress = booleanPreferencesKey("volume_matches_progress")
        val playerHandle = booleanPreferencesKey("player_handle")
        val hideStatusBarPlayer = booleanPreferencesKey("hide_status_bar_player")
        val playerNavBand = booleanPreferencesKey("player_nav_band")
        val visualizer = stringPreferencesKey("visualizer")
        val visualizerColor = stringPreferencesKey("visualizer_color")
        val lyricsStyle = stringPreferencesKey("lyrics_style")
        val lyricsBlurAmount = floatPreferencesKey("lyrics_blur_amount")
        val lyricsSpacing = floatPreferencesKey("lyrics_spacing")
        val lyricsOthersAlpha = floatPreferencesKey("lyrics_others_alpha")
        val lyricsSungColor = stringPreferencesKey("lyrics_sung_color")
        val lyricsSungCustom = intPreferencesKey("lyrics_sung_custom")
        val lyricsOtherColor = stringPreferencesKey("lyrics_other_color")
        val lyricsOtherCustom = intPreferencesKey("lyrics_other_custom")
        val lyricsWeight = stringPreferencesKey("lyrics_weight")
        val lyricsBackingSize = floatPreferencesKey("lyrics_backing_size")
        val lyricsShadow = booleanPreferencesKey("lyrics_shadow")
        val lyricsUppercase = booleanPreferencesKey("lyrics_uppercase")
        val lyricsAhead = stringPreferencesKey("lyrics_ahead")
        val lyricsPosition = stringPreferencesKey("lyrics_position")
        val lyricsExtraSize = floatPreferencesKey("lyrics_extra_size")
        val lyricsExtraColor = stringPreferencesKey("lyrics_extra_color")
        val lyricsExtraItalic = booleanPreferencesKey("lyrics_extra_italic")
        val lyricsExtraPlace = stringPreferencesKey("lyrics_extra_place")
        val lyricsBackground = stringPreferencesKey("lyrics_background")
        val immersiveBackground = stringPreferencesKey("immersive_background")
        val lyricsBgColor = intPreferencesKey("lyrics_bg_color")
        val lyricsBgColor2 = intPreferencesKey("lyrics_bg_color2")
        val lyricsEverywhere = booleanPreferencesKey("lyrics_everywhere")
        val lyricsGapMark = stringPreferencesKey("lyrics_gap_mark")
        val lyricsStripAlign = stringPreferencesKey("lyrics_strip_align")
        val lyricsStripTwoLines = booleanPreferencesKey("lyrics_strip_two_lines")
        // 1.8.0 lyrics look (#253): the parts of [LyricsLookPrefs] a Style used to fix; unset follows the Style.
        val lyricsMotion = stringPreferencesKey("lyrics_motion")
        val lyricsWordByWord = booleanPreferencesKey("lyrics_word_by_word")
        val lyricsCard = booleanPreferencesKey("lyrics_card")
        val lyricsHalo = booleanPreferencesKey("lyrics_halo")
        val lyricsBoldLines = booleanPreferencesKey("lyrics_bold_lines")
        val lyricsParts: List<Pair<Preferences.Key<*>, Char>> by lazy {
            listOf(lyricsMotion to 's', lyricsWordByWord to 'b', lyricsCard to 'b', lyricsHalo to 'b', lyricsBoldLines to 'b')
        }
        val mergeLikedVideos = booleanPreferencesKey("merge_liked_videos")
        val hideStatusBar = booleanPreferencesKey("hide_status_bar")
        val volumeControl = stringPreferencesKey("volume_control")
        val appVolume = floatPreferencesKey("app_volume")

        /** Lyrics, your way (1.7.5): in Reset look, a Look, and the Lyrics page's own reset. */
        val lyricsLook: List<Pair<Preferences.Key<*>, Char>> by lazy {
            listOf(
                lyricsStyle to 's', lyricsBlurAmount to 'f', lyricsSpacing to 'f', lyricsOthersAlpha to 'f', lyricsSungColor to 's',
                lyricsSungCustom to 'i', lyricsOtherColor to 's', lyricsOtherCustom to 'i', lyricsWeight to 's', lyricsBackingSize to 'f',
                lyricsShadow to 'b', lyricsUppercase to 'b', lyricsAhead to 's', lyricsPosition to 's', lyricsExtraSize to 'f',
                lyricsExtraColor to 's', lyricsExtraItalic to 'b', lyricsExtraPlace to 's', lyricsBackground to 's', immersiveBackground to 's',
                lyricsBgColor to 'i', lyricsBgColor2 to 'i', lyricsEverywhere to 'b', lyricsStripAlign to 's', lyricsStripTwoLines to 'b',
                lyricsGapMark to 's', lyricsMotionSpeed to 'f',
            ) + lyricsParts
        }
        val coverTap = stringPreferencesKey("cover_tap")
        val coverSwipeLeft = stringPreferencesKey("cover_swipe_left")
        val coverSwipeRight = stringPreferencesKey("cover_swipe_right")
        val coverSwipeUp = stringPreferencesKey("cover_swipe_up")
        val coverDoubleTap = stringPreferencesKey("cover_double_tap")
        val coverLongPress = stringPreferencesKey("cover_long_press")
        val miniSwipeLeft = stringPreferencesKey("mini_swipe_left")
        val miniSwipeRight = stringPreferencesKey("mini_swipe_right")
        val miniSwipeDown = stringPreferencesKey("mini_swipe_down")
        val miniSwipeUp = stringPreferencesKey("mini_swipe_up")
        val libraryView = stringPreferencesKey("library_view")
        val libraryViews = stringPreferencesKey("library_views")
        val libraryColumns = stringPreferencesKey("library_columns")
        val librarySubtitles = booleanPreferencesKey("library_subtitles")
        val libraryStartTab = stringPreferencesKey("library_start_tab")
        val libraryTiles = stringPreferencesKey("library_tiles")
        val libraryPlaylistsFirst = booleanPreferencesKey("library_playlists_first")
        val playlistHeroCover = booleanPreferencesKey("playlist_hero_cover")
        val frostedPages = booleanPreferencesKey("frosted_pages")
        val replayThemeColors = booleanPreferencesKey("replay_theme_colors")
        // 1.7.8: the player's look ([ViewLook]) and Prism's behaviour ([BehaviorPrefs]).
        val panelPlayer = stringPreferencesKey("panel_player")
        val queueHeadings = booleanPreferencesKey("queue_headings")
        val queueDjChip = booleanPreferencesKey("queue_dj_chip")
        val castMark = booleanPreferencesKey("cast_mark")
        val immersiveVideo = booleanPreferencesKey("immersive_video")
        val bleedFit = stringPreferencesKey("bleed_fit")
        /** #488, #559 (1.8.8.5): [ViewLook.listRows]. */
        val listRows = stringPreferencesKey("list_rows")
        val coverFlight = booleanPreferencesKey("cover_flight")
        val videoControlsHide = booleanPreferencesKey("video_controls_hide")
        val lockPortrait = booleanPreferencesKey("lock_portrait")
        val gesturesEverywhere = booleanPreferencesKey("player_gestures_everywhere")
        val pageSlide = booleanPreferencesKey("page_slide")
        val tabBarPosition = stringPreferencesKey("tab_bar_position")
        // 1.8.0 ([TvPrefs]).
        val tvAmbientMinutes = intPreferencesKey("tv_ambient_minutes")
        val deskMode = booleanPreferencesKey("desk_mode")
        val tvLyricsScale = floatPreferencesKey("tv_lyrics_scale")
    val tvWelcomed = booleanPreferencesKey("tv_welcomed")
        val tvHomeLayout = stringPreferencesKey("tv_home_layout")
        val tvBackdropDim = intPreferencesKey("tv_backdrop_dim")
        val tvAmbientBlack = booleanPreferencesKey("tv_ambient_black")
        val tvBackdropStyle = stringPreferencesKey("tv_backdrop_style")
        val pauseOnMute = booleanPreferencesKey("pause_on_mute")
        val pipMode = stringPreferencesKey("pip_mode")
        val panelSwipes = booleanPreferencesKey("panel_swipes")
        val recentShows = stringPreferencesKey("recent_shows")
        val quickPicksSource = stringPreferencesKey("quick_picks_source")
        val speedDialYoursFirst = booleanPreferencesKey("speed_dial_yours_first")
        val accountSavedAt = longPreferencesKey("account_saved_at")
        val autoplayNoRepeats = booleanPreferencesKey("autoplay_no_repeats")
        /** #461 (1.8.8.5): [BehaviorPrefs.ownInMix]. */
        val ownInMix = stringPreferencesKey("own_in_mix")
        val radioNewness = floatPreferencesKey("radio_tune_newness")
        val radioDepth = floatPreferencesKey("radio_tune_depth")
        val radioEnergy = floatPreferencesKey("radio_tune_energy")
        // 1.8.2 requests ([BehaviorPrefs.autoplayMaxMinutes] and on; [ViewLook.coverFlightBack] and on).
        val autoplayMaxMinutes = intPreferencesKey("autoplay_max_minutes")
        val noVideoOnData = booleanPreferencesKey("no_video_on_data")
        val gesturesUnderLyrics = booleanPreferencesKey("player_gestures_under_lyrics")
        val playerRemembersPage = booleanPreferencesKey("player_remembers_page")
        val lyricsSteady = booleanPreferencesKey("lyrics_steady")
        val coverFlightBack = booleanPreferencesKey("cover_flight_back")
        val videoButtonsHide = booleanPreferencesKey("video_buttons_hide")
        val bleedRoomy = booleanPreferencesKey("bleed_roomy")
        val queueLengths = booleanPreferencesKey("queue_lengths")
        val queuePlayedMoves = booleanPreferencesKey("queue_played_moves")
        val queueTidy = booleanPreferencesKey("queue_tidy")
        val embeddedLyrics = booleanPreferencesKey("embedded_lyrics")
        val localSkipFolders = stringPreferencesKey("local_skip_folders")
        val keptPlaylists = stringPreferencesKey("kept_playlists")
        val queueLocked = booleanPreferencesKey("queue_locked")
        val scrollShowsControls = booleanPreferencesKey("scroll_shows_controls")
        val playlistGenres = booleanPreferencesKey("playlist_genres")
        val artistBio = booleanPreferencesKey("artist_bio")
        val artistYou = booleanPreferencesKey("artist_you")
        val artistEssentials = booleanPreferencesKey("artist_essentials")
        val artistLiked = booleanPreferencesKey("artist_liked")
        val screenFades = booleanPreferencesKey("screen_fades")
        val crossfadeMark = booleanPreferencesKey("crossfade_mark")
        val blendCovers = booleanPreferencesKey("blend_covers")
        val buttonsPill = booleanPreferencesKey("player_buttons_pill")
        // 1.8.1 ([ViewLook.crossfadeShape]).
        val crossfadeShape = booleanPreferencesKey("crossfade_shape")
        // 1.8.1 requests ([ViewLook.downloadsAlbums], [ViewLook.artistLinks], [ViewLook.backdropFade]).
        val downloadsAlbums = booleanPreferencesKey("downloads_albums")
        val artistLinks = booleanPreferencesKey("player_artist_links")
        val backdropFade = booleanPreferencesKey("backdrop_fade")
        /** 1.8.1 (#216, [BehaviorPrefs.explicitContent]). */
        val explicitContent = stringPreferencesKey("explicit_content")
        /** 1.8.9.6 (I294, #810, [BehaviorPrefs.preferExplicit]). */
        val preferExplicit = booleanPreferencesKey("prefer_explicit")
        val videoAsSong = booleanPreferencesKey("video_as_song")
        val skipAiSongs = booleanPreferencesKey("skip_ai_songs")
        /** 1.9.0 ([BehaviorPrefs.swipeFeed]). */
        val swipeFeed = booleanPreferencesKey("swipe_feed")
        // 1.8.1 ([ViewLook.replayGraph], [ViewLook.replayStoryFont]; [BehaviorPrefs]' history choices).
        val replayGraph = stringPreferencesKey("replay_card_graph")
        val replayStoryFont = booleanPreferencesKey("replay_story_font")
        // 1.8.2 ([ViewLook.glass], [ViewLook.gradientDepth]).
        val glassBlur = floatPreferencesKey("glass_blur")
        val glassFrost = floatPreferencesKey("glass_frost")
        val glassMore = booleanPreferencesKey("glass_more")
        val gradientDepth = floatPreferencesKey("player_gradient_depth")
        val historyPausedUntil = longPreferencesKey("history_paused_until")
        val playCountSeconds = intPreferencesKey("play_count_seconds")
        val playCountOnAccount = booleanPreferencesKey("play_count_account")
        val lockScreen = booleanPreferencesKey("lock_screen_player")
        val lockScreenLayout = stringPreferencesKey("lock_screen_layout")
        val lockScreenVolume = booleanPreferencesKey("lock_screen_volume")
        val lockScreenLike = booleanPreferencesKey("lock_screen_like")
        val lockScreenOutput = booleanPreferencesKey("lock_screen_output")
        val lockScreenRepeat = booleanPreferencesKey("lock_screen_repeat")
        val lockScreenUpNext = booleanPreferencesKey("lock_screen_up_next")
        val lockScreenPaused = stringPreferencesKey("lock_screen_paused")
        val lockScreenHideSong = booleanPreferencesKey("lock_screen_hide_song")
        // 1.8.4 ([BehaviorPrefs.rowSwipes] and on; [ViewLook.lockScreenPlayerLook], [ViewLook.albumHeroCover]).
        val rowSwipes = booleanPreferencesKey("row_swipes")
        val lyricsOffsetMs = intPreferencesKey("lyrics_offset_ms")
        val keepShuffle = booleanPreferencesKey("keep_shuffle")
        val shuffleButton = stringPreferencesKey("shuffle_button")
        val addToQueue = stringPreferencesKey("add_to_queue")
        val tapSong = stringPreferencesKey("tap_song")
        val playedTap = stringPreferencesKey("played_tap")
        val queueTapSkips = booleanPreferencesKey("queue_tap_skips")
        val carLyricsLines = stringPreferencesKey("car_lyrics_lines")
        // 1.8.8.5 (#616, [BehaviorPrefs.carScreenOn]).
        val carScreenOn = booleanPreferencesKey("car_screen_on")
        val carDeviceKey = stringPreferencesKey("car_device_key")
        val carDeviceName = stringPreferencesKey("car_device_name")
        val carFolders = stringPreferencesKey("car_folders")
        // 1.8.8.5 (#484, [BehaviorPrefs.playerScreenOn]).
        val playerScreenOn = booleanPreferencesKey("player_screen_on")
        // 1.8.8.5 (#422, [BehaviorPrefs.sidewaysVideoFull]).
        val sidewaysVideoFull = booleanPreferencesKey("sideways_video_full")
        // 1.8.9.6 (#805, [PlayerPrefs.videoFillFullscreen]).
        val videoFillFullscreen = booleanPreferencesKey("video_fill_fullscreen")
        // 1.8.9.6 (I321, #622, [PlayerPrefs.showPlayingFromPlaylist]).
        val showPlayingFromPlaylist = booleanPreferencesKey("show_playing_from_playlist")
        // 1.9.0 (I302, #815, [PlayerPrefs.coverSharp]).
        val playerCoverSharp = booleanPreferencesKey("player_cover_sharp")
        val locatePlaying = booleanPreferencesKey("locate_playing")
        // 1.8.5 ([BehaviorPrefs.recapNotify] and on).
        val recapNotify = booleanPreferencesKey("recap_notify")
        val milestoneNotify = booleanPreferencesKey("milestone_notify")
        val finishLyric = booleanPreferencesKey("finish_lyric")
        val faceDownPause = booleanPreferencesKey("face_down_pause")
        val faceDownStayPaused = booleanPreferencesKey("face_down_stay_paused")
        val faceDownSensitivity = intPreferencesKey("face_down_sensitivity")
        val pauseOnDuck = booleanPreferencesKey("pause_on_duck")
        /** I297 (1.8.9.6, [BehaviorPrefs.carHoldSeeks]). */
        val carHoldSeeks = booleanPreferencesKey("car_hold_seeks")
        val lyricsCoverPlays = booleanPreferencesKey("lyrics_cover_plays")
        val smoothScrolling = booleanPreferencesKey("smooth_scrolling")
        /** #614 (1.8.8.5, [BehaviorPrefs.performanceKeeps]): part names, comma-separated. */
        val performanceKeeps = stringPreferencesKey("performance_keeps")
        /** I55 (1.8.9, [BehaviorPrefs.spotifyMobileData]): daily Spotify re-read on mobile data too. */
        val spotifyMobileData = booleanPreferencesKey("spotify_mobile_data")
        /** Phone/desktop sync ([BehaviorPrefs.syncLookSettings]): Looks and settings kept the same across synced devices. */
        val syncLookSettings = booleanPreferencesKey("sync_look_settings")
        /** 1.8.7.6 ([BehaviorPrefs.supported]). */
        val supported = booleanPreferencesKey("supported")
        // 1.8.6 ([CanvasPrefs], in [BehaviorPrefs]).
        val canvasCovers = booleanPreferencesKey("canvas_covers")
        val canvasUseVideos = booleanPreferencesKey("canvas_use_videos")
        val canvasVideoFirst = booleanPreferencesKey("canvas_video_first")
        val canvasKeepControls = booleanPreferencesKey("canvas_keep_controls")
        val canvasLyrics = booleanPreferencesKey("canvas_lyrics")
        val canvasLighter = booleanPreferencesKey("canvas_lighter")
        // 1.9.0 (I336, #831, [CanvasPrefs.edgeCover]).
        val canvasEdgeCover = booleanPreferencesKey("canvas_edge_cover")
        val canvasVideosCellular = booleanPreferencesKey("canvas_videos_cellular")
        /** 1.8.7.6 ([CanvasPrefs.spotifyFirst], [CanvasPrefs.spotifyOffered]). */
        val canvasSpotifyFirst = booleanPreferencesKey("canvas_spotify_first")
        val canvasSpotifyOffered = booleanPreferencesKey("canvas_spotify_offered")
        /** 1.8.8.5 (#550, [CanvasPrefs.movesInSaver]). */
        val canvasMovesInSaver = booleanPreferencesKey("canvas_moves_in_saver")
        /** 1.8.8.5 (#596, [CanvasPrefs.immersiveSource]). */
        val canvasImmersiveSource = stringPreferencesKey("canvas_immersive_source")
        // 1.8.9.5 (plan §12.11: every new setting's key in one commit, so helpers never share this file).
        val lyricsOnVideos = booleanPreferencesKey("lyrics_on_videos")
        val floatingLyrics = booleanPreferencesKey("floating_lyrics")
        val floatingLyricsPlace = stringPreferencesKey("floating_lyrics_place")
        val floatingLyricsSize = floatPreferencesKey("floating_lyrics_size")
        val lyricsSingScore = booleanPreferencesKey("lyrics_sing_score")
        val carLyricsTranslation = booleanPreferencesKey("car_lyrics_translation")
        val lyricsMotionSpeed = floatPreferencesKey("lyrics_motion_speed")
        val eqCompatible = booleanPreferencesKey("eq_compatible")
        val navBarTint = stringPreferencesKey("nav_bar_tint")
        val canvasBrightness = floatPreferencesKey("canvas_brightness")
        val screenSpeed = stringPreferencesKey("screen_speed")
        val libraryHiddenTabs = stringPreferencesKey("library_hidden_tabs")
        val libraryHideButtons = stringPreferencesKey("library_hide_buttons")
        val playlistLengthFormat = stringPreferencesKey("playlist_length_format")
        val playlistMirror = booleanPreferencesKey("playlist_mirror")
        val playlistMirrorOffered = booleanPreferencesKey("playlist_mirror_offered")
        val libraryFoldersLast = booleanPreferencesKey("library_folders_last")
        val libraryLastTab = stringPreferencesKey("library_last_tab")
        val speedDialRows = intPreferencesKey("speed_dial_rows")
        // 1.9.0 (I316, #826, [HomePrefs.youtubeOnly]).
        val homeYoutubeOnly = booleanPreferencesKey("home_youtube_only")
        val lockScreenPlayerLook = booleanPreferencesKey("lock_screen_player_look")
        val albumHeroCover = booleanPreferencesKey("album_hero_cover")
        // 1.8.0 player editor ([PlayerParts]): the hidden parts are part of a Look, the menu's choices aren't.
        val playerHiddenParts = stringPreferencesKey("player_hidden_parts")
        val playerMenuHidden = stringPreferencesKey("player_menu_hidden")
        val playerMenuTiles = stringPreferencesKey("player_menu_tiles")
        // 1.7.8 ([SoundPrefs]).
        val crossfadeCurve = stringPreferencesKey("crossfade_curve")
        val normalizeTarget = intPreferencesKey("normalize_target")
        val normalizeAlbums = booleanPreferencesKey("normalize_albums")
        val musicSpeedDefault = floatPreferencesKey("music_speed")
        val musicPitchDefault = intPreferencesKey("music_pitch")
        val skipSilenceEpisodes = booleanPreferencesKey("skip_silence_episodes")
        val sleepFade = intPreferencesKey("sleep_fade")
        val pauseFade = booleanPreferencesKey("pause_fade")
        /** 1.8.1 (#314, [SoundPrefs.ownLossyFiles]). */
        val ownLossyFiles = booleanPreferencesKey("own_lossy_files")
        /** 1.8.8 ([SoundPrefs.skipBlend]). */
        val skipBlend = booleanPreferencesKey("skip_blend")
        val performanceMode = booleanPreferencesKey("performance_mode")
        /** The Home card offering Performance mode on a slower phone was answered (either way). */
        val performanceOffered = booleanPreferencesKey("performance_offered")

        /** Everything the "Reset look" button puts back. */
        val look: List<Preferences.Key<*>> by lazy {
            listOf(
                fontChoice, textScale, corners, uiDensity, titleSize, cardSize, reduceMotion, navStyle, navLabels, navHideOnScroll,
                navTabs, startTab, miniPlayerStyle, miniSkipButtons, miniPrevButton, miniPlayButton, miniProgress, miniProgressColor, miniFillStrength, miniCoverColor, miniLargeCover, playRing, playingInPageColor, playerBackground, playerBackdropShow, playerArtCorners, transportStyle,
                coverSize, scrubberStyle, artShrinkOnPause, showOutputDevice, lyricsAlign, libraryView, playlistHeroCover, frostedPages, replayThemeColors,
                immersiveArt, immersiveLyrics, immersiveControls, playerShuffleRepeat, lightStyle,
                playerLayout, vinylTonearm, vinylTonearmStyle, playerDeck, playerButtons, scrubberColor, playerTitleAlign, playerTitleSize, playerTitleScroll,
                playerTimes, meshSpeed, meshIntensity, playerBlur, canvasFillsBackground,
                scrubberThickness, scrubberThumb, volumeMatchesProgress, playerHandle, playerNavBand, visualizer, visualizerColor,
                lyricsBlur, lyricsScale, lyricsProgressLine, lyricsSourceButton, hideStatusBar, hideStatusBarPlayer,
                tabNames, navBarSize, navBarFill, miniPlayerJoined, libraryViews, libraryColumns, librarySubtitles,
                homeHeader, homeHeaderHeight,
                cornerScale, songShape, albumShape, artistShape, playerShape, buttonShape, playOutlined,
                typeWeight, typeSpacing, titleFont, tabTint, tabLineHidden, playerTitleWeight, typeClassic, controlsClassic,
                panelPlayer, queueHeadings, queueDjChip, castMark, immersiveVideo, bleedFit, coverFlight, videoControlsHide,
                coverFlightBack, videoButtonsHide, bleedRoomy, queueLengths, queuePlayedMoves, queueTidy,
                crossfadeMark, blendCovers, buttonsPill, playerHiddenParts, crossfadeShape,
                downloadsAlbums, artistLinks, backdropFade,
                crossfadeMark, blendCovers, buttonsPill, playerHiddenParts, crossfadeShape, replayGraph, replayStoryFont,
                glassBlur, glassFrost, glassMore, gradientDepth,
                lockScreenPlayerLook, albumHeroCover, listRows,
                // 1.8.9.5 (I184, I138, L1).
                navBarTint, canvasBrightness, lyricsOnVideos,
            ) + lyricsLook.map { it.first }
        }

        /**
         * What a Look holds (1.7.3): every key above and the colors, plus theme, glass, backgrounds and the lyrics' look,
         * each with the kind of value it stores (b, i, f, s), so a Look shared by someone else can only ever set these, and
         * only with the right kind of value. `LookTest` fails when a setting is in neither this list nor [notLook].
         */
        val lookSpec: List<Pair<Preferences.Key<*>, Char>> by lazy {
            listOf(
                themeMode to 's', pureBlack to 'b',
                colorSource to 's', accent to 'i', lightStyle to 's', accentExact to 'b', accentLight to 'i', spectrumPreset to 's',
                spectrumStops to 's', spectrumBands to 'b', surfaceTint to 's', surfaceTintStrength to 'f', surfaceColor to 'i', contrast to 's',
                artworkSwatch to 's', artworkVivid to 'b', artworkChange to 's', pageColors to 'b',
                liquidGlass to 'b', glassKind to 's', frostedGlass to 'b', frostedPages to 'b', backdrops to 's', backdropDim to 'f',
                backdropMotion to 'b', reduceMotion to 'b',
                fontChoice to 's', appFontName to 's', lyricsFont to 's', textScale to 'f', corners to 's', uiDensity to 's', titleSize to 's', cardSize to 's',
                navStyle to 's', navLabels to 's', navHideOnScroll to 'b', navTabs to 's', startTab to 's',
                tabNames to 's', navBarSize to 's', navBarFill to 's', miniPlayerJoined to 'b',
                miniPlayerStyle to 's', miniSkipButtons to 'b', miniPrevButton to 'b', miniPlayButton to 'b', miniProgress to 's', miniProgressColor to 's', miniFillStrength to 'f', miniCoverColor to 'b', miniLargeCover to 'b', playRing to 'b', playingInPageColor to 'b',
                playerBackground to 's', playerBackdropShow to 'f', playerArtCorners to 'i', transportStyle to 's', coverSize to 's',
                scrubberStyle to 's', artShrinkOnPause to 'b', showOutputDevice to 'b', fullBleedArtwork to 'b', videoFullBleed to 'b', hideVolumeBar to 'b',
                showPlayingFrom to 'b', showPlayingFromPlaylist to 'b', playerShuffleRepeat to 'b', immersiveArt to 's', immersiveLyrics to 's', immersiveControls to 'b',
                playerLayout to 's', vinylTonearm to 'b', vinylTonearmStyle to 's', playerDeck to 's', playerButtons to 's', scrubberColor to 's', playerTitleAlign to 's',
                playerTitleSize to 's', playerTitleScroll to 'b', playerTimes to 's', meshSpeed to 'f', meshIntensity to 'f', playerBlur to 'f',
                canvasFillsBackground to 'b', scrubberThickness to 'f', scrubberThumb to 's', visualizer to 's', visualizerColor to 's',
                volumeMatchesProgress to 'b', playerHandle to 'b', hideStatusBarPlayer to 'b', playerNavBand to 'b',
                lyricsAlign to 's', lyricsBlur to 'b', lyricsProgressLine to 'b', lyricsSourceButton to 'b', lyricsScale to 'f',
                libraryView to 's', libraryViews to 's', libraryColumns to 's', librarySubtitles to 'b', playlistHeroCover to 'b',
                homeHeader to 's', homeHeaderHeight to 's', replayThemeColors to 'b', replayCard to 's', hideStatusBar to 'b',
                cornerScale to 'f', songShape to 's', albumShape to 's', artistShape to 's', playerShape to 's', buttonShape to 's', playOutlined to 'b',
                typeWeight to 's', typeSpacing to 's', titleFont to 's', tabTint to 's', tabLineHidden to 'b', playerTitleWeight to 's', typeClassic to 'b', controlsClassic to 'b',
                panelPlayer to 's', queueHeadings to 'b', queueDjChip to 'b', castMark to 'b', immersiveVideo to 'b', bleedFit to 's', coverFlight to 'b',
                videoControlsHide to 'b', crossfadeMark to 'b', blendCovers to 'b', buttonsPill to 'b', playerHiddenParts to 's',
                crossfadeShape to 'b',
                coverFlightBack to 'b', videoButtonsHide to 'b', bleedRoomy to 'b', queueLengths to 'b', queuePlayedMoves to 'b', queueTidy to 'b',
                downloadsAlbums to 'b', artistLinks to 'b', backdropFade to 'b',
                crossfadeShape to 'b', replayGraph to 's', replayStoryFont to 'b',
                glassBlur to 'f', glassFrost to 'f', glassMore to 'b', gradientDepth to 'f',
                // 1.8.4 (D53, D55).
                lockScreenPlayerLook to 'b', albumHeroCover to 'b',
                // 1.8.8.5 (#488, #559).
                listRows to 's',
                // 1.8.9.5 (I184, I138, L1).
                navBarTint to 's', canvasBrightness to 'f', lyricsOnVideos to 'b',
            ) + lyricsLook
        }

        /** Settings that aren't part of a Look: what you listen to and how, your account, Home's contents. */
        val notLook: Set<String> by lazy {
            setOf(
                "performance_mode", "performance_offered", "share_youtube_links", "mix_keep_albums",
                "player_menu_hidden", "player_menu_tiles",
                "lyrics_file_words", "lyrics_file_translation",
                "merge_liked_videos", "volume_control", "app_volume", "speed_dial_youtube_only", "swipe_tabs",
                "onboarded", "new_install_look", "cookie", "visitor_data", "data_sync_id", "auth_user", "discord_presence", "account_name", "account_email",
                "account_avatar", "haptics", "immersive_player", "preload", "preload_cellular", "canvas_enabled", "canvas_on_cellular",
                "soft_spatial", "soft_spatial_amount", "lyrics_on_player", "lyrics_order", "lyrics_off", "prefer_synced", "skip_censored",
                "lyrics_translate", "lyrics_translate_to", "lyrics_translate_only", "romanize_lyrics", "romanize_all", "sing_cellular", "sing_always_ready",
                "sing_cache_mb", "dj_flow", "release_notifications", "rewind_notification", "web_remote", "handoff_available",
                "car_lyrics", "car_lyrics_style", "car_lyrics_on_phone", "car_lyrics_keep_title", "auto_grid", "nerd_stats",
                "show_quality", "square_video_covers", "lyrics_on_mobile_data", "best_part_button", "show_video_switch",
                "hold_seek_seconds", "canvas_with_downloads", "canvas_with_downloads_cellular", "audio_quality", "cellular_quality",
                "premium_stream", "autoplay", "autoplay_source", "radio_songs_only", "songs_everywhere", "show_track_length",
                "audio_diagnostics", "search_keyboard", "double_tap_seek_seconds", "stop_on_swipe_away", "data_saver",
                "video_continues", "lossless", "lossless_local", "normalize", "skip_silence", "mix", "mix_seconds", "mix_auto",
                "mix_beat_match", "mix_tempo_cellular", "content_country", "video_max_height", "cache_size_mb", "download_wifi_only",
                "download_likes", "smart_downloads", "smart_download_gb", "offline_gb", "smart_downloads_cellular", "eq",
                "home_layout", "auto_add_sections", "home_hide_kinds", "home_header_picture", "search_sections", "search_chips", "replay_hours", "greeting_text", "greeting_show_name", "home_shortcuts",
                "home_recent_tiles", "home_playlists", "home_customize_button", "home_continue", "quick_picks_radio",
                "home_customize_top_button", "home_podcasts_button", "font_stamp", "lyrics_font_name", "local_sections", "local_sort",
                "library_start_tab", "library_last_tab", "library_tiles", "library_playlists_first",
                // 1.7.4: what buttons and gestures do is how you use Prism, not how it looks.
                "session_buttons", "cover_tap", "cover_swipe_left", "cover_swipe_right", "cover_swipe_up", "cover_double_tap", "cover_long_press",
                "mini_swipe_left", "mini_swipe_right", "mini_swipe_down", "mini_swipe_up",
                // 1.7.8 ([BehaviorPrefs]).
                "lock_screen_player", "lock_screen_layout", "lock_screen_volume", "lock_screen_like", "lock_screen_output", "lock_screen_paused", "lock_screen_hide_song",
                "lock_screen_repeat", "lock_screen_up_next",
                "lock_portrait", "pause_on_mute", "pip_mode", "panel_swipes", "recent_shows", "queue_locked", "scroll_shows_controls", "playlist_genres", "artist_bio", "artist_you", "artist_essentials", "artist_liked", "screen_fades", "player_gestures_everywhere", "page_slide", "tab_bar_position",
                // 1.8.0 ([TvPrefs]): how Prism behaves on a TV and in desk mode.
                "tv_ambient_minutes", "desk_mode", "tv_lyrics_scale", "tv_welcomed", "tv_home_layout", "tv_backdrop_dim", "tv_ambient_black", "tv_backdrop_style",
                // 1.7.8 ([SoundPrefs]).
                "crossfade_curve", "normalize_target", "normalize_albums", "music_speed", "music_pitch",
                "skip_silence_episodes", "sleep_fade", "pause_fade",
                // 1.8.1 (#314): your own song files in place of the stream.
                "own_lossy_files",
                // 1.8.8 (#481): how a skip sounds, not a look.
                "skip_blend",
                // 1.8.8.5 (Q1): where Add to queue puts songs.
                "add_to_queue", "tap_song",
                // 1.8.9 (I96).
                "played_tap",
                // 1.8.9.5 (I231, #767).
                "queue_tap_skips",
                // 1.8.9.6 (I294, #810): which copy of a song plays.
                "prefer_explicit", "video_as_song",
                // 1.9.0 (I335): Skip AI-made songs.
                "skip_ai_songs",
                // 1.9.0: the swipe feed (preview), a way to find songs, not a look.
                "swipe_feed",
                // 1.8.8 (plan-mix §3.2): Automix, how songs meet, as the other mix keys.
                "mix_automix",
                // 1.8.1 (#216): what plays and shows, not a look.
                "explicit_content",
                // 1.8.2 (#349): where Home's Quick picks come from.
                "quick_picks_source", "speed_dial_yours_first", "account_saved_at",
                // 1.8.2 (#159): what radios play, not a look.
                "autoplay_no_repeats", "own_in_mix", "radio_tune_newness", "radio_tune_depth", "radio_tune_energy",
                // 1.8.2 (#299, #281, #282, #280): how Prism behaves, not how it looks.
                "autoplay_max_minutes", "no_video_on_data", "player_gestures_under_lyrics", "player_remembers_page", "lyrics_steady",
                // 1.8.2 (#344): where lyrics come from.
                "embedded_lyrics",
                // 1.8.2 (#207, #249): this phone's folders.
                "local_skip_folders",
                // 1.8.2 (#298): what stays downloaded.
                "kept_playlists",
                // 1.8.1 (#296, #263): what Prism keeps of your listening.
                "history_paused_until", "play_count_seconds", "play_count_account",
                // 1.8.4 (#406, #404, #416, D57, PR #400, D54): how Prism behaves, not how it looks.
                "row_swipes", "lyrics_offset_ms", "keep_shuffle", "shuffle_button", "car_lyrics_lines", "locate_playing",
                // 1.8.5: Replay's notices and game, pausing face down, and the small cover's tap over the lyrics (#464).
                "recap_notify", "milestone_notify", "finish_lyric", "face_down_pause", "face_down_stay_paused", "face_down_sensitivity", "lyrics_cover_plays",
                // 1.8.6 ([CanvasPrefs]): where a canvas comes from, its controls, its quality and its data: behaviour, not a look.
                "canvas_use_videos", "canvas_video_first", "canvas_keep_controls", "canvas_lighter", "canvas_videos_cellular", "canvas_edge_cover",
                "canvas_covers", "canvas_lyrics",
                // 1.8.7 (#336): the screen's refresh rate is the phone's own matter, not a look.
                "smooth_scrolling",
                // 1.8.8.5 (#614): what Performance mode leaves running is about the phone, like the mode itself.
                "performance_keeps",
                // 1.8.9 (I55): whether Spotify's daily re-read runs on mobile data too is about data usage, not a look.
                "spotify_mobile_data",
                // Phone/desktop sync (D3): whether Looks and settings are kept the same across devices is a choice about
                // syncing, never part of a Look.
                "sync_look_settings",
                // 1.8.7.6: "I've supported Prism" is the listener's word, never a Look's.
                "supported",
                // 1.8.7.6: where a canvas comes from (Spotify, with the listener's own sign-in), and its one-time offer.
                "canvas_spotify_first", "canvas_spotify_offered",
                // 1.8.8: whether Sing's button shows on the lyrics is how you use Sing, not a look.
                "lyrics_sing_button",
                // 1.8.8.5 (#616): the screen in a car without Android Auto, and which Bluetooth device is the car: this phone's own.
                "car_screen_on", "car_device_key", "car_device_name", "car_folders",
                // 1.8.8.5 (#550): Canvas moving in battery saver is about the phone's battery, not a look.
                "canvas_moves_in_saver",
                // 1.8.8.5 (#484): whether the player keeps the screen on is about this phone's screen, not a look.
                "player_screen_on",
                // 1.8.8.5 (#596): where Immersive's canvas comes from, like the rest of Canvas's sources: not a look.
                "canvas_immersive_source",
                // 1.8.8.5 (#422): whether a sideways video fills the screen by itself is how the player behaves, not a look.
                "sideways_video_full",
                // 1.8.9.6 (#805): whether a full-screen video fits or fills is how the player behaves, not a look.
                "video_fill_fullscreen",
                // 1.9.0 (I302, #815): the blurred cover drawn sharp; kept out of Looks, which hold how soft it is.
                "player_cover_sharp",
                // 1.8.9.5: a device permission (L2) and its place, the car (L3), the equalizer's kind (I103), the screen's
                // refresh (I139, like smooth_scrolling), Library's tabs and folders (I167, I168), Home's contents (I196).
                "floating_lyrics", "floating_lyrics_place", "floating_lyrics_size", "car_lyrics_translation", "eq_compatible", "screen_speed",
                "library_hidden_tabs", "library_hide_buttons", "library_folders_last", "speed_dial_rows", "pause_on_duck", "home_youtube_only",
                // 1.8.9.6 (I297, #812): what the car's held buttons do is how you use Prism, not a look.
                "car_hold_seeks",
                // 1.8.9.6 (I318, #659, #750): how a playlist's total length is formatted is a display preference, not a look.
                "playlist_length_format",
                // Sync 1b (1.9.0): Prism's playlists kept in the YouTube account, and its one question, are about the account.
                "playlist_mirror", "playlist_mirror_offered",
                // 1.9.0 Karaoke: Sing's score uses the microphone, a device permission, not a look.
                "lyrics_sing_score",
            )
        }
    }

    /** Every setting's stored name (for `LookTest`: each is either in a Look or listed as not). */
    val allKeyNames: Set<String> by lazy {
        K::class.java.declaredFields.filter { Preferences.Key::class.java.isAssignableFrom(it.type) }
            .mapNotNull { f -> f.isAccessible = true; (f.get(K) as? Preferences.Key<*>)?.name }.toSet()
    }

    /** Settings listed as not part of a Look ([K.notLook]). */
    val notLookNames: Set<String> get() = K.notLook

    /** What Reset look and Reset colors put back (every one of them is in a Look too). */
    val resetNames: Set<String> get() = (K.look + K.colors).map { it.name }.toSet()

    /** What a Look holds, by stored name, with each one's kind of value. */
    val lookKinds: Map<String, Char> by lazy { K.lookSpec.associate { (k, t) -> k.name to t } }

    private val lookKeysByName: Map<String, Preferences.Key<*>> by lazy { K.lookSpec.associate { (k, _) -> k.name to k } }

    /** The look settings that are set in [p], as tagged text ("b:1", "f:0.35", "s:SHARP"…); missing ones are at their defaults. */
    private fun lookOf(p: Preferences): Map<String, String> =
        K.lookSpec.mapNotNull { (k, _) -> p[k]?.let { v -> LookValue.tag(v)?.let { k.name to it } } }.toMap()

    /** The look settings set in [p] (as [lookValues] reads them), from one snapshot. */
    fun lookValuesOf(p: Preferences): Map<String, String> = lookOf(p)

    /** A new install's own defaults that are in a Look (1.8.7.6: Canvas full screen, the cover's flight both ways, the background's fade, the album pages' picture). */
    val newInstallLookNames: Set<String> by lazy { (NewInstall.on + NewInstall.motion + NewInstall.platformOn).filter { lookKinds[it] == 'b' }.toSet() }

    /**
     * Of the look settings [names] just put back to how Prism comes, those that are a new install's own defaults go on
     * where this phone's first run wrote them ([K.newInstallLook]); elsewhere nothing changes.
     */
    private fun putNewInstallLook(p: MutablePreferences, names: Collection<String>) {
        if (p[K.newInstallLook] != true) return
        names.forEach { if (it in newInstallLookNames) p[booleanPreferencesKey(it)] = true }
    }

    /**
     * Puts a Look's [values] in place of every look setting in [p] (those it doesn't set go back to their defaults: on a
     * phone whose first run wrote a new install's own defaults ([K.newInstallLook]), those are on).
     */
    @Suppress("UNCHECKED_CAST")
    private fun putLook(p: MutablePreferences, values: Map<String, String>) {
        K.lookSpec.forEach { (k, _) -> p.remove(k as Preferences.Key<Any>) }
        putNewInstallLook(p, newInstallLookNames)
        values.forEach { (name, tagged) ->
            val key = lookKeysByName[name] ?: return@forEach
            val v = LookValue.untag(tagged, lookKinds[name] ?: return@forEach) ?: return@forEach
            p[key as Preferences.Key<Any>] = v
        }
    }

    private inline fun <reified E : Enum<E>> Preferences.enum(key: Preferences.Key<String>, def: E): E =
        this[key]?.let { v -> enumValues<E>().firstOrNull { it.name == v } } ?: def

    /** A comma-separated list of enum names (unknown ones skipped); [def] when unset or nothing in it is known. */
    private inline fun <reified E : Enum<E>> Preferences.enumList(key: Preferences.Key<String>, def: List<E>): List<E> =
        this[key]?.split(',')?.mapNotNull { n -> enumValues<E>().firstOrNull { it.name == n } }?.distinct()?.ifEmpty { null } ?: def

    private fun read(p: Preferences): AppSettings {
        val d = AppSettings()
        return AppSettings(
            onboarded = p[K.onboarded] ?: d.onboarded,
            cookie = p[K.cookie] ?: "",
            visitorData = p[K.visitorData] ?: "",
            dataSyncId = p[K.dataSyncId] ?: "",
            authUser = p[K.authUser] ?: 0,
            discordPresence = p[K.discordPresence] ?: d.discordPresence,
            accountName = p[K.accountName] ?: "",
            accountEmail = p[K.accountEmail] ?: "",
            accountAvatar = p[K.accountAvatar] ?: "",
            themeMode = p.enum(K.themeMode, d.themeMode),
            pureBlack = p[K.pureBlack] ?: d.pureBlack,
            colorSource = p.enum(K.colorSource, d.colorSource),
            accent = p[K.accent] ?: d.accent,
            liquidGlass = p[K.liquidGlass] ?: d.liquidGlass,
            glassKind = p.enum(K.glassKind, d.glassKind),
            lightStyle = p.enum(K.lightStyle, d.lightStyle),
            accentExact = p[K.accentExact] ?: d.accentExact,
            accentLight = p[K.accentLight] ?: d.accentLight,
            spectrumPreset = p[K.spectrumPreset] ?: d.spectrumPreset,
            spectrumStops = p[K.spectrumStops]?.split(',')?.mapNotNull { it.trim().toLongOrNull(16)?.toInt() } ?: d.spectrumStops,
            spectrumBands = p[K.spectrumBands] ?: d.spectrumBands,
            surfaceTint = p.enum(K.surfaceTint, d.surfaceTint),
            surfaceTintStrength = p[K.surfaceTintStrength] ?: d.surfaceTintStrength,
            surfaceColor = p[K.surfaceColor] ?: d.surfaceColor,
            contrast = p.enum(K.contrast, d.contrast),
            artworkSwatch = p.enum(K.artworkSwatch, d.artworkSwatch),
            artworkVivid = p[K.artworkVivid] ?: d.artworkVivid,
            artworkChange = p.enum(K.artworkChange, d.artworkChange),
            pageColors = p[K.pageColors] ?: d.pageColors,
            frostedGlass = p[K.frostedGlass] ?: d.frostedGlass,
            haptics = p[K.haptics] ?: d.haptics,
            // Two switches again (1.8.1, owner): 1.8.0 made the cover and the video one, so the video's own button turned
            // the cover's edge-to-edge look on and off too. Each key is its own setting, as before 1.8.0.
            fullBleedArtwork = p[K.fullBleedArtwork] ?: d.fullBleedArtwork,
            videoFullBleed = p[K.videoFullBleed] ?: d.videoFullBleed,
            immersivePlayer = p[K.immersivePlayer] ?: d.immersivePlayer,
            immersiveArt = p.enum(K.immersiveArt, d.immersiveArt),
            immersiveLyrics = p.enum(K.immersiveLyrics, d.immersiveLyrics),
            immersiveControls = p[K.immersiveControls] ?: d.immersiveControls,
            preload = p.enum(K.preload, d.preload),
            preloadCellular = p[K.preloadCellular] ?: d.preloadCellular,
            hideVolumeBar = p[K.hideVolumeBar] ?: d.hideVolumeBar,
            showPlayingFrom = p[K.showPlayingFrom] ?: d.showPlayingFrom,
            spatial = p[K.spatial] ?: d.spatial,
            spatialAmount = p[K.spatialAmount] ?: d.spatialAmount,
            backdrops = p[K.backdrops]?.let { runCatching { json.decodeFromString<Map<String, String>>(it) }.getOrNull() } ?: d.backdrops,
            backdropDim = p[K.backdropDim] ?: d.backdropDim,
            backdropMotion = p[K.backdropMotion] ?: d.backdropMotion,
            preferSynced = p[K.preferSynced] ?: d.preferSynced,
            skipCensored = p[K.skipCensored] ?: d.skipCensored,
            romanize = p.enum(K.romanize, d.romanize),
            romanizeAll = p[K.romanizeAll] ?: d.romanizeAll,
            singOnCellular = p[K.singOnCellular] ?: d.singOnCellular,
            singAlwaysReady = p[K.singAlwaysReady] ?: d.singAlwaysReady,
            singCacheMb = p[K.singCacheMb] ?: d.singCacheMb,
            djFlow = p.enum(K.djFlow, d.djFlow),
            releaseNotifications = p[K.releaseNotifications] ?: d.releaseNotifications,
            rewindNotification = p[K.rewindNotification] ?: d.rewindNotification,
            webRemote = p[K.webRemote] ?: d.webRemote,
            handoffAvailable = p[K.handoffAvailable] ?: d.handoffAvailable,
            carLyrics = p[K.carLyrics] ?: d.carLyrics,
            carLyricsStyle = p.enum(K.carLyricsStyle, d.carLyricsStyle),
            carLyricsOnPhone = p[K.carLyricsOnPhone] ?: d.carLyricsOnPhone,
            carLyricsKeepTitle = p[K.carLyricsKeepTitle] ?: d.carLyricsKeepTitle,
            autoGrid = p[K.autoGrid] ?: d.autoGrid,
            shareYoutubeLinks = p[K.shareYoutubeLinks] ?: d.shareYoutubeLinks,
            showNerdStats = p[K.showNerdStats] ?: d.showNerdStats,
            showQuality = p[K.showQuality] ?: d.showQuality,
            squareVideoCovers = p[K.squareVideoCovers] ?: d.squareVideoCovers,
            bestPartButton = p[K.bestPartButton] ?: d.bestPartButton,
            showVideoSwitch = p[K.showVideoSwitch] ?: d.showVideoSwitch,
            holdSeekSeconds = p[K.holdSeekSeconds] ?: d.holdSeekSeconds,
            audioQuality = p.enum(K.audioQuality, d.audioQuality),
            cellularQuality = p.enum(K.cellularQuality, d.cellularQuality),
            premiumStream = p[K.premiumStream] ?: d.premiumStream,
            autoplay = p[K.autoplay] ?: d.autoplay,
            autoplaySource = p[K.autoplaySource]?.let { n -> AutoplaySource.entries.firstOrNull { it.name == n } } ?: d.autoplaySource,
            replayCard = p[K.replayCard] ?: d.replayCard,
            radioSongsOnly = p[K.radioSongsOnly] ?: d.radioSongsOnly,
            songsEverywhere = p[K.songsEverywhere] ?: d.songsEverywhere,
            showTrackLength = p[K.showTrackLength] ?: d.showTrackLength,
            audioDiagnostics = p[K.audioDiagnostics] ?: d.audioDiagnostics,
            searchKeyboard = p[K.searchKeyboard] ?: d.searchKeyboard,
            doubleTapSeekSeconds = p[K.doubleTapSeekSeconds] ?: d.doubleTapSeekSeconds,
            stopOnSwipeAway = p[K.stopOnSwipeAway] ?: d.stopOnSwipeAway,
            dataSaver = p[K.dataSaver] ?: d.dataSaver,
            videoContinues = p[K.videoContinues] ?: d.videoContinues,
            lossless = p[K.lossless] ?: d.lossless,
            losslessLocal = p[K.losslessLocal] ?: d.losslessLocal,
            normalize = p[K.normalize] ?: d.normalize,
            contentCountry = p[K.contentCountry] ?: d.contentCountry,
            skipSilence = p[K.skipSilence] ?: d.skipSilence,
            videoMaxHeight = p[K.videoMaxHeight] ?: d.videoMaxHeight,
            cacheSizeMb = p[K.cacheSizeMb] ?: d.cacheSizeMb,
            downloadWifiOnly = p[K.downloadWifiOnly] ?: d.downloadWifiOnly,
            downloadLikes = p[K.downloadLikes] ?: d.downloadLikes,
            smartDownloads = p[K.smartDownloads] ?: d.smartDownloads,
            smartDownloadGb = p[K.smartDownloadGb] ?: d.smartDownloadGb,
            offlineGb = p[K.offlineGb] ?: run {
                // The old smart downloads space and song cache add up to the new one (an unlimited cache counts as 20 GB).
                val cacheMb = p[K.cacheSizeMb] ?: d.cacheSizeMb
                (p[K.smartDownloadGb] ?: d.smartDownloadGb) + if (cacheMb <= 0) 20f else cacheMb / 1024f
            },
            smartDownloadsCellular = p[K.smartDownloadsCellular] ?: d.smartDownloadsCellular,
            eq = p[K.eq]?.let { runCatching { json.decodeFromString<EqSettings>(it) }.getOrNull() } ?: d.eq,
            autoAddSections = p[K.autoAddSections] ?: d.autoAddSections,
            searchSections = p[K.searchSections]?.let { SearchSection.parse(it) } ?: d.searchSections,
            searchChips = p[K.searchChips]?.split(',')?.filter { it.isNotBlank() } ?: d.searchChips,
            replayHours = p[K.replayHours] ?: d.replayHours,
            greetingText = p[K.greetingText] ?: d.greetingText,
            greetingShowName = p[K.greetingShowName] ?: d.greetingShowName,
            quickPicksRadio = p[K.quickPicksRadio] ?: d.quickPicksRadio,
            speedDialYouTubeOnly = p[K.speedDialYouTubeOnly] ?: d.speedDialYouTubeOnly,
            fontChoice = p[K.fontChoice]?.let { n -> FontChoice.entries.firstOrNull { it.name == FontChoice.upgrade(n) } } ?: d.fontChoice,
            appFontName = p[K.appFontName] ?: d.appFontName,
            fontStamp = p[K.fontStamp] ?: d.fontStamp,
            textScale = p[K.textScale] ?: d.textScale,
            corners = p.enum(K.corners, d.corners),
            shapes = ShapeLook(
                cornerScale = p[K.cornerScale],
                songs = p.enum(K.songShape, d.shapes.songs),
                albums = p.enum(K.albumShape, d.shapes.albums),
                artists = p.enum(K.artistShape, d.shapes.artists),
                player = p.enum(K.playerShape, d.shapes.player),
                button = p.enum(K.buttonShape, d.shapes.button),
                playOutlined = p[K.playOutlined] ?: d.shapes.playOutlined,
                classicControls = p[K.controlsClassic] ?: d.shapes.classicControls,
                tabTint = p.enum(K.tabTint, d.shapes.tabTint),
                tabLineHidden = p[K.tabLineHidden] ?: d.shapes.tabLineHidden,
            ),
            type = TypeLook(
                weight = p.enum(K.typeWeight, d.type.weight),
                spacing = p.enum(K.typeSpacing, d.type.spacing),
                titleFont = p[K.titleFont]?.let { n -> FontChoice.entries.firstOrNull { it.name == FontChoice.upgrade(n) } },
                playerTitleWeight = p.enum(K.playerTitleWeight, d.type.playerTitleWeight),
                classic = p[K.typeClassic] ?: d.type.classic,
            ),
            view = ViewLook(
                panelPlayer = p.enum(K.panelPlayer, d.view.panelPlayer),
                queueHeadings = p[K.queueHeadings] ?: d.view.queueHeadings,
                queueDjChip = p[K.queueDjChip] ?: d.view.queueDjChip,
                castMark = p[K.castMark] ?: d.view.castMark,
                immersiveVideo = p[K.immersiveVideo] ?: d.view.immersiveVideo,
                bleedFit = p.enum(K.bleedFit, d.view.bleedFit),
                coverFlight = p[K.coverFlight] ?: d.view.coverFlight,
                videoControlsHide = p[K.videoControlsHide] ?: d.view.videoControlsHide,
                coverFlightBack = p[K.coverFlightBack] ?: d.view.coverFlightBack,
                videoButtonsHide = p[K.videoButtonsHide] ?: d.view.videoButtonsHide,
                bleedRoomy = p[K.bleedRoomy] ?: d.view.bleedRoomy,
                queueLengths = p[K.queueLengths] ?: d.view.queueLengths,
                queuePlayedMoves = p[K.queuePlayedMoves] ?: d.view.queuePlayedMoves,
                queueTidy = p[K.queueTidy] ?: d.view.queueTidy,
                crossfadeMark = p[K.crossfadeMark] ?: d.view.crossfadeMark,
                blendCovers = p[K.blendCovers] ?: d.view.blendCovers,
                buttonsPill = p[K.buttonsPill] ?: d.view.buttonsPill,
                miniProgressColor = p.enum(K.miniProgressColor, d.view.miniProgressColor),
                miniFillStrength = (p[K.miniFillStrength] ?: d.view.miniFillStrength).coerceIn(0.1f, 0.9f),
                miniCoverColor = p[K.miniCoverColor] ?: d.view.miniCoverColor,
                miniLargeCover = p[K.miniLargeCover] ?: d.view.miniLargeCover,
                playRing = p[K.playRing] ?: d.view.playRing,
                miniPlayButton = p[K.miniPlayButton] ?: d.view.miniPlayButton,
                playingInPageColor = p[K.playingInPageColor] ?: d.view.playingInPageColor,
                parts = readParts(p),
                crossfadeShape = p[K.crossfadeShape] ?: d.view.crossfadeShape,
                downloadsAlbums = p[K.downloadsAlbums] ?: d.view.downloadsAlbums,
                artistLinks = p[K.artistLinks] ?: d.view.artistLinks,
                backdropFade = p[K.backdropFade] ?: d.view.backdropFade,
                replayGraph = p.enum(K.replayGraph, d.view.replayGraph),
                replayStoryFont = p[K.replayStoryFont] ?: d.view.replayStoryFont,
                glass = GlassLook(
                    // A Look shared by someone else can hold any number.
                    blur = (p[K.glassBlur] ?: d.view.glass.blur).coerceIn(GlassLook.BLUR_RANGE),
                    frost = (p[K.glassFrost] ?: d.view.glass.frost).coerceIn(GlassLook.FROST_RANGE),
                    more = p[K.glassMore] ?: d.view.glass.more,
                ),
                gradientDepth = (p[K.gradientDepth] ?: d.view.gradientDepth).coerceIn(0f, 1f),
                lockScreenPlayerLook = p[K.lockScreenPlayerLook] ?: d.view.lockScreenPlayerLook,
                albumHeroCover = p[K.albumHeroCover] ?: d.view.albumHeroCover,
                listRows = p.enum(K.listRows, d.view.listRows),
                navBarTint = p.enum(K.navBarTint, d.view.navBarTint),
            ),
            sound = SoundPrefs(
                crossfadeCurve = p.enum(K.crossfadeCurve, d.sound.crossfadeCurve),
                normalizeTarget = (p[K.normalizeTarget] ?: d.sound.normalizeTarget).coerceIn(-30, -5),
                normalizeAlbums = p[K.normalizeAlbums] ?: d.sound.normalizeAlbums,
                musicSpeed = (p[K.musicSpeedDefault] ?: d.sound.musicSpeed).coerceIn(0.5f, 2f),
                musicPitch = (p[K.musicPitchDefault] ?: d.sound.musicPitch).coerceIn(-12, 12),
                // Skip silence used to be one switch for everything: episodes keep what it was until set apart.
                skipSilenceEpisodes = p[K.skipSilenceEpisodes] ?: p[K.skipSilence] ?: d.sound.skipSilenceEpisodes,
                sleepFadeSeconds = (p[K.sleepFade] ?: d.sound.sleepFadeSeconds).coerceIn(0, 60),
                pauseFade = p[K.pauseFade] ?: d.sound.pauseFade,
                ownLossyFiles = p[K.ownLossyFiles] ?: d.sound.ownLossyFiles,
                skipBlend = p[K.skipBlend] ?: d.sound.skipBlend,
                eqCompatible = p[K.eqCompatible] ?: d.sound.eqCompatible,
            ),
            behavior = BehaviorPrefs(
                lockPortrait = p[K.lockPortrait] ?: d.behavior.lockPortrait,
                pauseOnMute = p[K.pauseOnMute] ?: d.behavior.pauseOnMute,
                pip = p.enum(K.pipMode, d.behavior.pip),
                panelSwipes = p[K.panelSwipes] ?: d.behavior.panelSwipes,
                recentShows = p.enum(K.recentShows, d.behavior.recentShows),
                queueLocked = p[K.queueLocked] ?: d.behavior.queueLocked,
                scrollShowsControls = p[K.scrollShowsControls] ?: d.behavior.scrollShowsControls,
                playlistGenres = p[K.playlistGenres] ?: d.behavior.playlistGenres,
                artistBio = p[K.artistBio] ?: d.behavior.artistBio,
                artistYou = p[K.artistYou] ?: d.behavior.artistYou,
                artistEssentials = p[K.artistEssentials] ?: d.behavior.artistEssentials,
                artistLiked = p[K.artistLiked] ?: d.behavior.artistLiked,
                screenFades = p[K.screenFades] ?: d.behavior.screenFades,
                gesturesEverywhere = p[K.gesturesEverywhere] ?: d.behavior.gesturesEverywhere,
                pageSlide = p[K.pageSlide] ?: d.behavior.pageSlide,
                tabBarPosition = p.enum(K.tabBarPosition, d.behavior.tabBarPosition),
                explicitContent = p.enum(K.explicitContent, d.behavior.explicitContent),
                preferExplicit = p[K.preferExplicit] ?: d.behavior.preferExplicit,
                videoAsSong = p[K.videoAsSong] ?: d.behavior.videoAsSong,
                skipAiSongs = p[K.skipAiSongs] ?: d.behavior.skipAiSongs,
                swipeFeed = p[K.swipeFeed] ?: d.behavior.swipeFeed,
                historyPausedUntil = p[K.historyPausedUntil] ?: d.behavior.historyPausedUntil,
                playCountSeconds = (p[K.playCountSeconds] ?: d.behavior.playCountSeconds).coerceIn(0, 600),
                playCountOnAccount = p[K.playCountOnAccount] ?: d.behavior.playCountOnAccount,
                lockScreen = p[K.lockScreen] ?: d.behavior.lockScreen,
                lockScreenLayout = p.enum(K.lockScreenLayout, d.behavior.lockScreenLayout),
                lockScreenVolume = p[K.lockScreenVolume] ?: d.behavior.lockScreenVolume,
                lockScreenLike = p[K.lockScreenLike] ?: d.behavior.lockScreenLike,
                lockScreenOutput = p[K.lockScreenOutput] ?: d.behavior.lockScreenOutput,
                lockScreenRepeat = p[K.lockScreenRepeat] ?: d.behavior.lockScreenRepeat,
                lockScreenUpNext = p[K.lockScreenUpNext] ?: d.behavior.lockScreenUpNext,
                lockScreenPaused = p.enum(K.lockScreenPaused, d.behavior.lockScreenPaused),
                lockScreenHideSong = p[K.lockScreenHideSong] ?: d.behavior.lockScreenHideSong,
                quickPicksSource = p.enum(K.quickPicksSource, d.behavior.quickPicksSource),
                speedDialYoursFirst = p[K.speedDialYoursFirst] ?: d.behavior.speedDialYoursFirst,
                accountSavedAt = p[K.accountSavedAt] ?: 0,
                autoplayNoRepeats = p[K.autoplayNoRepeats] ?: d.behavior.autoplayNoRepeats,
                ownInMix = p.enum(K.ownInMix, d.behavior.ownInMix),
                radioTune = com.prism.music.data.foryou.RadioTune(
                    (p[K.radioNewness] ?: 0f).coerceIn(-1f, 1f), (p[K.radioDepth] ?: 0f).coerceIn(-1f, 1f), (p[K.radioEnergy] ?: 0f).coerceIn(-1f, 1f),
                ),
                autoplayMaxMinutes = (p[K.autoplayMaxMinutes] ?: d.behavior.autoplayMaxMinutes).coerceIn(0, com.prism.music.data.AutoplayLength.MAX_MINUTES),
                noVideoOnData = p[K.noVideoOnData] ?: d.behavior.noVideoOnData,
                gesturesUnderLyrics = p[K.gesturesUnderLyrics] ?: d.behavior.gesturesUnderLyrics,
                playerRemembersPage = p[K.playerRemembersPage] ?: d.behavior.playerRemembersPage,
                lyricsSteady = p[K.lyricsSteady] ?: d.behavior.lyricsSteady,
                embeddedLyrics = p[K.embeddedLyrics] ?: d.behavior.embeddedLyrics,
                localSkipFolders = p[K.localSkipFolders]?.split('\n')?.filter { it.isNotBlank() }?.toSet() ?: d.behavior.localSkipFolders,
                keptPlaylists = p[K.keptPlaylists]?.split('\n')?.filter { it.isNotBlank() }?.toSet() ?: d.behavior.keptPlaylists,
                rowSwipes = p[K.rowSwipes] ?: d.behavior.rowSwipes,
                // A restored backup can hold any number.
                lyricsOffsetMs = (p[K.lyricsOffsetMs] ?: d.behavior.lyricsOffsetMs).coerceIn(BehaviorPrefs.LYRICS_OFFSET_MS),
                keepShuffle = p[K.keepShuffle] ?: d.behavior.keepShuffle,
                shuffleButton = p.enum(K.shuffleButton, d.behavior.shuffleButton),
                addToQueue = p.enum(K.addToQueue, d.behavior.addToQueue),
                tapSong = p.enum(K.tapSong, d.behavior.tapSong),
                playedTap = p.enum(K.playedTap, d.behavior.playedTap),
                queueTapSkips = p[K.queueTapSkips] ?: d.behavior.queueTapSkips,
                carLyricsLines = p.enum(K.carLyricsLines, d.behavior.carLyricsLines),
                carTranslation = p[K.carLyricsTranslation] ?: d.behavior.carTranslation,
                carScreenOn = p[K.carScreenOn] ?: d.behavior.carScreenOn,
                carDeviceKey = p[K.carDeviceKey] ?: d.behavior.carDeviceKey,
                carDeviceName = p[K.carDeviceName] ?: d.behavior.carDeviceName,
                carFolders = p[K.carFolders] ?: d.behavior.carFolders,
                playerScreenOn = p[K.playerScreenOn] ?: d.behavior.playerScreenOn,
                sidewaysVideoFull = p[K.sidewaysVideoFull] ?: d.behavior.sidewaysVideoFull,
                locatePlaying = p[K.locatePlaying] ?: d.behavior.locatePlaying,
                recapNotify = p[K.recapNotify] ?: d.behavior.recapNotify,
                milestoneNotify = p[K.milestoneNotify] ?: d.behavior.milestoneNotify,
                finishLyric = p[K.finishLyric] ?: d.behavior.finishLyric,
                faceDownPause = p[K.faceDownPause] ?: d.behavior.faceDownPause,
                faceDownStayPaused = p[K.faceDownStayPaused] ?: d.behavior.faceDownStayPaused,
                faceDownSensitivity = (p[K.faceDownSensitivity] ?: d.behavior.faceDownSensitivity).coerceIn(0, 2),
                pauseOnDuck = p[K.pauseOnDuck] ?: d.behavior.pauseOnDuck,
                carHoldSeeks = p[K.carHoldSeeks] ?: d.behavior.carHoldSeeks,
                lyricsCoverPlays = p[K.lyricsCoverPlays] ?: d.behavior.lyricsCoverPlays,
                smoothScrolling = p[K.smoothScrolling] ?: d.behavior.smoothScrolling,
                // Unset, it follows the old switch: on was the fastest mode.
                screenSpeed = p[K.screenSpeed]?.let { v -> ScreenSpeed.entries.firstOrNull { it.name == v } }
                    ?: if (p[K.smoothScrolling] == true) ScreenSpeed.FASTEST else d.behavior.screenSpeed,
                performanceKeeps = p[K.performanceKeeps]?.let { v -> v.split(',').mapNotNull { n -> PerformancePart.entries.firstOrNull { it.name == n } }.toSet() }
                    ?: d.behavior.performanceKeeps,
                spotifyMobileData = p[K.spotifyMobileData] ?: d.behavior.spotifyMobileData,
                syncLookSettings = p[K.syncLookSettings] ?: d.behavior.syncLookSettings,
                supported = p[K.supported] ?: d.behavior.supported,
                canvas = CanvasPrefs(
                    covers = p[K.canvasCovers] ?: d.behavior.canvas.covers,
                    useVideos = p[K.canvasUseVideos] ?: d.behavior.canvas.useVideos,
                    videoFirst = p[K.canvasVideoFirst] ?: d.behavior.canvas.videoFirst,
                    keepControls = p[K.canvasKeepControls] ?: d.behavior.canvas.keepControls,
                    lyrics = p[K.canvasLyrics] ?: d.behavior.canvas.lyrics,
                    lighter = p[K.canvasLighter] ?: d.behavior.canvas.lighter,
                    edgeCover = p[K.canvasEdgeCover] ?: d.behavior.canvas.edgeCover,
                    videosOnCellular = p[K.canvasVideosCellular] ?: d.behavior.canvas.videosOnCellular,
                    enabled = p[K.canvasEnabled] ?: d.behavior.canvas.enabled,
                    fillsBackground = p[K.canvasFillsBackground] ?: d.behavior.canvas.fillsBackground,
                    onCellular = p[K.canvasOnCellular] ?: d.behavior.canvas.onCellular,
                    withDownloads = p[K.canvasWithDownloads] ?: d.behavior.canvas.withDownloads,
                    withDownloadsCellular = p[K.canvasWithDownloadsCellular] ?: d.behavior.canvas.withDownloadsCellular,
                    spotifyFirst = p[K.canvasSpotifyFirst] ?: d.behavior.canvas.spotifyFirst,
                    spotifyOffered = p[K.canvasSpotifyOffered] ?: d.behavior.canvas.spotifyOffered,
                    movesInSaver = p[K.canvasMovesInSaver] ?: d.behavior.canvas.movesInSaver,
                    immersiveSource = p.enum(K.canvasImmersiveSource, d.behavior.canvas.immersiveSource),
                    brightness = (p[K.canvasBrightness] ?: d.behavior.canvas.brightness).coerceIn(0.5f, 1.5f),
                ),
                newInstallLook = p[K.newInstallLook] ?: d.behavior.newInstallLook,
            ),
            gestures = GesturePrefs(
                coverTap = p.enum(K.coverTap, d.gestures.coverTap),
                coverSwipeLeft = p.enum(K.coverSwipeLeft, d.gestures.coverSwipeLeft),
                coverSwipeRight = p.enum(K.coverSwipeRight, d.gestures.coverSwipeRight),
                coverSwipeUp = p.enum(K.coverSwipeUp, d.gestures.coverSwipeUp),
                coverDoubleTap = p.enum(K.coverDoubleTap, d.gestures.coverDoubleTap),
                coverLongPress = p.enum(K.coverLongPress, d.gestures.coverLongPress),
                miniSwipeLeft = p.enum(K.miniSwipeLeft, d.gestures.miniSwipeLeft),
                miniSwipeRight = p.enum(K.miniSwipeRight, d.gestures.miniSwipeRight),
                miniSwipeDown = p.enum(K.miniSwipeDown, d.gestures.miniSwipeDown),
                miniSwipeUp = p.enum(K.miniSwipeUp, d.gestures.miniSwipeUp),
            ),
            mix = MixPrefs(
                on = p[K.mix] ?: d.mix.on,
                seconds = (p[K.mixSeconds] ?: d.mix.seconds).coerceIn(1, MAX_CROSSFADE_SECONDS),
                auto = p[K.mixAuto] ?: d.mix.auto,
                beatMatch = p[K.mixBeatMatch] ?: d.mix.beatMatch,
                keepAlbums = p[K.mixKeepAlbums] ?: d.mix.keepAlbums,
                tempoOnCellular = p[K.mixTempoOnCellular] ?: d.mix.tempoOnCellular,
                automix = p[K.mixAutomix] ?: d.mix.automix,
            ),
            home = HomePrefs(
                layout = p[K.homeLayout]?.let {
                    runCatching { json.decodeFromString<List<HomeSectionConfig>>(it) }.getOrNull()
                        // The tiles section was once called "Greeting & shortcuts"; the greeting is the top bar's.
                        ?.map { s -> if (s.key == HomeSections.GREETING) s.copy(title = HomeSections.TILES_TITLE) else s }
                        // Release Radar's section was "New releases", the same name as YouTube's own shelf beside it.
                        ?.map { s -> if (s.key == HomeSections.NEW_RELEASES && s.title == "New releases") s.copy(title = HomeSections.NEW_RELEASES_TITLE) else s }
                }.let { it ?: d.home.layout }.map(HomeSections::inYourLanguage),
                header = p.enum(K.homeHeader, d.home.header),
                headerHeight = p.enum(K.homeHeaderHeight, d.home.headerHeight),
                headerPicture = p[K.homeHeaderPicture] ?: d.home.headerPicture,
                hideKinds = p[K.homeHideKinds]?.split(',')?.filter { it.isNotBlank() }?.toSet() ?: d.home.hideKinds,
                shortcuts = p[K.homeShortcuts]?.let { v ->
                    v.split(",").mapNotNull { n -> HomeShortcut.entries.firstOrNull { it.name == n } }
                } ?: d.home.shortcuts,
                recentTiles = p[K.homeRecentTiles] ?: d.home.recentTiles,
                playlists = p[K.homePlaylists]?.let { runCatching { json.decodeFromString<List<PinnedPlaylist>>(it) }.getOrNull() } ?: d.home.playlists,
                customizeButton = p[K.homeCustomizeButton] ?: d.home.customizeButton,
                continueLine = p[K.homeContinue] ?: d.home.continueLine,
                customizeTopButton = p[K.homeCustomizeTopButton] ?: d.home.customizeTopButton,
                podcastsButton = p[K.homePodcastsButton] ?: d.home.podcastsButton,
                youtubeOnly = p[K.homeYoutubeOnly] ?: d.home.youtubeOnly,
                speedDialRows = (p[K.speedDialRows] ?: d.home.speedDialRows).let { if (it in listOf(3, 5, 6)) it else d.home.speedDialRows },
            ),
            library = LibraryPrefs(
                view = p.enum(K.libraryView, d.library.view),
                views = p[K.libraryViews]?.let(::parseLibraryViews) ?: d.library.views,
                columns = p.enum(K.libraryColumns, d.library.columns),
                subtitles = p[K.librarySubtitles] ?: d.library.subtitles,
                startTab = p[K.libraryStartTab] ?: d.library.startTab,
                tiles = p[K.libraryTiles]?.let { v -> if (v.isEmpty()) emptyList() else v.split(',').mapNotNull { n -> LibraryTile.entries.firstOrNull { it.name == n } } } ?: d.library.tiles,
                playlistsFirst = p[K.libraryPlaylistsFirst] ?: d.library.playlistsFirst,
                hiddenTabs = p[K.libraryHiddenTabs]?.split(',')?.filter { it.isNotBlank() && it != "PLAYLISTS" }?.toSet() ?: d.library.hiddenTabs,
                foldersLast = p[K.libraryFoldersLast] ?: d.library.foldersLast,
                lastTab = p[K.libraryLastTab] ?: d.library.lastTab,
                hideButtons = p[K.libraryHideButtons]?.split(',')?.filter { it.isNotBlank() }?.toSet() ?: d.library.hideButtons,
                playlistLength = p.enum(K.playlistLengthFormat, d.library.playlistLength),
                mirror = p[K.playlistMirror] ?: d.library.mirror,
                mirrorOffered = p[K.playlistMirrorOffered] ?: d.library.mirrorOffered,
            ),
            lyrics = LyricsPrefs(
                onPlayer = p[K.lyricsOnPlayer] ?: d.lyrics.onPlayer,
                order = p[K.lyricsOrder]?.split(",")?.mapNotNull { n ->
                    LyricsSource.entries.firstOrNull { it.name == n && it != LyricsSource.USER }
                }?.let { list ->
                    // Sources added in an update slot in at their default position (per-song USER stays out of global order).
                    val merged = list.toMutableList()
                    LyricsSource.entries.filter { it != LyricsSource.USER }.forEachIndexed { i, src -> if (src !in merged) merged.add(i.coerceAtMost(merged.size), src) }
                    merged
                } ?: d.lyrics.order,
                off = p[K.lyricsOff]?.split(",")?.mapNotNull { n -> LyricsSource.entries.firstOrNull { it.name == n } }?.toSet() ?: d.lyrics.off,
                translate = p[K.lyricsTranslate] ?: d.lyrics.translate,
                translateTo = p[K.lyricsTranslateTo] ?: d.lyrics.translateTo,
                translateOnly = p[K.lyricsTranslateOnly] ?: d.lyrics.translateOnly,
                fileWords = p[K.lyricsFileWords] ?: d.lyrics.fileWords,
                fileTranslation = p[K.lyricsFileTranslation] ?: d.lyrics.fileTranslation,
                blur = p[K.lyricsBlur] ?: d.lyrics.blur,
                progressLine = p[K.lyricsProgressLine] ?: d.lyrics.progressLine,
                sourceButton = p[K.lyricsSourceButton] ?: d.lyrics.sourceButton,
                singButton = p[K.lyricsSingButton] ?: d.lyrics.singButton,
                scale = p[K.lyricsScale] ?: d.lyrics.scale,
                onMobileData = p[K.lyricsOnMobileData] ?: d.lyrics.onMobileData,
                align = p.enum(K.lyricsAlign, d.lyrics.align),
                stripAlign = p.enum(K.lyricsStripAlign, d.lyrics.stripAlign),
                stripTwoLines = p[K.lyricsStripTwoLines] ?: d.lyrics.stripTwoLines,
                font = p[K.lyricsFont]?.let(FontChoice::upgrade) ?: d.lyrics.font,
                fontName = p[K.lyricsFontName] ?: d.lyrics.fontName,
                onVideos = p[K.lyricsOnVideos] ?: d.lyrics.onVideos,
                floating = p[K.floatingLyrics] ?: d.lyrics.floating,
                floatingPlace = p[K.floatingLyricsPlace] ?: d.lyrics.floatingPlace,
                floatingSize = (p[K.floatingLyricsSize] ?: d.lyrics.floatingSize).coerceIn(0.8f, 1.6f),
                singScore = p[K.lyricsSingScore] ?: d.lyrics.singScore,
            ),
            player = PlayerPrefs(
                shuffleRepeat = p[K.playerShuffleRepeat] ?: d.player.shuffleRepeat,
                background = p.enum(K.playerBackground, d.player.background),
                // #309 (1.8.1): down to a fully dark player.
                backdropShow = (p[K.playerBackdropShow] ?: d.player.backdropShow).coerceIn(com.prism.music.ui.player.BACKDROP_SHOW_MIN, 1f),
                artCorners = p[K.playerArtCorners] ?: d.player.artCorners,
                layout = p.enum(K.playerLayout, d.player.layout),
                deck = p.enumList(K.playerDeck, d.player.deck).let { it + (DeckPart.entries - it.toSet()) },
                buttons = p.enumList(K.playerButtons, d.player.buttons),
                titleAlign = p.enum(K.playerTitleAlign, d.player.titleAlign),
                titleSize = p.enum(K.playerTitleSize, d.player.titleSize),
                titleScroll = p[K.playerTitleScroll] ?: d.player.titleScroll,
                times = p.enum(K.playerTimes, d.player.times),
                blur = p[K.playerBlur] ?: d.player.blur,
                handle = p[K.playerHandle] ?: d.player.handle,
                navBand = p[K.playerNavBand] ?: d.player.navBand,
                tonearm = p.enum(K.vinylTonearmStyle, d.player.tonearm),
                videoFillFullscreen = p[K.videoFillFullscreen] ?: d.player.videoFillFullscreen,
                showPlayingFromPlaylist = p[K.showPlayingFromPlaylist] ?: d.player.showPlayingFromPlaylist,
                coverSharp = p[K.playerCoverSharp] ?: d.player.coverSharp,
            ),
            tv = TvPrefs(
                ambientMinutes = (p[K.tvAmbientMinutes] ?: d.tv.ambientMinutes).coerceIn(com.prism.music.ui.tv.AMBIENT_KEEP_PLAYER, 60),
                deskMode = p[K.deskMode] ?: d.tv.deskMode,
                lyricsScale = (p[K.tvLyricsScale] ?: d.tv.lyricsScale).coerceIn(0.75f, 1.5f),
            welcomed = p[K.tvWelcomed] ?: d.tv.welcomed,
                homeLayout = p[K.tvHomeLayout]?.let { runCatching { json.decodeFromString<List<HomeSectionConfig>>(it) }.getOrNull() } ?: d.tv.homeLayout,
                backdropDim = (p[K.tvBackdropDim] ?: d.tv.backdropDim).coerceIn(TvPrefs.DIM_LIGHTER, TvPrefs.DIM_DARKEST),
                ambientBlack = p[K.tvAmbientBlack] ?: d.tv.ambientBlack,
                backdropStyle = p.enum(K.tvBackdropStyle, d.tv.backdropStyle),
            ),
            uiDensity = p.enum(K.uiDensity, d.uiDensity),
            titleSize = p.enum(K.titleSize, d.titleSize),
            cardSize = p.enum(K.cardSize, d.cardSize),
            reduceMotion = p[K.reduceMotion] ?: d.reduceMotion,
            navStyle = p.enum(K.navStyle, d.navStyle),
            navLabels = p.enum(K.navLabels, d.navLabels),
            navHideOnScroll = p[K.navHideOnScroll] ?: d.navHideOnScroll,
            navTabs = p[K.navTabs]?.split(",")?.mapNotNull { n -> NavTab.entries.firstOrNull { it.name == n } }?.takeIf { it.isNotEmpty() } ?: d.navTabs,
            tabNames = p[K.tabNames]?.let(::parseTabNames) ?: d.tabNames,
            navBarSize = p.enum(K.navBarSize, d.navBarSize),
            navBarFill = p.enum(K.navBarFill, d.navBarFill),
            swipeTabs = p[K.swipeTabs] ?: d.swipeTabs,
            miniPlayerJoined = p[K.miniPlayerJoined] ?: d.miniPlayerJoined,
            localSections = p[K.localSections]?.split(",")?.mapNotNull { n -> LocalSection.entries.firstOrNull { it.name == n } }?.takeIf { it.isNotEmpty() } ?: d.localSections,
            localSort = p[K.localSort] ?: d.localSort,
            startTab = p.enum(K.startTab, d.startTab),
            miniPlayerStyle = p.enum(K.miniPlayerStyle, d.miniPlayerStyle),
            miniSkipButtons = p[K.miniSkipButtons] ?: d.miniSkipButtons,
            miniPrevButton = p[K.miniPrevButton] ?: d.miniPrevButton,
            miniProgress = p.enum(K.miniProgress, d.miniProgress),
            transportStyle = p.enum(K.transportStyle, d.transportStyle),
            coverSize = p.enum(K.coverSize, d.coverSize),
            scrubberStyle = p.enum(K.scrubberStyle, d.scrubberStyle),
            artShrinkOnPause = p[K.artShrinkOnPause] ?: d.artShrinkOnPause,
            showOutputDevice = p[K.showOutputDevice] ?: d.showOutputDevice,
            vinylTonearm = p[K.vinylTonearm] ?: d.vinylTonearm,
            // Every part is in the order, a part added later at the end.
            sessionButtons = p.enumList(K.sessionButtons, d.sessionButtons),
            scrubberColor = p.enum(K.scrubberColor, d.scrubberColor),
            meshSpeed = p[K.meshSpeed] ?: d.meshSpeed,
            meshIntensity = p[K.meshIntensity] ?: d.meshIntensity,
            scrubberThickness = (p[K.scrubberThickness] ?: d.scrubberThickness).coerceIn(0.6f, 2f),
            scrubberThumb = p.enum(K.scrubberThumb, d.scrubberThumb),
            volumeMatchesProgress = p[K.volumeMatchesProgress] ?: d.volumeMatchesProgress,
            hideStatusBarPlayer = p[K.hideStatusBarPlayer] ?: d.hideStatusBarPlayer,
            visualizer = p.enum(K.visualizer, d.visualizer),
            visualizerColor = p.enum(K.visualizerColor, d.visualizerColor),
            lyricsLook = LyricsLookPrefs(
                style = p.enum(K.lyricsStyle, d.lyricsStyle),
                // Until it's set, the strength follows the old switch: on is 1.7's blur, off none.
                blurAmount = (p[K.lyricsBlurAmount] ?: if (p[K.lyricsBlur] ?: d.lyrics.blur) 1f else 0f).coerceIn(0f, 2f),
                spacing = (p[K.lyricsSpacing] ?: d.lyricsSpacing).coerceIn(0.6f, 1.8f),
                othersAlpha = (p[K.lyricsOthersAlpha] ?: d.lyricsOthersAlpha).coerceIn(0.2f, 1f),
                sungColor = p.enum(K.lyricsSungColor, d.lyricsSungColor),
                sungCustom = p[K.lyricsSungCustom] ?: d.lyricsSungCustom,
                otherColor = p.enum(K.lyricsOtherColor, d.lyricsOtherColor),
                otherCustom = p[K.lyricsOtherCustom] ?: d.lyricsOtherCustom,
                weight = p.enum(K.lyricsWeight, d.lyricsWeight),
                backingSize = (p[K.lyricsBackingSize] ?: d.lyricsBackingSize).coerceIn(0.4f, 0.9f),
                shadow = p[K.lyricsShadow] ?: d.lyricsShadow,
                uppercase = p[K.lyricsUppercase] ?: d.lyricsUppercase,
                ahead = p.enum(K.lyricsAhead, d.lyricsAhead),
                position = p.enum(K.lyricsPosition, d.lyricsPosition),
                extraSize = (p[K.lyricsExtraSize] ?: d.lyricsExtraSize).coerceIn(0.7f, 1.4f),
                extraColor = p.enum(K.lyricsExtraColor, d.lyricsExtraColor),
                extraItalic = p[K.lyricsExtraItalic] ?: d.lyricsExtraItalic,
                extraPlace = p.enum(K.lyricsExtraPlace, d.lyricsExtraPlace),
                background = p.enum(K.lyricsBackground, d.lyricsBackground),
                immersiveBackground = p.enum(K.immersiveBackground, d.immersiveBackground),
                bgColor = p[K.lyricsBgColor] ?: d.lyricsBgColor,
                bgColor2 = p[K.lyricsBgColor2] ?: d.lyricsBgColor2,
                everywhere = p[K.lyricsEverywhere] ?: d.lyricsEverywhere,
                gapMark = p.enum(K.lyricsGapMark, d.lyricsGapMark),
                // 1.8.0 lyrics look: unset, each part follows the Style.
                motion = p[K.lyricsMotion]?.let { v -> LyricsMotion.entries.firstOrNull { it.name == v } },
                wordByWord = p[K.lyricsWordByWord],
                card = p[K.lyricsCard],
                halo = p[K.lyricsHalo],
                boldLines = p[K.lyricsBoldLines],
                motionSpeed = (p[K.lyricsMotionSpeed] ?: d.lyricsLook.motionSpeed).coerceIn(0.5f, 2f),
            ),
            mergeLikedVideos = p[K.mergeLikedVideos] ?: d.mergeLikedVideos,
            hideStatusBar = p[K.hideStatusBar] ?: d.hideStatusBar,
            volumeControl = p.enum(K.volumeControl, d.volumeControl),
            appVolume = (p[K.appVolume] ?: d.appVolume).coerceIn(0f, 1f),
            playlistHeroCover = p[K.playlistHeroCover] ?: d.playlistHeroCover,
            frostedPages = p[K.frostedPages] ?: d.frostedPages,
            replayThemeColors = p[K.replayThemeColors] ?: d.replayThemeColors,
            performanceMode = p[K.performanceMode] ?: d.performanceMode,
            performanceOffered = p[K.performanceOffered] ?: d.performanceOffered,
        )
    }

    /** The stored settings as they last read (what [previewLook] starts from). */
    @Volatile private var raw: Preferences = runBlocking { context.dataStore.data.first() }

    /**
     * The settings as Prism uses them: with Performance mode on, its lighter look in place of the listener's heavier
     * choices ([AppSettings.effective]). The choices themselves are [stored], unchanged.
     */
    val flow: StateFlow<AppSettings> = context.dataStore.data.map { raw = it; read(it).effective() }.stateIn(
        scope, SharingStarted.Eagerly, read(raw).effective()
    )

    override val current: AppSettings get() = flow.value

    /** The settings as the listener set them (Settings shows these: Performance mode doesn't change a switch). */
    val stored: StateFlow<AppSettings> = context.dataStore.data.map { read(it) }.stateIn(scope, SharingStarted.Eagerly, read(raw))

    /** The look settings now set ([lookOf]): what Looks are saved from and what undo steps back through. */
    val lookValues: StateFlow<Map<String, String>> = context.dataStore.data.map(::lookOf)
        .distinctUntilChanged().stateIn(scope, SharingStarted.Eagerly, lookOf(raw))

    /** The look settings as [lookValues] will read them once [values] is the Look (what a switch is expected to land on). */
    fun lookAfter(values: Map<String, String>): Map<String, String> = lookOf(raw.toMutablePreferences().also { putLook(it, values) })

    /** The settings as they'd be with [values] as the Look, without changing anything (Look cards draw from it). */
    fun previewLook(values: Map<String, String>): AppSettings = previewLook(raw, values)

    /** The same from the store as it was in [p]. */
    fun previewLook(p: Preferences, values: Map<String, String>): AppSettings = read(p.toMutablePreferences().also { putLook(it, values) })

    /**
     * The store as one snapshot at a time (1.8.7.6): Looks tells which Look is on from it, [storedOf] against
     * [previewLook] of the same snapshot, so Performance mode (which [flow] reads through) doesn't hide the Look.
     */
    val prefsNow: StateFlow<Preferences> = context.dataStore.data.stateIn(scope, SharingStarted.Eagerly, raw)

    /** The settings as stored in [p] (as [stored] reads them). */
    fun storedOf(p: Preferences): AppSettings = read(p)

    /** The store as it is this moment (what [prefsNow] is about to hold). */
    suspend fun prefsLatest(): Preferences = context.dataStore.data.first()

    /**
     * Makes [values] the Look in one edit, so the app redraws once. [fontChanged]: an imported font file was swapped in
     * for it, so text using it is drawn again.
     */
    suspend fun applyLook(values: Map<String, String>, fontChanged: Boolean = false) = editNow { p ->
        putLook(p, values)
        if (fontChanged) p[K.fontStamp] = System.currentTimeMillis()
    }

    /** Puts the look settings named [names] back to how Prism ships ("Reset this page"). */
    @Suppress("UNCHECKED_CAST")
    fun resetLookKeys(names: Collection<String>) = edit { p ->
        names.forEach { n -> lookKeysByName[n]?.let { p.remove(it as Preferences.Key<Any>) } }
        putNewInstallLook(p, names)
    }

    // One write at a time, in the order they were asked for (1.8.0): a merged choice writes two or three keys with
    // separate edits, and two quick taps could interleave (Everywhere then Play read back as Radios). A one-thread
    // dispatcher wasn't enough: an edit suspends inside DataStore and lets the next one start, so they could still land
    // out of order. One reader takes them off a queue and finishes each before the next (what's waiting by then goes in
    // the same edit, still in order).
    // editNow (a restore, a Look, a sign-in) waits its turn in the same queue (1.8.3.1): written straight to the store,
    // a change still queued could land after it and undo part of it.
    /** A change to the store; [done] when its caller waits for it to land ([editNow]). */
    private class Write(val block: (MutablePreferences) -> Unit, val done: kotlinx.coroutines.CompletableDeferred<Unit>? = null)

    /** An editNow's writer has stopped (its scope ended): the caller writes it itself. */
    private class WriterGone : IllegalStateException()

    private val writes = kotlinx.coroutines.channels.Channel<Write>(kotlinx.coroutines.channels.Channel.UNLIMITED)

    init {
        val job = scope.launch(writer) {
            // An editNow taken off the queue while gathering a batch: written after the batch.
            var next: Write? = null
            try {
                while (true) {
                    val first = next ?: writes.receive()
                    next = null
                    val done = first.done
                    if (done != null) {
                        // In an edit of its own: its caller hears how it went, and a failing one writes none of itself.
                        try {
                            context.dataStore.edit { first.block(it) }
                            done.complete(Unit)
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            done.completeExceptionally(WriterGone()); throw e
                        } catch (e: Throwable) {
                            done.completeExceptionally(e)
                        }
                        continue
                    }
                    val batch = mutableListOf(first.block)
                    while (true) {
                        val w = writes.tryReceive().getOrNull() ?: break
                        if (w.done != null) { next = w; break }
                        batch += w.block
                    }
                    runCatching { context.dataStore.edit { p -> batch.forEach { b -> runCatching { b(p) } } } }
                        .onFailure { android.util.Log.w("PrismSettings", "a settings write failed", it) }
                }
            } finally {
                next?.done?.completeExceptionally(WriterGone())
            }
        }
        // Once the writer has stopped (also when it never started), nobody waits on it.
        job.invokeOnCompletion {
            writes.close()
            while (true) {
                val w = writes.tryReceive().getOrNull() ?: break
                w.done?.completeExceptionally(WriterGone())
            }
        }
        // #378: photos saved under a translated word get their right name back, for everything that reads them
        // (Looks, Performance mode, backups). Only writes when there's one to put right.
        val fix = com.prism.music.data.looks.Backgrounds::photoKeyFixed
        raw[K.backdrops]?.let { saved ->
            val map = runCatching { json.decodeFromString<Map<String, String>>(saved) }.getOrNull() ?: return@let
            val fixed = map.mapValues { fix(it.value) }
            if (fixed != map) edit { it[K.backdrops] = json.encodeToString<Map<String, String>>(fixed) }
        }
        raw[K.homeHeaderPicture]?.let { saved -> if (fix(saved) != saved) edit { it[K.homeHeaderPicture] = fix(saved) } }
    }

    private fun edit(block: (MutablePreferences) -> Unit) {
        writes.trySend(Write(block))
    }

    /**
     * A change that's in the store when this returns, after everything asked for before it (a restore, a Look, a
     * sign-in). A [block] that throws writes nothing and its error comes back here.
     */
    suspend fun editNow(block: (MutablePreferences) -> Unit) {
        val w = Write(block, kotlinx.coroutines.CompletableDeferred())
        if (writes.trySend(w).isSuccess) {
            try { w.done!!.await(); return } catch (gone: WriterGone) { /* written below */ }
        }
        // The writer has stopped (its scope ended; Robolectric ends the app's after each test): straight to the store.
        context.dataStore.edit { block(it) }
    }

    // ---- Backups that hold only some parts (1.7.8, #149): settings and the sign-in share this store.

    /** The YouTube Music sign-in's own settings (a backup's "Accounts"). */
    private val accountKeys = setOf("cookie", "visitor_data", "data_sync_id", "auth_user", "account_name", "account_email", "account_avatar", "account_saved_at")

    /** Every setting now, as tagged text by name: the settings ([settings]) and/or the sign-in ([accounts]). */
    suspend fun forBackup(settings: Boolean, accounts: Boolean): Map<String, String> =
        context.dataStore.data.first().asMap().mapNotNull { (k, v) ->
            val account = k.name in accountKeys
            if (if (account) !accounts else !settings) return@mapNotNull null
            BackupValue.tag(v)?.let { k.name to it }
        }.toMap()

    /**
     * Puts a backup's settings in place: those of the parts it holds replace what's here ([settings]: every setting but
     * the sign-in; [accounts]: the sign-in), the rest stay as they are.
     */
    suspend fun fromBackup(values: Map<String, String>, settings: Boolean, accounts: Boolean) = editNow { p ->
        p.asMap().keys.filter { k -> if (k.name in accountKeys) accounts else settings }.forEach { k ->
            @Suppress("UNCHECKED_CAST") p.remove(k as Preferences.Key<Any>)
        }
        values.forEach { (name, tagged) ->
            if (if (name in accountKeys) !accounts else !settings) return@forEach
            BackupValue.put(p, name, tagged)
        }
        // 1.8.9.6 (I274): a backup without Smart Downloads' answer must not turn it on at the next start. Only backups from
        // before 1.8.1.1 lack it (newer ones carry the "decided" flag); Home asks about Smart Downloads instead.
        // [keepSmartDownloads] is for installs that were using the old default, not for a restore.
        if (settings && "smart_downloads" !in values) p[smartDownloadsKept] = true
    }

    /**
     * A new install comes with Canvas using music videos (owner, 2026-11-13: without them Canvas shows nothing for most
     * songs). Someone updating from before 1.8.6 never passes here: they are asked once in the player ([canvasVideosAnswered]).
     * The same goes for the rest of a new install's own defaults ([NewInstall]).
     *
     * 1.8.7.6: only on the first run (nothing stored as onboarded yet). Every sign-in calls this too, and since 1.0 a
     * sign-in has stored onboarded, so someone set up before 1.8.6 who signs in later is not given them unasked. The
     * marker ([K.newInstallLook]) makes them part of how Prism comes here, and Looks is told before the change can be
     * seen ([onFirstRunLook]), so it is not kept in History as the listener's own.
     */
    fun setOnboarded(v: Boolean) = edit {
        val firstRun = v && it[K.onboarded] != true
        it[K.onboarded] = v
        if (!firstRun) return@edit
        val lookBefore = lookOf(it)
        if (it[K.canvasUseVideos] == null) it[K.canvasUseVideos] = true
        // The rest of a new install's own defaults (owner, 2026-11-13), each only where nothing was ever stored.
        for (name in NewInstall.on + NewInstall.motion + NewInstall.platformOn) booleanPreferencesKey(name).let { k -> if (it[k] == null) it[k] = true }
        it[K.newInstallLook] = true
        val lookAfter = lookOf(it)
        if (lookAfter != lookBefore) onFirstRunLook?.let { tell -> runCatching { tell(lookAfter) } }
    }

    /**
     * Told the look settings the first run leaves ([setOnboarded]) inside its write, so before the change can be read:
     * Looks (`LookStore`) takes it as Prism's own, not a change of the listener's.
     */
    @Volatile var onFirstRunLook: ((Map<String, String>) -> Unit)? = null

    /** Whether [repairNewInstallLook] is still to run on this phone. */
    val newInstallLookRepairDue: Boolean get() = raw[newInstallLookRepaired] != true

    /**
     * Once (1.8.7.6): a phone set up on 1.8.6 to 1.8.7.5 got a new install's own defaults without [K.newInstallLook], so
     * Looks said "your own mix" from the start. It gets the marker when it is onboarded and its first run's values are
     * there (all on) or Looks found the first run's step in History ([firstRunSeen]).
     */
    fun repairNewInstallLook(firstRunSeen: Boolean) = edit { markNewInstallLook(it, firstRunSeen, newInstallLookNames) }
    /** Whether "Use music videos" was ever decided on this phone (by the first run, the question, or the switch). */
    val canvasVideosAnswered: Boolean get() = raw[K.canvasUseVideos] != null

    /** Once (1.7): Home layouts saved before "Made for you" and "New releases" existed get them, after Quick picks. */
    fun addNewHomeSections() = edit { p ->
        fun once(flag: String, change: (List<HomeSectionConfig>) -> List<HomeSectionConfig>) {
            val key = booleanPreferencesKey(flag)
            if (p[key] == true) return
            p[K.homeLayout]?.let { stored ->
                runCatching { json.decodeFromString<List<HomeSectionConfig>>(stored) }.getOrNull()?.let { layout ->
                    p[K.homeLayout] = json.encodeToString(kotlinx.serialization.builtins.ListSerializer(HomeSectionConfig.serializer()), change(layout))
                }
            }
            p[key] = true
        }
        once("home_sections_1_7") { HomeSections.withNewSections(it) }
        // Made on the phone (1.7): On repeat and Mixes from your music, after Made for you.
        once("home_sections_local") {
            HomeSections.withNewSections(
                it, listOf(HomeSectionConfig(HomeSections.ON_REPEAT, "On repeat")),
                after = HomeSections.MADE_FOR_YOU,
            )
        }
        // Mixes from your music joined Made for you (1.7): one section.
        once("home_mixes_merged") { HomeSections.mergeYourMixes(it) }
        // The Replay card heads Home (1.7).
        once("home_replay_top") { HomeSections.replayOnTop(it) }
        // The holiday mixes' section (1.8.0), after Quick picks: it only shows in November and December.
        once("home_holiday_1_8") { HomeSections.withNewSections(it, listOf(HomeSectionConfig(HomeSections.SEASONAL, "Holiday music"))) }
        keepSmartDownloads(p)
        splitLyricsOnPhone(p)
    }

    companion object {
        private val lyricsOnPhoneSplit = booleanPreferencesKey("car_lyrics_on_phone_split_184")

        private val newInstallLookRepaired = booleanPreferencesKey("new_install_look_repaired_1876")

        /** [repairNewInstallLook]'s rule, once per store (a restored backup from before it brings the repair back). */
        internal fun markNewInstallLook(p: MutablePreferences, firstRunSeen: Boolean, names: Collection<String>) {
            if (p[newInstallLookRepaired] == true) return
            if (p[K.onboarded] == true && p[K.newInstallLook] != true && (firstRunSeen || names.all { p[booleanPreferencesKey(it)] == true })) {
                p[K.newInstallLook] = true
            }
            p[newInstallLookRepaired] = true
        }

        /**
         * Once (#392, 1.8.4): lyrics in the notification no longer need "Lyrics in the car". Someone who had "On this
         * phone too" on under a car switch that's off saw no lyrics: theirs is turned off, so nothing changes for them
         * until they turn the new row on. With the car switch on (or never touched: it's on by default) it stays.
         */
        internal fun splitLyricsOnPhone(p: MutablePreferences) {
            if (p[lyricsOnPhoneSplit] == true) return
            if (p[K.carLyricsOnPhone] == true && p[K.carLyrics] == false) p[K.carLyricsOnPhone] = false
            p[lyricsOnPhoneSplit] = true
        }

        private val smartDownloadsKept = booleanPreferencesKey("smart_downloads_kept_1811")

        /**
         * Once (#339, 1.8.1.1): Smart Downloads became off by default for new installs. Someone already using Prism
         * (set up or signed in) who never touched the switch had it on by the old default, so it's written down as on.
         */
        internal fun keepSmartDownloads(p: MutablePreferences) {
            if (p[smartDownloadsKept] == true) return
            if (p[K.smartDownloads] == null && (p[K.onboarded] == true || !p[K.cookie].isNullOrBlank())) p[K.smartDownloads] = true
            p[smartDownloadsKept] = true
        }
    }

    /** Whether the listener has an answer for Smart Downloads (#339): Home offers it once until they do. */
    suspend fun smartDownloadsChosen(): Boolean = context.dataStore.data.first()[K.smartDownloads] != null

    suspend fun saveAccount(cookie: String, visitorData: String, dataSyncId: String) = editNow {
        it[K.cookie] = cookie
        it[K.visitorData] = visitorData
        it[K.dataSyncId] = dataSyncId
        // A fresh sign-in is the session's first Google account.
        it[K.authUser] = 0
        it[K.accountSavedAt] = System.currentTimeMillis()
    }

    fun saveAccountInfo(name: String, email: String?, avatar: String?) = edit {
        it[K.accountName] = name
        it[K.accountEmail] = email ?: ""
        it[K.accountAvatar] = avatar ?: ""
    }

    /** Switches to another account or channel: [authUser] picks the Google account, [dataSyncId] the channel. */
    suspend fun saveIdentity(authUser: Int, dataSyncId: String, cookie: String? = null) = editNow {
        it[K.authUser] = authUser
        it[K.dataSyncId] = dataSyncId
        if (cookie != null) { it[K.cookie] = cookie; it[K.accountSavedAt] = System.currentTimeMillis() }
    }

    fun setVisitorData(v: String) = edit { it[K.visitorData] = v }
    fun setDiscordPresence(v: Boolean) = edit { it[K.discordPresence] = v }

    fun logout() = edit {
        it.remove(K.cookie); it.remove(K.dataSyncId); it.remove(K.authUser)
        it.remove(K.accountName); it.remove(K.accountEmail); it.remove(K.accountAvatar)
    }

    fun setThemeMode(v: ThemeMode) = edit { it[K.themeMode] = v.name }
    fun setPureBlack(v: Boolean) = edit { it[K.pureBlack] = v }
    fun setColorSource(v: ColorSource) = edit { it[K.colorSource] = v.name }
    fun setAccent(v: Int) = edit { it[K.accent] = v }
    fun setLiquidGlass(v: Boolean) = edit { it[K.liquidGlass] = v; if (v) it[K.frostedGlass] = false }
    fun setFrostedGlass(v: Boolean) = edit { it[K.frostedGlass] = v; if (v) it[K.liquidGlass] = false }
    fun setHaptics(v: Boolean) = edit { it[K.haptics] = v }
    fun setGlassKind(v: GlassKind) = edit { it[K.glassKind] = v.name }
    /** A glass choice in one write, so Undo takes all of it back: as separate writes it could leave the kind behind. */
    fun setGlassChoice(liquid: Boolean, kind: GlassKind?, frosted: Boolean?) = edit { p ->
        kind?.let { p[K.glassKind] = it.name }
        frosted?.let { p[K.frostedGlass] = it }
        p[K.liquidGlass] = liquid
        if (liquid) p[K.frostedGlass] = false
    }
    fun setLightStyle(v: LightStyle) = edit { it[K.lightStyle] = v.name }
    fun setAccentExact(v: Boolean) = edit { it[K.accentExact] = v }
    fun setAccentLight(v: Int) = edit { it[K.accentLight] = v }
    fun setSpectrumPreset(v: String) = edit { it[K.spectrumPreset] = v }
    /** Your own split light: its colors (2–7, in order) and, with them, the Custom preset. */
    fun setSpectrumStops(v: List<Int>) = edit {
        it[K.spectrumStops] = v.take(7).joinToString(",") { c -> "%08X".format(c) }
        it[K.spectrumPreset] = "CUSTOM"
    }
    fun setSpectrumBands(v: Boolean) = edit { it[K.spectrumBands] = v }
    fun setSurfaceTint(v: SurfaceTint) = edit { it[K.surfaceTint] = v.name }
    fun setSurfaceTintStrength(v: Float) = edit { it[K.surfaceTintStrength] = v }
    fun setSurfaceColor(v: Int) = edit { it[K.surfaceColor] = v; it[K.surfaceTint] = SurfaceTint.CUSTOM.name }
    fun setContrast(v: ContrastLevel) = edit { it[K.contrast] = v.name }
    fun setArtworkSwatch(v: ArtworkSwatch) = edit { it[K.artworkSwatch] = v.name }
    fun setArtworkVivid(v: Boolean) = edit { it[K.artworkVivid] = v }
    fun setArtworkChange(v: ArtworkChange) = edit { it[K.artworkChange] = v.name }
    fun setPageColors(v: Boolean) = edit { it[K.pageColors] = v }
    /** Appearance → Color → Reset colors: style, accent, split light, background, contrast and cover color as Prism ships. */
    @Suppress("UNCHECKED_CAST")
    fun resetColors() = edit { p -> K.colors.forEach { p.remove(it as Preferences.Key<Any>) } }
    // 1.8.0 player editor: the cover and the video are one switch (see [fullBleed]).
    fun setFullBleedArtwork(v: Boolean) = edit { it[K.fullBleedArtwork] = v }
    fun setVideoFullBleed(v: Boolean) = edit { it[K.videoFullBleed] = v }
    fun setImmersivePlayer(v: Boolean) = edit { it[K.immersivePlayer] = v }
    fun setImmersiveArt(v: ImmersiveArt) = edit { it[K.immersiveArt] = v.name }
    fun setImmersiveLyrics(v: ImmersiveLyrics) = edit { it[K.immersiveLyrics] = v.name }
    fun setImmersiveControls(v: Boolean) = edit { it[K.immersiveControls] = v }
    fun setPlayerShuffleRepeat(v: Boolean) = edit { it[K.playerShuffleRepeat] = v }
    fun setPreload(v: Preload) = edit { it[K.preload] = v.name }
    fun setPreloadCellular(v: Boolean) = edit { it[K.preloadCellular] = v }
    fun setCanvasEnabled(v: Boolean) = edit { it[K.canvasEnabled] = v }
    fun setCanvasOnCellular(v: Boolean) = edit { it[K.canvasOnCellular] = v }
    fun setHideVolumeBar(v: Boolean) = edit { it[K.hideVolumeBar] = v }
    fun setShowPlayingFrom(v: Boolean) = edit { it[K.showPlayingFrom] = v }
    fun setSpatial(v: Boolean) = edit { it[K.spatial] = v }
    fun setSpatialAmount(v: Float) = edit { it[K.spatialAmount] = v }
    fun setLyricsBlur(v: Boolean) = edit { it[K.lyricsBlur] = v }
    fun setLyricsProgressLine(v: Boolean) = edit { it[K.lyricsProgressLine] = v }
    fun setLyricsSourceButton(v: Boolean) = edit { it[K.lyricsSourceButton] = v }
    fun setLyricsSingButton(v: Boolean) = edit { it[K.lyricsSingButton] = v }
    fun setBackdrops(v: Map<String, String>) = edit { it[K.backdrops] = json.encodeToString<Map<String, String>>(v) }
    fun setBackdropDim(v: Float) = edit { it[K.backdropDim] = v }
    fun setBackdropMotion(v: Boolean) = edit { it[K.backdropMotion] = v }
    fun setLyricsOnPlayer(v: Boolean) = edit { it[K.lyricsOnPlayer] = v }
    fun setLyricsOrder(v: List<LyricsSource>) = edit { it[K.lyricsOrder] = v.joinToString(",") { s -> s.name } }
    fun setPreferSynced(v: Boolean) = edit { it[K.preferSynced] = v }
    fun setLyricsOff(v: Set<LyricsSource>) = edit { it[K.lyricsOff] = v.joinToString(",") { s -> s.name } }
    fun setSkipCensored(v: Boolean) = edit { it[K.skipCensored] = v }
    fun setLyricsTranslate(v: Boolean) = edit { it[K.lyricsTranslate] = v }
    fun setLyricsTranslateTo(v: String) = edit { it[K.lyricsTranslateTo] = v }
    fun setLyricsTranslateOnly(v: Boolean) = edit { it[K.lyricsTranslateOnly] = v }
    fun setLyricsFileWords(v: Boolean) = edit { it[K.lyricsFileWords] = v }
    fun setLyricsFileTranslation(v: Boolean) = edit { it[K.lyricsFileTranslation] = v }
    fun setRomanize(v: RomanizeMode) = edit { it[K.romanize] = v.name }
    fun setRomanizeAll(v: Boolean) = edit { it[K.romanizeAll] = v }
    fun setSingOnCellular(v: Boolean) = edit { it[K.singOnCellular] = v }
    fun setSingAlwaysReady(v: Boolean) = edit { it[K.singAlwaysReady] = v }
    fun setSingCacheMb(v: Int) = edit { it[K.singCacheMb] = v }
    fun setDjFlow(v: com.prism.music.playback.DjFlow) = edit { it[K.djFlow] = v.name }
    fun setReleaseNotifications(v: Boolean) = edit { it[K.releaseNotifications] = v }
    fun setRewindNotification(v: Boolean) = edit { it[K.rewindNotification] = v }
    fun setWebRemote(v: Boolean) = edit { it[K.webRemote] = v }
    fun setHandoffAvailable(v: Boolean) = edit { it[K.handoffAvailable] = v }
    fun setLyricsScale(v: Float) = edit { it[K.lyricsScale] = v }
    fun setCarLyrics(v: Boolean) = edit { it[K.carLyrics] = v }
    fun setCarLyricsStyle(v: CarLyricsStyle) = edit { it[K.carLyricsStyle] = v.name }
    fun setCarLyricsOnPhone(v: Boolean) = edit { it[K.carLyricsOnPhone] = v }
    fun setCarLyricsKeepTitle(v: Boolean) = edit { it[K.carLyricsKeepTitle] = v }
    fun setAutoGrid(v: Boolean) = edit { it[K.autoGrid] = v }
    fun setShareYoutubeLinks(v: Boolean) = edit { it[K.shareYoutubeLinks] = v }
    fun setShowNerdStats(v: Boolean) = edit { it[K.showNerdStats] = v }
    fun setShowQuality(v: Boolean) = edit { it[K.showQuality] = v }
    fun setSquareVideoCovers(v: Boolean) = edit { it[K.squareVideoCovers] = v }
    fun setLyricsOnMobileData(v: Boolean) = edit { it[K.lyricsOnMobileData] = v }
    fun setBestPartButton(v: Boolean) = edit { it[K.bestPartButton] = v }
    fun setShowVideoSwitch(v: Boolean) = edit { it[K.showVideoSwitch] = v }
    fun setHoldSeekSeconds(v: Int) = edit { it[K.holdSeekSeconds] = v.coerceIn(0, 20) }
    fun setCanvasWithDownloads(v: Boolean) = edit { it[K.canvasWithDownloads] = v }
    fun setCanvasWithDownloadsCellular(v: Boolean) = edit { it[K.canvasWithDownloadsCellular] = v }
    fun setAudioQuality(v: AudioQuality) = edit { it[K.audioQuality] = v.name }
    fun setCellularQuality(v: AudioQuality) = edit { it[K.cellularQuality] = v.name }
    fun setPremiumStream(v: Boolean) = edit { it[K.premiumStream] = v }
    fun setAutoplay(v: Boolean) = edit { it[K.autoplay] = v }
    fun setAutoplaySource(v: AutoplaySource) = edit { it[K.autoplaySource] = v.name }
    fun setReplayCard(name: String) = edit { it[K.replayCard] = name }
    fun setRadioSongsOnly(v: Boolean) = edit { it[K.radioSongsOnly] = v }
    fun setSongsEverywhere(v: Boolean) = edit { it[K.songsEverywhere] = v }
    fun setShowTrackLength(v: Boolean) = edit { it[K.showTrackLength] = v }
    fun setAudioDiagnostics(v: Boolean) = edit { it[K.audioDiagnostics] = v }
    fun setSearchKeyboard(v: Boolean) = edit { it[K.searchKeyboard] = v }
    fun setDoubleTapSeekSeconds(v: Int) = edit { it[K.doubleTapSeekSeconds] = v }
    fun setStopOnSwipeAway(v: Boolean) = edit { it[K.stopOnSwipeAway] = v }
    fun setDataSaver(v: Boolean) = edit { it[K.dataSaver] = v }
    fun setVideoContinues(v: Boolean) = edit { it[K.videoContinues] = v }
    fun setLossless(v: Boolean) = edit { it[K.lossless] = v }
    fun setLosslessLocal(v: Boolean) = edit { it[K.losslessLocal] = v }
    fun setNormalize(v: Boolean) = edit { it[K.normalize] = v }
    fun setMix(v: Boolean) = edit { it[K.mix] = v }
    fun setMixSeconds(v: Int) = edit { it[K.mixSeconds] = v.coerceIn(1, MAX_CROSSFADE_SECONDS) }
    fun setMixAuto(v: Boolean) = edit { it[K.mixAuto] = v }
    fun setMixBeatMatch(v: Boolean) = edit { it[K.mixBeatMatch] = v }
    fun setMixKeepAlbums(v: Boolean) = edit { it[K.mixKeepAlbums] = v }
    fun setMixTempoOnCellular(v: Boolean) = edit { it[K.mixTempoOnCellular] = v }
    fun setMixAutomix(v: Boolean) = edit { it[K.mixAutomix] = v }
    fun setContentCountry(v: String) = edit { it[K.contentCountry] = v }
    fun setSkipSilence(v: Boolean) = edit { it[K.skipSilence] = v }
    fun setVideoMaxHeight(v: Int) = edit { it[K.videoMaxHeight] = v }
    fun setCacheSizeMb(v: Int) = edit { it[K.cacheSizeMb] = v }
    fun setDownloadWifiOnly(v: Boolean) = edit { it[K.downloadWifiOnly] = v }
    fun setDownloadLikes(v: Boolean) = edit { it[K.downloadLikes] = v }
    fun setSmartDownloads(v: Boolean) = edit { it[K.smartDownloads] = v }
    fun setSmartDownloadGb(v: Float) = edit { it[K.smartDownloadGb] = v }
    fun setOfflineGb(v: Float) = edit { it[K.offlineGb] = v }
    fun setSmartDownloadsCellular(v: Boolean) = edit { it[K.smartDownloadsCellular] = v }
    fun setEq(v: EqSettings) = edit { it[K.eq] = json.encodeToString(EqSettings.serializer(), v) }
    fun setHomeLayout(v: List<HomeSectionConfig>) = edit {
        it[K.homeLayout] = json.encodeToString(kotlinx.serialization.builtins.ListSerializer(HomeSectionConfig.serializer()), v)
    }
    fun setAutoAddSections(v: Boolean) = edit { it[K.autoAddSections] = v }
    fun setSearchSections(v: List<SearchSection>) = edit { it[K.searchSections] = v.joinToString(",") { s -> s.name } }
    fun setSearchChips(v: List<String>) = edit { it[K.searchChips] = v.joinToString(",") }
    fun setHomeHeader(v: HomeHeader) = edit { it[K.homeHeader] = v.name }
    fun setHomeHeaderHeight(v: HomeHeaderHeight) = edit { it[K.homeHeaderHeight] = v.name }
    fun setHomeHeaderPicture(v: String) = edit { it[K.homeHeaderPicture] = v }
    fun setHomeHideKind(kind: String, hide: Boolean) = edit {
        val now = (it[K.homeHideKinds]?.split(',')?.filter { k -> k.isNotBlank() }?.toSet() ?: emptySet()).let { s -> if (hide) s + kind else s - kind }
        it[K.homeHideKinds] = now.joinToString(",")
    }
    fun setReplayHours(v: Boolean) = edit { it[K.replayHours] = v }
    fun setGreetingText(v: String) = edit { it[K.greetingText] = v }
    fun setGreetingShowName(v: Boolean) = edit { it[K.greetingShowName] = v }
    fun setHomeShortcuts(v: List<HomeShortcut>) = edit { it[K.homeShortcuts] = v.joinToString(",") { s -> s.name } }
    fun setHomeRecentTiles(v: Int) = edit { it[K.homeRecentTiles] = v }
    fun setHomePlaylists(v: List<PinnedPlaylist>) = edit { it[K.homePlaylists] = json.encodeToString<List<PinnedPlaylist>>(v) }
    fun setHomeCustomizeButton(v: Boolean) = edit { it[K.homeCustomizeButton] = v }
    fun setHomeContinue(v: Boolean) = edit { it[K.homeContinue] = v }
    fun setQuickPicksRadio(v: Boolean) = edit { it[K.quickPicksRadio] = v }
    fun setSpeedDialYouTubeOnly(v: Boolean) = edit { it[K.speedDialYouTubeOnly] = v }
    fun setHomeCustomizeTopButton(v: Boolean) = edit { it[K.homeCustomizeTopButton] = v }
    fun setHomePodcastsButton(v: Boolean) = edit { it[K.homePodcastsButton] = v }
    fun setFontChoice(v: FontChoice) = edit { it[K.fontChoice] = v.name }
    /** After importing (or removing, [name] blank) the app's own font. */
    fun setAppFont(name: String) = edit { it[K.appFontName] = name; it[K.fontStamp] = System.currentTimeMillis() }
    fun setLyricsFont(v: String) = edit { it[K.lyricsFont] = v }
    fun setLyricsFontFile(name: String) = edit { it[K.lyricsFontName] = name; it[K.fontStamp] = System.currentTimeMillis() }
    fun setTextScale(v: Float) = edit { it[K.textScale] = v }
    /** A corners step: the slider goes back to following it. */
    fun setCorners(v: Corners) = edit { it[K.corners] = v.name; it.remove(K.cornerScale) }
    fun setCornerScale(v: Float) = edit { it[K.cornerScale] = v.coerceIn(0f, 2f) }
    fun setCoverShape(which: String, v: CoverShape) = edit { p ->
        val key = when (which) { "songs" -> K.songShape; "albums" -> K.albumShape; "artists" -> K.artistShape; "player" -> K.playerShape; else -> return@edit }
        p[key] = v.name
    }
    fun setButtonShape(v: ButtonShape) = edit { it[K.buttonShape] = v.name }
    fun setTabTint(v: TabTint) = edit { it[K.tabTint] = v.name }
    fun setTabLineHidden(v: Boolean) = edit { it[K.tabLineHidden] = v }
    fun setTypeWeight(v: TypeWeight) = edit { it[K.typeWeight] = v.name }
    fun setTypeSpacing(v: TypeSpacing) = edit { it[K.typeSpacing] = v.name }
    fun setPlayerTitleWeight(v: PlayerTitleWeight) = edit { it[K.playerTitleWeight] = v.name }
    /** Null: titles in the app's font. */
    fun setTitleFont(v: FontChoice?) = edit { if (v == null) it.remove(K.titleFont) else it[K.titleFont] = v.name }
    fun setPlayOutlined(v: Boolean) = edit { it[K.playOutlined] = v }
    fun setTypeClassic(v: Boolean) = edit { it[K.typeClassic] = v }
    fun setControlsClassic(v: Boolean) = edit { it[K.controlsClassic] = v }
    fun setUiDensity(v: UiDensity) = edit { it[K.uiDensity] = v.name }
    fun setTitleSize(v: TitleSize) = edit { it[K.titleSize] = v.name }
    fun setCardSize(v: CardSize) = edit { it[K.cardSize] = v.name }
    fun setReduceMotion(v: Boolean) = edit { it[K.reduceMotion] = v }
    fun setNavStyle(v: NavBarStyle) = edit { it[K.navStyle] = v.name }
    fun setNavLabels(v: NavLabels) = edit { it[K.navLabels] = v.name }
    fun setNavHideOnScroll(v: Boolean) = edit { it[K.navHideOnScroll] = v }
    fun setNavTabs(v: List<NavTab>) = edit { it[K.navTabs] = v.joinToString(",") { t -> t.name } }
    /** A tab's own name; blank gives it back its own. */
    fun setTabName(tab: NavTab, name: String) = edit {
        val names = (it[K.tabNames]?.let(::parseTabNames) ?: emptyMap()).toMutableMap()
        val clean = cleanTabName(name)
        if (clean.isEmpty() || clean == tab.label) names.remove(tab) else names[tab] = clean
        it[K.tabNames] = names.entries.joinToString("|") { (t, n) -> "${t.name}=$n" }
    }
    fun setNavBarSize(v: NavBarSize) = edit { it[K.navBarSize] = v.name }
    fun setNavBarFill(v: NavBarFill) = edit { it[K.navBarFill] = v.name }
    fun setSwipeTabs(v: Boolean) = edit { it[K.swipeTabs] = v }
    fun setMiniPlayerJoined(v: Boolean) = edit { it[K.miniPlayerJoined] = v }
    fun setLocalSections(v: List<LocalSection>) = edit { it[K.localSections] = v.joinToString(",") { t -> t.name } }
    fun setLocalSort(v: String) = edit { it[K.localSort] = v }
    fun setStartTab(v: NavTab) = edit { it[K.startTab] = v.name }
    fun setMiniPlayerStyle(v: MiniPlayerStyle) = edit { it[K.miniPlayerStyle] = v.name }
    fun setMiniSkipButtons(v: Boolean) = edit { it[K.miniSkipButtons] = v }
    fun setMiniPrevButton(v: Boolean) = edit { it[K.miniPrevButton] = v }
    fun setMiniPlayButton(v: Boolean) = edit { it[K.miniPlayButton] = v }
    fun setMiniProgress(v: MiniProgress) = edit { it[K.miniProgress] = v.name }
    fun setMiniProgressColor(v: ScrubberColor) = edit { it[K.miniProgressColor] = v.name }
    fun setMiniFillStrength(v: Float) = edit { it[K.miniFillStrength] = v }
    fun setMiniCoverColor(v: Boolean) = edit { it[K.miniCoverColor] = v }
    fun setMiniLargeCover(v: Boolean) = edit { it[K.miniLargeCover] = v }
    fun setPlayRing(v: Boolean) = edit { it[K.playRing] = v }
    fun setPlayingInPageColor(v: Boolean) = edit { it[K.playingInPageColor] = v }
    fun setPlayerBackground(v: PlayerBackground) = edit { it[K.playerBackground] = v.name }
    fun setPlayerBackdropShow(v: Float) = edit { it[K.playerBackdropShow] = v }
    fun setPlayerArtCorners(v: Int) = edit { it[K.playerArtCorners] = v }
    fun setTransportStyle(v: TransportStyle) = edit { it[K.transportStyle] = v.name }
    fun setCoverSize(v: CoverSize) = edit { it[K.coverSize] = v.name }
    fun setScrubberStyle(v: ScrubberStyle) = edit { it[K.scrubberStyle] = v.name }
    fun setPlayerLayout(v: PlayerLayout) = edit { it[K.playerLayout] = v.name }
    fun setVinylTonearm(v: Boolean) = edit { it[K.vinylTonearm] = v }
    fun setVinylTonearmStyle(v: TonearmStyle) = edit { it[K.vinylTonearmStyle] = v.name }
    fun setPlayerDeck(v: List<DeckPart>) = edit { it[K.playerDeck] = v.joinToString(",") { p -> p.name } }
    fun setPlayerButtons(v: List<PlayerButton>) = edit { it[K.playerButtons] = v.joinToString(",") { b -> b.name } }
    fun setSessionButtons(v: List<SessionButton>) = edit { it[K.sessionButtons] = v.joinToString(",") { b -> b.name } }
    fun setScrubberColor(v: ScrubberColor) = edit { it[K.scrubberColor] = v.name }
    fun setPlayerTitleAlign(v: PlayerTitleAlign) = edit { it[K.playerTitleAlign] = v.name }
    fun setPlayerTitleSize(v: PlayerTitleSize) = edit { it[K.playerTitleSize] = v.name }
    fun setPlayerTitleScroll(v: Boolean) = edit { it[K.playerTitleScroll] = v }
    fun setPlayerTimes(v: PlayerTimes) = edit { it[K.playerTimes] = v.name }
    fun setMeshSpeed(v: Float) = edit { it[K.meshSpeed] = v }
    fun setMeshIntensity(v: Float) = edit { it[K.meshIntensity] = v }
    fun setPlayerBlur(v: Float) = edit { it[K.playerBlur] = v }
    fun setCanvasFillsBackground(v: Boolean) = edit { it[K.canvasFillsBackground] = v }
    fun setScrubberThickness(v: Float) = edit { it[K.scrubberThickness] = v.coerceIn(0.6f, 2f) }
    fun setScrubberThumb(v: ScrubberThumb) = edit { it[K.scrubberThumb] = v.name }
    fun setVolumeMatchesProgress(v: Boolean) = edit { it[K.volumeMatchesProgress] = v }
    fun setPlayerHandle(v: Boolean) = edit { it[K.playerHandle] = v }
    fun setHideStatusBarPlayer(v: Boolean) = edit { it[K.hideStatusBarPlayer] = v }
    fun setPlayerNavBand(v: Boolean) = edit { it[K.playerNavBand] = v }
    fun setVisualizer(v: VisualizerStyle) = edit { it[K.visualizer] = v.name }
    fun setVisualizerColor(v: ScrubberColor) = edit { it[K.visualizerColor] = v.name }
    fun setLyricsStyle(v: LyricsStyle) = edit { it[K.lyricsStyle] = v.name }
    /** The blur's strength; the old switch follows (on above none), so older code paths and Looks agree. */
    fun setLyricsBlurAmount(v: Float) = edit { it[K.lyricsBlurAmount] = v; it[K.lyricsBlur] = v > 0f }
    fun setLyricsSpacing(v: Float) = edit { it[K.lyricsSpacing] = v }
    fun setLyricsOthersAlpha(v: Float) = edit { it[K.lyricsOthersAlpha] = v }
    fun setLyricsSungColor(v: LyricsColor) = edit { it[K.lyricsSungColor] = v.name }
    fun setLyricsSungCustom(v: Int) = edit { it[K.lyricsSungCustom] = v; it[K.lyricsSungColor] = LyricsColor.CUSTOM.name }
    fun setLyricsOtherColor(v: LyricsColor) = edit { it[K.lyricsOtherColor] = v.name }
    fun setLyricsOtherCustom(v: Int) = edit { it[K.lyricsOtherCustom] = v; it[K.lyricsOtherColor] = LyricsColor.CUSTOM.name }
    /** The lines' weight, as picked (1.8.0: Bold card's own Bold gives way to it). */
    fun setLyricsWeight(v: LyricsWeight) = edit { it[K.lyricsWeight] = v.name; it[K.lyricsBoldLines] = false }
    fun setLyricsBackingSize(v: Float) = edit { it[K.lyricsBackingSize] = v }
    fun setLyricsShadow(v: Boolean) = edit { it[K.lyricsShadow] = v }
    fun setLyricsUppercase(v: Boolean) = edit { it[K.lyricsUppercase] = v }
    fun setLyricsAhead(v: LyricsAhead) = edit { it[K.lyricsAhead] = v.name }
    fun setLyricsPosition(v: LyricsPosition) = edit { it[K.lyricsPosition] = v.name }
    fun setLyricsExtraSize(v: Float) = edit { it[K.lyricsExtraSize] = v }
    fun setLyricsExtraColor(v: LyricsColor) = edit { it[K.lyricsExtraColor] = v.name }
    fun setLyricsExtraItalic(v: Boolean) = edit { it[K.lyricsExtraItalic] = v }
    fun setLyricsExtraPlace(v: LyricsExtraPlace) = edit { it[K.lyricsExtraPlace] = v.name }
    fun setLyricsBackground(v: LyricsBackground) = edit { it[K.lyricsBackground] = v.name }
    fun setImmersiveBackground(v: LyricsBackground) = edit { it[K.immersiveBackground] = v.name }
    fun setLyricsBgColors(first: Int, second: Int) = edit { it[K.lyricsBgColor] = first; it[K.lyricsBgColor2] = second }
    fun setLyricsEverywhere(v: Boolean) = edit { it[K.lyricsEverywhere] = v }
    fun setLyricsGapMark(v: LyricsGapMark) = edit { it[K.lyricsGapMark] = v.name }
    // 1.8.0 lyrics look (#253)
    /** "Start from" [v]: as [LyricsLookPrefs.startFrom], every part back to what [v] sets. */
    fun setLyricsStartFrom(v: LyricsStyle) = edit { p ->
        p[K.lyricsStyle] = v.name
        K.lyricsParts.forEach { (k, _) -> @Suppress("UNCHECKED_CAST") p.remove(k as Preferences.Key<Any>) }
        if (v == LyricsStyle.CARD && p[K.lyricsBackground] != LyricsBackground.COVER_COLOR.name) p[K.lyricsBackground] = LyricsBackground.PLAYER.name
    }
    fun setLyricsMotion(v: LyricsMotion) = edit { it[K.lyricsMotion] = v.name }
    fun setLyricsWordByWord(v: Boolean) = edit { it[K.lyricsWordByWord] = v }
    fun setLyricsHalo(v: Boolean) = edit { it[K.lyricsHalo] = v }
    /** What's behind the lyrics page; [card]: Bold card, in place of the player's background. */
    fun setLyricsBehind(v: LyricsBackground, card: Boolean) = edit { it[K.lyricsBackground] = v.name; it[K.lyricsCard] = card }
    // 1.7.8
    fun setPanelPlayer(v: PanelPlayer) = edit { it[K.panelPlayer] = v.name }
    fun setQueueHeadings(v: Boolean) = edit { it[K.queueHeadings] = v }
    fun setQueueDjChip(v: Boolean) = edit { it[K.queueDjChip] = v }
    fun setCastMark(v: Boolean) = edit { it[K.castMark] = v }
    fun setImmersiveVideo(v: Boolean) = edit { it[K.immersiveVideo] = v }
    fun setBleedFit(v: BleedFit) = edit { it[K.bleedFit] = v.name }
    fun setListRows(v: ListRows) = edit { it[K.listRows] = v.name }
    fun setCoverFlight(v: Boolean) = edit { it[K.coverFlight] = v }
    fun setVideoControlsHide(v: Boolean) = edit { it[K.videoControlsHide] = v }
    fun setCoverFlightBack(v: Boolean) = edit { it[K.coverFlightBack] = v }
    fun setVideoButtonsHide(v: Boolean) = edit { it[K.videoButtonsHide] = v }
    fun setBleedRoomy(v: Boolean) = edit { it[K.bleedRoomy] = v }
    fun setQueueLengths(v: Boolean) = edit { it[K.queueLengths] = v }
    fun setQueuePlayedMoves(v: Boolean) = edit { it[K.queuePlayedMoves] = v }
    fun setQueueTidy(v: Boolean) = edit { it[K.queueTidy] = v }
    fun setAutoplayMaxMinutes(v: Int) = edit { it[K.autoplayMaxMinutes] = v.coerceIn(0, com.prism.music.data.AutoplayLength.MAX_MINUTES) }
    fun setNoVideoOnData(v: Boolean) = edit { it[K.noVideoOnData] = v }
    fun setGesturesUnderLyrics(v: Boolean) = edit { it[K.gesturesUnderLyrics] = v }
    fun setPlayerRemembersPage(v: Boolean) = edit { it[K.playerRemembersPage] = v }
    fun setLyricsSteady(v: Boolean) = edit { it[K.lyricsSteady] = v }
    fun setLockPortrait(v: Boolean) = edit { it[K.lockPortrait] = v }
    fun setGesturesEverywhere(v: Boolean) = edit { it[K.gesturesEverywhere] = v }
    fun setPageSlide(v: Boolean) = edit { it[K.pageSlide] = v }
    fun setTabBarPosition(v: TabBarPosition) = edit { it[K.tabBarPosition] = v.name }
    fun setTvAmbientMinutes(v: Int) = edit { it[K.tvAmbientMinutes] = v.coerceIn(com.prism.music.ui.tv.AMBIENT_KEEP_PLAYER, 60) }
    fun setDeskMode(v: Boolean) = edit { it[K.deskMode] = v }
    fun setTvLyricsScale(v: Float) = edit { it[K.tvLyricsScale] = v.coerceIn(0.75f, 1.5f) }
    fun setTvBackdropStyle(v: TvBackdropStyle) = edit { it[K.tvBackdropStyle] = v.name }
    fun setTvBackdropDim(v: Int) = edit { it[K.tvBackdropDim] = v.coerceIn(TvPrefs.DIM_LIGHTER, TvPrefs.DIM_DARKEST) }
    fun setTvAmbientBlack(v: Boolean) = edit { it[K.tvAmbientBlack] = v }
    fun setTvWelcomed() = edit { it[K.tvWelcomed] = true }
    /** The TV Home's rows ([TvPrefs.homeLayout]); an empty list is Home as it comes (Back to default). */
    fun setTvHomeLayout(v: List<HomeSectionConfig>) = edit {
        if (v.isEmpty()) it.remove(K.tvHomeLayout)
        else it[K.tvHomeLayout] = json.encodeToString(kotlinx.serialization.builtins.ListSerializer(HomeSectionConfig.serializer()), v)
    }
    fun setPauseOnMute(v: Boolean) = edit { it[K.pauseOnMute] = v }
    fun setPipMode(v: PipMode) = edit { it[K.pipMode] = v.name }
    fun setPanelSwipes(v: Boolean) = edit { it[K.panelSwipes] = v }
    fun setRecentShows(v: RecentShows) = edit { it[K.recentShows] = v.name }
    fun setQuickPicksSource(v: QuickPicksSource) = edit { it[K.quickPicksSource] = v.name }
    fun setSpeedDialYoursFirst(v: Boolean) = edit { it[K.speedDialYoursFirst] = v }
    fun setAutoplayNoRepeats(v: Boolean) = edit { it[K.autoplayNoRepeats] = v }
    fun setOwnInMix(v: OwnInMix) = edit { it[K.ownInMix] = v.name }
    fun setRadioTune(v: com.prism.music.data.foryou.RadioTune) = edit {
        it[K.radioNewness] = v.newness
        it[K.radioDepth] = v.depth
        it[K.radioEnergy] = v.energy
    }
    fun setEmbeddedLyrics(v: Boolean) = edit { it[K.embeddedLyrics] = v }
    fun setLocalSkipFolders(v: Set<String>) = edit { it[K.localSkipFolders] = v.joinToString("\n") }
    /** One at a time, read in the same edit, so quick ticks in a row don't undo one another. */
    fun setKeptPlaylist(key: String, keep: Boolean) = edit {
        val now = it[K.keptPlaylists]?.split('\n')?.filter { k -> k.isNotBlank() }?.toSet().orEmpty()
        it[K.keptPlaylists] = (if (keep) now + key else now - key).joinToString("\n")
    }

    /** [setKeptPlaylist] for several at once, in the store when this returns (sync's incoming changes). */
    suspend fun setKeptPlaylistsNow(keep: Map<String, Boolean>) = editNow {
        val now = it[K.keptPlaylists]?.split('\n')?.filter { k -> k.isNotBlank() }?.toSet().orEmpty()
        it[K.keptPlaylists] = (now + keep.filterValues { k -> k }.keys - keep.filterValues { k -> !k }.keys).joinToString("\n")
    }
    fun setQueueLocked(v: Boolean) = edit { it[K.queueLocked] = v }
    fun setScrollShowsControls(v: Boolean) = edit { it[K.scrollShowsControls] = v }
    fun setPlaylistGenres(v: Boolean) = edit { it[K.playlistGenres] = v }
    fun setArtistBio(v: Boolean) = edit { it[K.artistBio] = v }
    fun setArtistYou(v: Boolean) = edit { it[K.artistYou] = v }
    fun setArtistEssentials(v: Boolean) = edit { it[K.artistEssentials] = v }
    fun setArtistLiked(v: Boolean) = edit { it[K.artistLiked] = v }
    fun setScreenFades(v: Boolean) = edit { it[K.screenFades] = v }
    fun setCrossfadeMark(v: Boolean) = edit { it[K.crossfadeMark] = v }
    fun setBlendCovers(v: Boolean) = edit { it[K.blendCovers] = v }
    fun setButtonsPill(v: Boolean) = edit { it[K.buttonsPill] = v }
    fun setCrossfadeShape(v: Boolean) = edit { it[K.crossfadeShape] = v }
    fun setDownloadsAlbums(v: Boolean) = edit { it[K.downloadsAlbums] = v }
    fun setArtistLinks(v: Boolean) = edit { it[K.artistLinks] = v }
    fun setBackdropFade(v: Boolean) = edit { it[K.backdropFade] = v }
    fun setExplicitContent(v: ExplicitContent) = edit { it[K.explicitContent] = v.name }
    fun setPreferExplicit(v: Boolean) = edit { it[K.preferExplicit] = v }
    fun setVideoAsSong(v: Boolean) = edit { it[K.videoAsSong] = v }
    fun setSkipAiSongs(v: Boolean) = edit { it[K.skipAiSongs] = v }
    fun setSwipeFeed(v: Boolean) = edit { it[K.swipeFeed] = v }
    fun setReplayGraph(v: ReplayGraph) = edit { it[K.replayGraph] = v.name }
    fun setReplayStoryFont(v: Boolean) = edit { it[K.replayStoryFont] = v }
    fun setGlassBlur(v: Float) = edit { it[K.glassBlur] = v }
    fun setGlassFrost(v: Float) = edit { it[K.glassFrost] = v }
    fun setGlassMore(v: Boolean) = edit { it[K.glassMore] = v }
    fun setGradientDepth(v: Float) = edit { it[K.gradientDepth] = v }
    /** #296: history paused until [until] (0: on again). */
    fun setHistoryPausedUntil(until: Long) = edit { if (until > 0) it[K.historyPausedUntil] = until else it.remove(K.historyPausedUntil) }
    fun setPlayCountSeconds(v: Int) = edit { it[K.playCountSeconds] = v.coerceIn(0, 600) }
    fun setPlayCountOnAccount(v: Boolean) = edit { it[K.playCountOnAccount] = v }
    fun setLockScreen(v: Boolean) = edit { it[K.lockScreen] = v }
    fun setLockScreenLayout(v: LockLayout) = edit { it[K.lockScreenLayout] = v.name }
    fun setLockScreenVolume(v: Boolean) = edit { it[K.lockScreenVolume] = v }
    fun setLockScreenLike(v: Boolean) = edit { it[K.lockScreenLike] = v }
    fun setLockScreenOutput(v: Boolean) = edit { it[K.lockScreenOutput] = v }
    fun setLockScreenRepeat(v: Boolean) = edit { it[K.lockScreenRepeat] = v }
    fun setLockScreenUpNext(v: Boolean) = edit { it[K.lockScreenUpNext] = v }
    fun setLockScreenPaused(v: LockPaused) = edit { it[K.lockScreenPaused] = v.name }
    fun setLockScreenHideSong(v: Boolean) = edit { it[K.lockScreenHideSong] = v }
    // 1.8.4 (#406, #404, #416, D57, PR #400, D54, D53, D55).
    fun setRowSwipes(v: Boolean) = edit { it[K.rowSwipes] = v }
    fun setLyricsOffsetMs(v: Int) = edit { it[K.lyricsOffsetMs] = v.coerceIn(BehaviorPrefs.LYRICS_OFFSET_MS) }
    fun setKeepShuffle(v: Boolean) = edit { it[K.keepShuffle] = v }
    fun setRecapNotify(v: Boolean) = edit { it[K.recapNotify] = v }
    fun setMilestoneNotify(v: Boolean) = edit { it[K.milestoneNotify] = v }
    fun setFinishLyric(v: Boolean) = edit { it[K.finishLyric] = v }
    fun setFaceDownPause(v: Boolean) = edit { it[K.faceDownPause] = v }
    fun setFaceDownStayPaused(v: Boolean) = edit { it[K.faceDownStayPaused] = v }
    fun setFaceDownSensitivity(v: Int) = edit { it[K.faceDownSensitivity] = v.coerceIn(0, 2) }
    fun setPauseOnDuck(v: Boolean) = edit { it[K.pauseOnDuck] = v }
    fun setCarHoldSeeks(v: Boolean) = edit { it[K.carHoldSeeks] = v }
    fun setLyricsCoverPlays(v: Boolean) = edit { it[K.lyricsCoverPlays] = v }
    fun setSmoothScrolling(v: Boolean) = edit { it[K.smoothScrolling] = v }
    /** #614: whether Performance mode keeps [part] running ([BehaviorPrefs.performanceKeeps]). */
    fun setPerformanceKeeps(part: PerformancePart, keep: Boolean) = edit {
        val now = it[K.performanceKeeps]?.split(',')?.filter { n -> n.isNotEmpty() }?.toMutableSet() ?: mutableSetOf()
        if (keep) now += part.name else now -= part.name
        it[K.performanceKeeps] = PerformancePart.entries.filter { p -> p.name in now }.joinToString(",") { p -> p.name }
    }
    fun setSupported(v: Boolean) = edit { it[K.supported] = v }
    fun setSpotifyMobileData(v: Boolean) = edit { it[K.spotifyMobileData] = v }
    /** Phone/desktop sync: "Keep look and settings the same" ([BehaviorPrefs.syncLookSettings]). */
    fun setSyncLookSettings(v: Boolean) = edit { it[K.syncLookSettings] = v }
    // 1.8.6 Canvas ([CanvasPrefs]).
    fun setCanvasCovers(v: Boolean) = edit { it[K.canvasCovers] = v }
    fun setCanvasUseVideos(v: Boolean) = edit { it[K.canvasUseVideos] = v }

    /**
     * Settings' "Animated covers" and "Canvas" switches ([CanvasKinds]), in one write: Canvas on while either is on, and
     * then both flags as asked; both off turns Canvas off and leaves the two flags as stored. [covers] or [videos] null:
     * that one as it shows now, read in the same write (so two calls in a row, as "Reset this page" makes, never race).
     */
    fun setCanvasKinds(covers: Boolean? = null, videos: Boolean? = null) = edit { p ->
        val d = AppSettings()
        val was = CanvasStored(p[K.canvasEnabled] ?: d.behavior.canvas.enabled, p[K.canvasCovers] ?: d.behavior.canvas.covers, p[K.canvasUseVideos] ?: d.behavior.canvas.useVideos)
        val now = CanvasKinds.shown(was)
        val want = CanvasKinds(covers ?: now.covers, videos ?: now.videos)
        val to = want.toStored(was)
        p[K.canvasEnabled] = to.enabled
        if (want.any) {
            p[K.canvasCovers] = to.covers
            p[K.canvasUseVideos] = to.videos
        }
    }
    fun setCanvasVideoFirst(v: Boolean) = edit { it[K.canvasVideoFirst] = v }
    fun setCanvasKeepControls(v: Boolean) = edit { it[K.canvasKeepControls] = v }
    fun setCanvasLyrics(v: Boolean) = edit { it[K.canvasLyrics] = v }
    fun setCanvasLighter(v: Boolean) = edit { it[K.canvasLighter] = v }
    fun setCanvasEdgeCover(v: Boolean) = edit { it[K.canvasEdgeCover] = v }
    fun setCanvasMovesInSaver(v: Boolean) = edit { it[K.canvasMovesInSaver] = v }
    fun setCanvasImmersiveSource(v: ImmersiveCanvasSource) = edit { it[K.canvasImmersiveSource] = v.name }
    fun setCanvasVideosOnCellular(v: Boolean) = edit { it[K.canvasVideosCellular] = v }
    /** 1.8.7.6, the switch in Canvas's sheet: set by hand, the one-time offer is never shown again. */
    fun setCanvasSpotifyFirst(v: Boolean) = edit { it[K.canvasSpotifyFirst] = v; it[K.canvasSpotifyOffered] = true }
    /**
     * 1.8.7.6, the one-time offer after a Spotify sign-in: "Turn on" ([turnOn]) sets the switch; either answer means it
     * is never offered again. (Not a setter: the switch's one home is Canvas's sheet on Player.)
     */
    fun answerSpotifyCanvasOffer(turnOn: Boolean) = edit {
        if (turnOn) it[K.canvasSpotifyFirst] = true
        it[K.canvasSpotifyOffered] = true
    }
    fun setShuffleButton(v: ShuffleButton) = edit { it[K.shuffleButton] = v.name }
    fun setAddToQueue(v: AddToQueue) = edit { it[K.addToQueue] = v.name }
    fun setTapSong(v: TapSong) = edit { it[K.tapSong] = v.name }
    fun setPlayedTap(v: PlayedTap) = edit { it[K.playedTap] = v.name }
    fun setQueueTapSkips(v: Boolean) = edit { it[K.queueTapSkips] = v }
    fun setCarLyricsLines(v: CarLyricsLines) = edit { it[K.carLyricsLines] = v.name }
    fun setCarScreenOn(v: Boolean) = edit { it[K.carScreenOn] = v }
    /** I262: the car's root folders, a comma list of ids; blank puts the usual four back. */
    fun setCarFolders(v: String) = edit { if (v.isBlank()) it.remove(K.carFolders) else it[K.carFolders] = v }
    fun setPlayerScreenOn(v: Boolean) = edit { it[K.playerScreenOn] = v }
    fun setSidewaysVideoFull(v: Boolean) = edit { it[K.sidewaysVideoFull] = v }
    fun setVideoFillFullscreen(v: Boolean) = edit { it[K.videoFillFullscreen] = v }
    fun setShowPlayingFromPlaylist(v: Boolean) = edit { it[K.showPlayingFromPlaylist] = v }
    fun setPlayerCoverSharp(v: Boolean) = edit { it[K.playerCoverSharp] = v }
    /** #616: marks [key] (a Bluetooth output's) as the car, with its [name]; a blank key forgets the car. */
    fun setCarDevice(key: String, name: String) = edit {
        if (key.isBlank()) { it.remove(K.carDeviceKey); it.remove(K.carDeviceName) } else { it[K.carDeviceKey] = key; it[K.carDeviceName] = name }
    }
    fun setLocatePlaying(v: Boolean) = edit { it[K.locatePlaying] = v }
    fun setLockScreenPlayerLook(v: Boolean) = edit { it[K.lockScreenPlayerLook] = v }
    /** D55: both switches in one edit ([FullWidthPictures]). */
    fun setFullWidthPictures(v: FullWidthPictures) = edit {
        it[K.playlistHeroCover] = v != FullWidthPictures.OFF
        it[K.albumHeroCover] = v == FullWidthPictures.ALBUMS_AND_PLAYLISTS
    }

    // 1.8.0 player editor
    /** A comma-separated set of names (unknown ones skipped): a Look or backup from a later Prism still opens. */
    private inline fun <reified E : Enum<E>> namesOf(v: String?): List<E> =
        v.orEmpty().split(',').mapNotNull { n -> enumValues<E>().firstOrNull { it.name == n } }.distinct()

    private fun readParts(p: Preferences): PlayerParts {
        val d = PlayerParts()
        return PlayerParts(
            hidden = namesOf<PlayerPart>(p[K.playerHiddenParts]).filter { it in PlayerPart.NEW }.toSet(),
            menuHidden = namesOf<MenuAction>(p[K.playerMenuHidden]).filter { it.foldable }.toSet(),
            // Set (even to none): as picked; never set: the menu's own four.
            menuTiles = p[K.playerMenuTiles]?.let { v -> namesOf<MenuAction>(v).filter { !it.fromPlayer }.take(MenuAction.MAX_TILES) } ?: d.menuTiles,
        )
    }

    /** Shows or hides [part] on the player, in its own switch where it has one ("What's on the player"). */
    fun setPartShown(part: PlayerPart, on: Boolean) = edit {
        when (part) {
            PlayerPart.HANDLE -> it[K.playerHandle] = on
            PlayerPart.FROM_ALBUM -> it[K.showPlayingFrom] = on
            PlayerPart.LYRIC_LINE -> it[K.lyricsOnPlayer] = on
            // Times back: both, as the player first had them (left / elapsed only are picked in Title and times).
            PlayerPart.TIMES -> it[K.playerTimes] = if (on) PlayerTimes.BOTH.name else PlayerTimes.NONE.name
            PlayerPart.QUALITY -> it[K.showQuality] = on
            PlayerPart.BEST_PART -> it[K.bestPartButton] = on
            PlayerPart.SHUFFLE_REPEAT -> it[K.playerShuffleRepeat] = on
            PlayerPart.VOLUME -> it[K.hideVolumeBar] = !on
            PlayerPart.OUTPUT -> it[K.showOutputDevice] = on
            PlayerPart.NAV_BAND -> it[K.playerNavBand] = on
            PlayerPart.CROSSFADE_MARK -> it[K.crossfadeMark] = on
            PlayerPart.BLEND_COVERS -> it[K.blendCovers] = on
            else -> {
                val hidden = namesOf<PlayerPart>(it[K.playerHiddenParts]).toSet().let { h -> if (on) h - part else h + part }
                if (hidden.isEmpty()) it.remove(K.playerHiddenParts) else it[K.playerHiddenParts] = hidden.joinToString(",") { h -> h.name }
            }
        }
    }

    /** Shows [action] in the ⋯ menu's groups, or folds it under "More" ("Edit this menu"). */
    fun setMenuShown(action: MenuAction, on: Boolean) = edit {
        val hidden = namesOf<MenuAction>(it[K.playerMenuHidden]).toSet().let { h -> if (on) h - action else h + action }
        if (hidden.isEmpty()) it.remove(K.playerMenuHidden) else it[K.playerMenuHidden] = hidden.joinToString(",") { h -> h.name }
    }

    /** The ⋯ menu's quick tiles, in order (up to four); the menu's own four when they're those again. */
    fun setMenuTiles(v: List<MenuAction>) = edit {
        val tiles = v.filter { a -> !a.fromPlayer }.distinct().take(MenuAction.MAX_TILES)
        if (tiles == MenuAction.DEFAULT_TILES) it.remove(K.playerMenuTiles) else it[K.playerMenuTiles] = tiles.joinToString(",") { t -> t.name }
    }

    /** Edit this menu → "Back to Prism's menu". */
    fun resetMenu() = edit { it.remove(K.playerMenuHidden); it.remove(K.playerMenuTiles) }

    fun setCrossfadeCurve(v: CrossfadeCurve) = edit { it[K.crossfadeCurve] = v.name }
    fun setNormalizeTarget(v: Int) = edit { it[K.normalizeTarget] = v.coerceIn(-30, -5) }
    fun setNormalizeAlbums(v: Boolean) = edit { it[K.normalizeAlbums] = v }
    fun setMusicDefaults(speed: Float, pitch: Int) = edit {
        it[K.musicSpeedDefault] = speed.coerceIn(0.5f, 2f); it[K.musicPitchDefault] = pitch.coerceIn(-12, 12)
    }
    fun setSkipSilenceEpisodes(v: Boolean) = edit { it[K.skipSilenceEpisodes] = v }
    fun setSleepFade(v: Int) = edit { it[K.sleepFade] = v.coerceIn(0, 60) }
    fun setPauseFade(v: Boolean) = edit { it[K.pauseFade] = v }
    fun setOwnLossyFiles(v: Boolean) = edit { it[K.ownLossyFiles] = v }
    fun setSkipBlend(v: Boolean) = edit { it[K.skipBlend] = v }
    fun setLyricsStripAlign(v: LyricsAlign) = edit { it[K.lyricsStripAlign] = v.name }
    fun setLyricsStripTwoLines(v: Boolean) = edit { it[K.lyricsStripTwoLines] = v }
    fun setMergeLikedVideos(v: Boolean) = edit { it[K.mergeLikedVideos] = v }
    fun setHideStatusBar(v: Boolean) = edit { it[K.hideStatusBar] = v }
    fun setVolumeControl(v: VolumeControl) = edit { it[K.volumeControl] = v.name }
    fun setAppVolume(v: Float) = edit { it[K.appVolume] = v.coerceIn(0f, 1f) }
    /** One of the gestures ([which]: "cover_swipe_left" … "mini_swipe_down", the setting's stored name). */
    fun setGesture(which: String, v: PlayerGesture) = edit { p ->
        val key = gestureKeys[which] ?: return@edit
        p[key] = v.name
    }
    private val gestureKeys = listOf(
        K.coverTap, K.coverSwipeLeft, K.coverSwipeRight, K.coverSwipeUp, K.coverDoubleTap, K.coverLongPress, K.miniSwipeLeft, K.miniSwipeRight, K.miniSwipeDown, K.miniSwipeUp,
    ).associateBy { it.name }
    fun setArtShrinkOnPause(v: Boolean) = edit { it[K.artShrinkOnPause] = v }
    fun setShowOutputDevice(v: Boolean) = edit { it[K.showOutputDevice] = v }
    fun setLyricsAlign(v: LyricsAlign) = edit { it[K.lyricsAlign] = v.name }
    fun setLibraryView(v: LibraryView) = edit { it[K.libraryView] = v.name; it.remove(K.libraryViews) }
    /** One Library tab's view ("PLAYLISTS", "ALBUMS", "ARTISTS"). */
    fun setLibraryTabView(tab: String, v: LibraryView) = edit {
        val views = (it[K.libraryViews]?.let(::parseLibraryViews) ?: emptyMap()) + (tab to v)
        it[K.libraryViews] = views.entries.joinToString("|") { (t, view) -> "$t=${view.name}" }
    }
    fun setLibraryColumns(v: LibraryColumns) = edit { it[K.libraryColumns] = v.name }
    fun setLibrarySubtitles(v: Boolean) = edit { it[K.librarySubtitles] = v }
    fun setLibraryStartTab(v: String) = edit { it[K.libraryStartTab] = v }
    fun setLibraryLastTab(v: String) = edit { it[K.libraryLastTab] = v }
    fun setLibraryTiles(v: List<LibraryTile>) = edit { it[K.libraryTiles] = v.joinToString(",") { t -> t.name } }
    fun setLibraryPlaylistsFirst(v: Boolean) = edit { it[K.libraryPlaylistsFirst] = v }
    // 1.8.9.5 (plan §12.11): the new settings' setters; each one's row comes with its item.
    fun setLyricsOnVideos(v: Boolean) = edit { it[K.lyricsOnVideos] = v }
    fun setFloatingLyrics(v: Boolean) = edit { it[K.floatingLyrics] = v }
    fun setFloatingLyricsPlace(v: String) = edit { it[K.floatingLyricsPlace] = v }
    fun setFloatingLyricsSize(v: Float) = edit { it[K.floatingLyricsSize] = v.coerceIn(0.8f, 1.6f) }
    fun setLyricsSingScore(v: Boolean) = edit { it[K.lyricsSingScore] = v }
    fun setCarLyricsTranslation(v: Boolean) = edit { it[K.carLyricsTranslation] = v }
    fun setLyricsMotionSpeed(v: Float) = edit { it[K.lyricsMotionSpeed] = v.coerceIn(0.5f, 2f) }
    fun setEqCompatible(v: Boolean) = edit { it[K.eqCompatible] = v }
    fun setNavBarTint(v: NavBarTint) = edit { it[K.navBarTint] = v.name }
    fun setCanvasBrightness(v: Float) = edit { it[K.canvasBrightness] = v.coerceIn(0.5f, 1.5f) }
    fun setScreenSpeed(v: ScreenSpeed) = edit { it[K.screenSpeed] = v.name }
    fun setLibraryHiddenTabs(v: Set<String>) = edit { it[K.libraryHiddenTabs] = (v - "PLAYLISTS").sorted().joinToString(",") }
    fun setLibraryHideButtons(v: Set<String>) = edit { it[K.libraryHideButtons] = v.sorted().joinToString(",") }
    fun setPlaylistLengthFormat(v: PlaylistLengthFormat) = edit { it[K.playlistLengthFormat] = v.name }
    /** Sync 1b: the switch, set by hand (the one question at pairing then isn't asked). */
    fun setPlaylistMirror(v: Boolean) = edit { it[K.playlistMirror] = v; it[K.playlistMirrorOffered] = true }
    /** Sync 1b (D2): the question at pairing answered: Yes turns the switch on; Not now (or a swipe away) leaves it off. */
    fun answerPlaylistMirrorOffer(turnOn: Boolean) = edit {
        if (turnOn) it[K.playlistMirror] = true
        it[K.playlistMirrorOffered] = true
    }
    fun setLibraryFoldersLast(v: Boolean) = edit { it[K.libraryFoldersLast] = v }
    fun setHomeYouTubeOnly(v: Boolean) = edit { it[K.homeYoutubeOnly] = v }
    fun setSpeedDialRows(v: Int) = edit { it[K.speedDialRows] = if (v in listOf(3, 5, 6)) v else 3 }
    fun setPlaylistHeroCover(v: Boolean) = edit { it[K.playlistHeroCover] = v }
    fun setFrostedPages(v: Boolean) = edit { it[K.frostedPages] = v }
    fun setReplayThemeColors(v: Boolean) = edit { it[K.replayThemeColors] = v }
    fun setPerformanceMode(v: Boolean) = edit { it[K.performanceMode] = v; it[K.performanceOffered] = true }
    fun setPerformanceOffered() = edit { it[K.performanceOffered] = true }

    /** Puts every look & layout option back to how Prism ships (colors and backgrounds are left alone). */
    @Suppress("UNCHECKED_CAST")
    fun resetLook() = edit { p ->
        K.look.forEach { p.remove(it as Preferences.Key<Any>) }
        putNewInstallLook(p, K.look.map { it.name })
    }
}
