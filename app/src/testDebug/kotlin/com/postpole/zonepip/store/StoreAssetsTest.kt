package com.postpole.zonepip.store

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.testTag
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import com.postpole.zonepip.R
import com.postpole.zonepip.data.RegionStyleMode
import com.postpole.zonepip.debug.DemoSeed
import com.postpole.zonepip.engine.Catalog
import com.postpole.zonepip.engine.Cell
import com.postpole.zonepip.engine.CellState
import com.postpole.zonepip.engine.GameBoard
import com.postpole.zonepip.engine.Solver
import com.postpole.zonepip.stats.LevelResult
import com.postpole.zonepip.ui.AppNavHost
import com.postpole.zonepip.ui.TestApp
import com.postpole.zonepip.ui.game.Board
import com.postpole.zonepip.ui.game.DailyStreaks
import com.postpole.zonepip.ui.game.GameContent
import com.postpole.zonepip.ui.game.GameUiState
import com.postpole.zonepip.ui.theme.ZonepipTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assume.assumeNotNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate

/**
 * Renders the Play store assets from the app's real launcher icon and real composables (demo data
 * only). It does nothing unless `-PstoreAssetsDir=<dir>` is passed to Gradle, so normal test runs
 * write no files. Regenerate everything with:
 *
 *     ./gradlew testDebugUnitTest --tests '*StoreAssetsTest' -PstoreAssetsDir=docs/store
 *
 * Screens are 1080x1920 (a 432x768dp phone at 400dpi, 9:16).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w432dp-h768dp-400dpi")
class StoreAssetsTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val tmp = TemporaryFolder()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val outDir: File? = System.getProperty("zonepip.storeAssetsDir")?.takeIf { it.isNotBlank() }?.let(::File)
    private lateinit var app: TestApp

    @Before
    fun setUp() {
        assumeNotNull(outDir)
        app = TestApp(context, tmp.newFolder())
    }

    @After
    fun tearDown() {
        if (::app.isInitialized) app.close()
    }

    private fun string(id: Int, vararg args: Any) = context.getString(id, *args)

    private fun clickable(label: String): SemanticsMatcher = hasText(label) and hasClickAction()

    /**
     * Lets DataStore/Room (real IO threads) and the first frames finish. The clock is stepped by hand
     * because the Game timer's endless one-second loop would otherwise keep Compose from ever idling.
     */
    private fun settle() {
        composeRule.mainClock.autoAdvance = false
        repeat(30) {
            Thread.sleep(50)
            composeRule.mainClock.advanceTimeBy(100)
        }
        composeRule.mainClock.advanceTimeByFrame()
    }

    /** Steps the clock until [matcher] shows up (the board is generated off the main thread). */
    private fun waitFor(matcher: SemanticsMatcher, timeoutMs: Long = 60_000) {
        composeRule.mainClock.autoAdvance = false
        val end = System.currentTimeMillis() + timeoutMs
        while (composeRule.onAllNodes(matcher).fetchSemanticsNodes().isEmpty()) {
            check(System.currentTimeMillis() < end) { "Timed out waiting for $matcher" }
            Thread.sleep(50)
            composeRule.mainClock.advanceTimeBy(100)
        }
    }

    private fun save(bitmap: Bitmap, relative: String, opaque: Boolean = true) {
        val file = File(outDir!!, relative).also { it.parentFile!!.mkdirs() }
        // Play wants the feature graphic and screenshots as 24-bit PNG without an alpha channel; a bitmap
        // marked as having no alpha is encoded as RGB.
        bitmap.setHasAlpha(!opaque)
        file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
    }

    /**
     * Draws the activity window into a bitmap (the whole window, or just the node tagged [tag]).
     * Compose's own `captureToImage` waits for a real frame, which never comes under Robolectric's
     * paused main looper, so the window's view tree is drawn directly instead.
     */
    private fun capture(tag: String? = null): Bitmap {
        val decor = composeRule.activity.window.decorView
        val window = Bitmap.createBitmap(decor.width, decor.height, Bitmap.Config.ARGB_8888)
        decor.draw(Canvas(window))
        if (tag == null) return window
        val b = composeRule.onNodeWithTag(tag).fetchSemanticsNode().boundsInWindow
        return Bitmap.createBitmap(window, b.left.toInt(), b.top.toInt(), b.width.toInt(), b.height.toInt())
    }

    private fun shot(name: String) = save(capture(), "screenshots/$name.png")

    /** Demo data: the `docs/SCREENSHOTS.md` state, plus play details so Stats has numbers. */
    private fun seed() = runBlocking {
        val times = listOf(48L, 71L, 95L, 120L, 156L, 188L, 214L, 260L, 305L, 342L, 391L)
        DemoSeed.CLEARED_LEVELS.sorted().forEachIndexed { i, id ->
            val size = checkNotNull(Catalog.byId(id)).level.size
            app.games.markCompleted(id, LevelResult(id, size, times[i % times.size], i % 3, i % 4))
        }
        DemoSeed.apply(app.games, app.settings, LocalDate.now())
    }

    private fun showApp() {
        composeRule.setContent {
            ZonepipTheme(darkTheme = false, dynamicColor = false) { AppNavHost(screens = app.screens()) }
        }
        settle()
    }

    private fun tapBottomBar(labelRes: Int) {
        composeRule.onNode(clickable(string(labelRes))).performClick()
        settle()
    }

    @Test
    fun appScreens() {
        seed()
        showApp()
        shot("1-levels")

        tapBottomBar(R.string.nav_game)
        waitFor(clickable(string(R.string.game_hint)))
        settle()
        shot("2-game")

        composeRule.onNode(clickable(string(R.string.game_hint))).performClick()
        settle()
        shot("3-game-hint")

        tapBottomBar(R.string.nav_levels)
        composeRule.onNode(clickable(string(R.string.stats_open))).performClick()
        waitFor(hasText(string(R.string.stats_levels_cleared, DemoSeed.CLEARED_LEVELS.size)))
        settle()
        shot("5-stats")

        composeRule.onNode(androidx.compose.ui.test.hasContentDescription(string(R.string.back)) and hasClickAction())
            .performClick()
        settle()
        tapBottomBar(R.string.nav_settings)
        shot("6-settings")

        composeRule.onNode(clickable(string(R.string.how_to_play_title))).performScrollTo().performClick()
        settle()
        shot("7-how-to-play")
    }

    /** A real catalog board, fully and correctly marked, on the real cleared card with a Daily streak. */
    @Test
    fun clearedLevel() {
        val level = checkNotNull(Catalog.byId("easy-9"))
        val board = GameBoard(level.level)
        checkNotNull(Solver.solve(level.level)).forEach(board::place)
        // Shown the way the Daily puzzle is: titled "Daily", with the streak card and no "next level".
        val state = boardState(level.id, "Daily", board).copy(daily = DailyStreaks(5, 5))
        composeRule.setContent {
            ZonepipTheme(darkTheme = false, dynamicColor = false) {
                GameContent(
                    state = state, onTap = {}, onLongPress = {}, onUndo = {}, onRestart = {}, onHint = {}, onNext = {},
                    showTimer = false,
                )
            }
        }
        settle()
        shot("4-level-cleared")
    }

    @Test
    fun icon512() {
        val adaptive = checkNotNull(ContextCompat.getDrawable(context, R.mipmap.ic_launcher))
            as android.graphics.drawable.AdaptiveIconDrawable
        val px = 512
        // Adaptive layers are 108dp; a launcher shows the central 72dp. Scale so that 72dp fills 512px.
        val full = (px * 108f / 72f).toInt()
        val off = -(full - px) / 2
        val bitmap = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        listOfNotNull(adaptive.background, adaptive.foreground).forEach {
            it.setBounds(off, off, off + full, off + full)
            it.draw(canvas)
        }
        save(bitmap, "icon-512.png", opaque = false) // Play asks for a 32-bit PNG for the icon
    }

    @Test
    fun featureGraphic() {
        val level = checkNotNull(Catalog.byId("easy-9"))
        val board = GameBoard(level.level)
        checkNotNull(Solver.solve(level.level)).take(DemoSeed.AUTOSAVE_MARKERS).forEach(board::place)
        val state = boardState(level.id, level.title, board)
        val teal = Color(0xFF0F766E)
        composeRule.setContent {
            // 1 px = 1 dp so the captured node is exactly 1024x500 pixels.
            CompositionLocalProvider(LocalDensity provides Density(1f, 1f)) {
                ZonepipTheme(darkTheme = false, dynamicColor = false) {
                    Box(Modifier.requiredSize(1024.dp, 500.dp).background(teal).testTag("feature")) {
                        Row(
                            Modifier.requiredSize(1024.dp, 500.dp).padding(start = 8.dp, end = 56.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Image(
                                painterResource(R.drawable.ic_launcher_foreground),
                                contentDescription = null,
                                modifier = Modifier.size(250.dp),
                            )
                            Column(Modifier.size(386.dp, 300.dp).padding(start = 8.dp, end = 16.dp), verticalArrangement = Arrangement.Center) {
                                Text(
                                    string(R.string.app_name),
                                    color = Color.White,
                                    fontSize = 64.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    "One marker per row, column and region.",
                                    color = Color(0xFFFDE68A),
                                    fontSize = 24.sp,
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.size(300.dp).clip(RoundedCornerShape(16.dp)),
                            ) {
                                Box(Modifier.padding(10.dp), contentAlignment = Alignment.Center) {
                                    Board(
                                        state = state,
                                        regionStyle = RegionStyleMode.COLOURS_PATTERNS,
                                        onTap = {},
                                        onLongPress = {},
                                        soundEnabled = false,
                                        hapticsEnabled = false,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        settle()
        save(capture("feature"), "feature-graphic-1024x500.png")
    }

    private fun boardState(id: String, title: String, board: GameBoard): GameUiState {
        val n = board.level.size
        return GameUiState(
            levelId = id,
            title = title,
            size = n,
            regions = (0 until n * n).map { board.level.regionOf(it / n, it % n) },
            cells = (0 until n * n).map { board.stateAt(Cell(it / n, it % n)) },
            conflictCells = emptySet(),
            canUndo = board.canUndo,
            solved = board.isSolved(),
            hint = null,
            hasNext = false,
        )
    }
}
