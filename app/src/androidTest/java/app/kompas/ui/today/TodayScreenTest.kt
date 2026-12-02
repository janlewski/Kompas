package app.kompas.ui.today

import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.kompas.R
import app.kompas.domain.model.ALL_TILES
import app.kompas.domain.model.SymptomTag
import app.kompas.domain.model.TILE_NOTES
import app.kompas.domain.model.ThemePref
import app.kompas.ui.material.KompasMaterial
import app.kompas.ui.nav.LocalShellChrome
import app.kompas.ui.nav.ShellChrome
import app.kompas.ui.theme.KompasTheme
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TodayScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val presets = listOf(360, 420, 480, 540)

    @Test
    fun threeRatingsAndSaveAreFourTaps() {
        fourTaps(KompasMaterial.Solid)
    }

    @Test
    fun threeRatingsAndSaveAreFourTapsInGlass() {
        fourTaps(KompasMaterial.Glass)
    }

    private fun fourTaps(material: KompasMaterial) {
            val saved = mutableListOf<TodayDraft>()
            show(material = material, onSave = { draft ->
                saved += draft
                SaveFeedback.Saved
            })
            compose.mainClock.autoAdvance = false
            settle()
            compose.onNodeWithTag(TodayTags.rating("stress", 2)).performClick()
            compose.onNodeWithTag(TodayTags.rating("physical", 4)).performClick()
            compose.onNodeWithTag(TodayTags.rating("mental", 3)).performClick()
            compose.onNodeWithTag(TodayTags.SAVE).performClick()
            settle(400)
            assertEquals(1, saved.size)
            assertEquals(2, saved[0].stress)
            assertEquals(4, saved[0].physical)
            assertEquals(3, saved[0].mental)
            assertTrue(saved[0].stressTouched)
            compose.onNodeWithText(text(R.string.saved_snackbar)).assertIsDisplayed()
            compose.onNodeWithTag(TodayTags.rating("stress", 2)).assertIsNotSelected()
            compose.mainClock.autoAdvance = true
    }

    @Test
    fun undoRestoresTheDraftAndReportsTheTap() {
        var undone = false
        val state = TodayState(TodayDraft())
        show(
            state = state,
            onUndo = {
                undone = true
                true
            },
        )
        compose.mainClock.autoAdvance = false
        settle()
        compose.onNodeWithTag(TodayTags.rating("stress", 2)).performClick()
        compose.onNodeWithTag(TodayTags.SAVE).performClick()
        settle(400)
        compose.onNodeWithTag(TodayTags.rating("stress", 2)).assertIsNotSelected()
        compose.onNodeWithText(text(R.string.action_undo)).performClick()
        settle(200)
        assertTrue(undone)
        compose.onNodeWithTag(TodayTags.rating("stress", 2)).assertIsSelected()
        assertEquals(2, state.draft.stress)
    }

    @Test
    fun aFailedSaveKeepsTheEntryAndShowsTheMessage() {
        show(onSave = { SaveFeedback.Failed(text(R.string.error_range), retry = false) })
        compose.onNodeWithTag(TodayTags.rating("mental", 3)).performClick()
        compose.onNodeWithTag(TodayTags.SAVE).performClick()
        compose.onNodeWithText(text(R.string.error_range)).assertIsDisplayed()
        compose.onNodeWithTag(TodayTags.rating("mental", 3)).assertIsSelected()
    }

    @Test
    fun talkBackSemanticsMatchTheDesign() {
        val state = TodayState()
        show(state = state, tags = listOf(SymptomTag("custom", "Headache", "Headache", false, null, 0)))
        compose.onNodeWithContentDescription(text(R.string.a11y_save_disabled)).assertIsDisplayed()
        compose.onNodeWithTag(TodayTags.SAVE).assertIsNotEnabled()
        val low = text(R.string.rating_stress_2)
        compose.onNodeWithContentDescription(text(R.string.a11y_rating_choice, low, 2)).performClick()
        compose.onNodeWithContentDescription(text(R.string.a11y_rating_row, text(R.string.label_stress), low))
            .assertIsDisplayed()
        compose.onNodeWithTag(TodayTags.rating("stress", 2)).assertIsSelected()
        compose.onNodeWithTag(TodayTags.SAVE).assertIsEnabled()
        compose.onNodeWithContentDescription(
            context.resources.getQuantityString(R.plurals.a11y_sleep_hours, 7, 7),
        ).assertIsDisplayed()
        compose.onNodeWithContentDescription(text(R.string.a11y_notes_collapsed)).performClick()
        compose.onNodeWithContentDescription(text(R.string.a11y_notes_expanded)).assertIsDisplayed()
        compose.onNodeWithTag(TodayTags.PAIN).performScrollTo()
        compose.waitForIdle()
        compose.onNodeWithTag(TodayTags.PAIN).performTouchInput {
            click(androidx.compose.ui.geometry.Offset(width * 0.05f, centerY))
        }
        compose.waitForIdle()
        assertEquals(0, state.draft.pain)
        assertTrue(state.draft.notesOpen)
        compose.onNodeWithTag(TodayTags.tag("custom")).assertExists()
    }

    @Test
    fun aSymptomTagTogglesWhenNotesAreTheOnlyTile() {
        val state = TodayState(TodayDraft(notesOpen = true))
        show(
            state = state,
            mask = TILE_NOTES,
            tags = listOf(SymptomTag("custom", "Headache", "Headache", false, null, 0)),
        )
        compose.onNodeWithTag(TodayTags.tag("custom")).performClick()
        assertEquals(listOf("custom"), state.draft.tagIds)
        compose.onNodeWithTag(TodayTags.tag("custom")).assertIsSelected()
    }

    @Test
    fun choicesWrapAtTwiceTheFontSizeAndStayTappable() {
        show(fontScale = 2f, width = 340.dp)
        val first = compose.onNodeWithTag(TodayTags.rating("stress", 1))
        val last = compose.onNodeWithTag(TodayTags.rating("stress", 5))
        first.performScrollTo().assertHeightIsAtLeast(48.dp)
        last.performScrollTo().assertHeightIsAtLeast(48.dp)
        val firstTop = first.fetchSemanticsNode().boundsInRoot.top
        val lastTop = last.fetchSemanticsNode().boundsInRoot.top
        assertTrue(lastTop > firstTop)
        compose.onNodeWithTag(TodayTags.SAVE).assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag(TodayTags.NOTES).assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun theSelectedChoiceUsesOneAccent() {
        var primary = 0
        show(onPrimary = { primary = it })
        val before = pixel(TodayTags.rating("stress", 2))
        compose.onNodeWithTag(TodayTags.rating("stress", 2)).performClick()
        compose.onNodeWithTag(TodayTags.rating("physical", 2)).performClick()
        val stress = pixel(TodayTags.rating("stress", 2))
        val physical = pixel(TodayTags.rating("physical", 2))
        assertTrue(stress != before)
        assertClose(stress, physical)
        assertClose(stress, primary)
        assertClose(physical, primary)
    }

    @Test
    fun glassAndSolidKeepTheSameTodayPositions() {
        val material = mutableStateOf(KompasMaterial.Glass)
        show(materialState = material)
        compose.waitForIdle()
        val glass = positions()
        material.value = KompasMaterial.Solid
        compose.waitForIdle()
        val solid = positions()
        glass.keys.forEach { tag -> assertEquals(tag, glass.getValue(tag), solid.getValue(tag)) }
    }

    @Test
    fun otherSheetSetsACustomDuration() {
        val state = TodayState()
        show(state = state)
        compose.onNodeWithTag(TodayTags.OTHER).performClick()
        compose.onNodeWithTag(TodayTags.hour(7)).performClick()
        compose.onNodeWithTag(TodayTags.minute(30)).performClick()
        compose.onNodeWithTag(TodayTags.OTHER_DONE).performClick()
        assertEquals(450, state.draft.sleepMinutes)
        assertTrue(!state.draft.sleepReused)
        compose.onNodeWithTag(TodayTags.OTHER).assertIsSelected()
    }

    @Test
    fun sameAsLastFillsRatingsAndShowsTheClockTime() {
        val at = Instant.parse("2026-06-01T09:05:07Z")
        val state = TodayState()
        show(
            state = state,
            sameAsLast = LastRatings("last", at, 2, 4, 3),
        )
        compose.onNodeWithTag(TodayTags.SAME_AS_LAST).performClick()
        val expected = formatHourMinute(at, ZoneOffset.UTC, context.resources.configuration.locales[0])
        compose.onNodeWithTag(TodayTags.BANNER).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.today_copied_banner, expected), substring = true)
            .assertIsDisplayed()
        assertEquals(2, state.draft.stress)
        assertTrue(!state.draft.stressTouched)
    }

    @Test
    fun openingNotesScrollsTheExpandedCardIntoViewInSolid() = revealNotes(KompasMaterial.Solid)

    @Test
    fun openingNotesScrollsTheExpandedCardIntoViewInGlass() = revealNotes(KompasMaterial.Glass)

    private fun revealNotes(material: KompasMaterial) {
        show(material = material)
        val before = compose.onNodeWithTag(TodayTags.NOTES).fetchSemanticsNode().boundsInRoot.top
        compose.onNodeWithTag(TodayTags.NOTES).performClick()
        compose.waitForIdle()
        val after = compose.onNodeWithTag(TodayTags.NOTES).fetchSemanticsNode().boundsInRoot.top
        assertTrue("Opening Notes must scroll down", after < before)
        compose.onNodeWithTag(TodayTags.NOTE_INPUT).assertIsDisplayed()
        compose.onNodeWithTag(TodayTags.PAIN).assertIsDisplayed()
        compose.onNodeWithTag(TodayTags.ADD_TAG).assertIsDisplayed()
        val bar = compose.onNodeWithTag(TodayTags.SAVE_BAR).fetchSemanticsNode().boundsInRoot
        val button = compose.onNodeWithTag(TodayTags.SAVE).fetchSemanticsNode().boundsInRoot
        val padding = with(compose.density) { 12.dp.toPx() }
        assertEquals(padding, button.top - bar.top, 1f)
        assertEquals(padding, bar.bottom - button.bottom, 1f)
    }

    @Test
    fun painSliderKeepsRepeatedValuesAndCanBeCleared() {
        val state = TodayState(initial = TodayDraft(notesOpen = true))
        show(state = state, mask = TILE_NOTES)
        compose.onNodeWithTag(TodayTags.SAVE).assertIsNotEnabled()
        compose.onNodeWithTag(TodayTags.PAIN).performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(6f) }
        assertEquals(6, state.draft.pain)
        compose.onNodeWithTag(TodayTags.PAIN)
            .performSemanticsAction(SemanticsActions.SetProgress) { it(6f) }
        assertEquals(6, state.draft.pain)
        compose.onNodeWithTag(TodayTags.SAVE).assertIsEnabled()
        compose.onNodeWithTag(TodayTags.CLEAR_PAIN).performScrollTo().performClick()
        assertEquals(null, state.draft.pain)
        compose.onNodeWithTag(TodayTags.SAVE).assertIsNotEnabled()
    }

    @Test
    fun notesAndSaveStayAboveKeyboardInSolid() = notesAboveKeyboard(KompasMaterial.Solid)

    @Test
    fun notesAndSaveStayAboveKeyboardInGlass() = notesAboveKeyboard(KompasMaterial.Glass)

    private fun notesAboveKeyboard(material: KompasMaterial) {
        compose.activity.runOnUiThread {
            compose.activity.enableEdgeToEdge()
            compose.activity.window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }
        val saved = mutableListOf<TodayDraft>()
        show(
            material = material,
            state = TodayState(initial = TodayDraft(notesOpen = true)),
            onSave = {
                saved += it
                SaveFeedback.Saved
            },
        )
        compose.onNodeWithTag(TodayTags.NOTE_INPUT).performScrollTo().performClick()
        compose.onNodeWithTag(TodayTags.NOTE_INPUT).performTextInput("A note with the keyboard open")
        compose.waitUntil(5_000) {
            ViewCompat.getRootWindowInsets(compose.activity.window.decorView)
                ?.isVisible(WindowInsetsCompat.Type.ime()) == true
        }
        compose.waitForIdle()
        val input = compose.onNodeWithTag(TodayTags.NOTE_INPUT).fetchSemanticsNode().boundsInRoot
        val save = compose.onNodeWithTag(TodayTags.SAVE).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val screen = compose.onNodeWithTag(TodayTags.SCREEN).fetchSemanticsNode().boundsInRoot
        assertTrue("Notes bottom ${input.bottom} must stay above Save ${save.top}", input.bottom <= save.top)
        val gap = with(compose.density) { 12.dp.toPx() }
        assertTrue("Save needs a gap above the keyboard", save.bottom <= screen.bottom - gap + 1f)
        compose.onNodeWithTag(TodayTags.SAVE).performClick()
        compose.waitForIdle()
        assertEquals("A note with the keyboard open", saved.single().note)
    }

    @Test
    fun hiddenTilesAreNotDrawn() {
        show(mask = TILE_NOTES)
        compose.onNodeWithTag(TodayTags.rating("stress", 1)).assertDoesNotExist()
        compose.onNodeWithText(text(R.string.today_how_do_you_feel)).assertDoesNotExist()
        compose.onNodeWithTag(TodayTags.SLEEP).assertDoesNotExist()
        compose.onNodeWithTag(TodayTags.NOTES).assertIsDisplayed()
    }

    @Test
    fun sleepCollapsesAfterFourteenAndAfterItIsSaved() {
        show(now = LocalTime.of(15, 0))
        compose.onNodeWithTag(TodayTags.ADD_SLEEP).assertIsDisplayed()
        compose.onNodeWithTag(TodayTags.preset(420)).assertDoesNotExist()
    }

    @Test
    fun aSavedSleepBecomesASummary() {
        show(savedSleep = 450, now = LocalTime.of(10, 0))
        compose.onNodeWithTag(TodayTags.EDIT_SLEEP).assertIsDisplayed()
        compose.onNodeWithTag(TodayTags.EDIT_SLEEP).assertTextContains(
            context.getString(R.string.sleep_duration_hm, 7, 30),
            substring = true,
        )
    }

    @Test
    fun theDraftSurvivesStateRestoration() {
        val tester = StateRestorationTester(compose)
        tester.setContent {
            KompasTheme(theme = ThemePref.LIGHT, material = KompasMaterial.Solid) {
                TodayScreen(
                    state = rememberTodayState(),
                    mask = ALL_TILES,
                    presets = presets,
                    yesterdayMinutes = null,
                    savedSleepMinutes = null,
                    savedSleepReused = false,
                    now = LocalTime.of(10, 0),
                    zone = ZoneOffset.UTC,
                    sameAsLast = null,
                    tags = emptyList(),
                    onSave = { SaveFeedback.Saved },
                    onUndo = { false },
                    onCreateTag = { null },
                )
            }
        }
        compose.onNodeWithTag(TodayTags.rating("physical", 4)).performClick()
        compose.onNodeWithTag(TodayTags.rating("physical", 4)).assertIsSelected()
        tester.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag(TodayTags.rating("physical", 4)).assertIsSelected()
    }

    @Test
    fun theDateMovesAfterMidnight() {
        compose.mainClock.autoAdvance = false
        val zone = ZoneOffset.UTC
        val clock = ElapsedClock(Instant.parse("2026-12-01T23:59:59Z"), zone) { compose.mainClock.currentTime }
        compose.setContent {
            val now = rememberZonedNow(clock, zone)
            Text(now.toLocalDate().toString(), modifier = Modifier.testTag("zoned-date"))
        }
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithTag("zoned-date").assertTextEquals("2026-12-01")
        compose.mainClock.advanceTimeBy(1_500)
        compose.onNodeWithTag("zoned-date").assertTextEquals("2026-12-02")
    }

    private fun show(
        state: TodayState = TodayState(),
        material: KompasMaterial = KompasMaterial.Solid,
        materialState: androidx.compose.runtime.MutableState<KompasMaterial>? = null,
        fontScale: Float = 1f,
        width: androidx.compose.ui.unit.Dp? = null,
        mask: Int = ALL_TILES,
        yesterday: Int? = null,
        savedSleep: Int? = null,
        now: LocalTime = LocalTime.of(10, 0),
        sameAsLast: LastRatings? = null,
        tags: List<SymptomTag> = emptyList(),
        onSave: suspend (TodayDraft) -> SaveFeedback = { SaveFeedback.Saved },
        onUndo: suspend () -> Boolean = { true },
        onPrimary: (Int) -> Unit = {},
    ) {
        val chosen = materialState ?: mutableStateOf(material)
        compose.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale = fontScale)) {
                KompasTheme(theme = ThemePref.LIGHT, material = chosen.value) {
                    onPrimary(MaterialTheme.colorScheme.primary.toArgb())
                    CompositionLocalProvider(
                        LocalShellChrome provides ShellChrome(0.dp, 0.dp, contentUnderBars = chosen.value == KompasMaterial.Glass),
                    ) {
                        val frame = if (width == null) Modifier.fillMaxWidth() else Modifier.width(width)
                        Box(frame.fillMaxHeight()) {
                            TodayScreen(
                                state = state,
                                mask = mask,
                                presets = presets,
                                yesterdayMinutes = yesterday,
                                savedSleepMinutes = savedSleep,
                                savedSleepReused = false,
                                now = now,
                                zone = ZoneOffset.UTC,
                                sameAsLast = sameAsLast,
                                tags = tags,
                                onSave = onSave,
                                onUndo = onUndo,
                                onCreateTag = { null },
                            )
                        }
                    }
                }
            }
        }
    }

    private fun positions(): Map<String, androidx.compose.ui.geometry.Rect> {
        val tags = listOf(TodayTags.SLEEP, TodayTags.rating("stress", 1), TodayTags.NOTES, TodayTags.SAVE)
        return tags.associateWith { compose.onNodeWithTag(it).fetchSemanticsNode().boundsInRoot }
    }

    private fun pixel(tag: String): Int {
        val bitmap = compose.onNodeWithTag(tag).captureToImage().asAndroidBitmap()
        return bitmap.getPixel(bitmap.width / 2, (bitmap.height / 8).coerceAtLeast(1))
    }

    private fun assertClose(actual: Int, expected: Int) {
        listOf(16, 8, 0).forEach { shift ->
            val delta = abs(((actual shr shift) and 0xFF) - ((expected shr shift) and 0xFF))
            assertTrue("channel $shift was $delta", delta <= 24)
        }
    }

    private fun settle(millis: Long = 50) {
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeBy(millis)
        compose.waitForIdle()
    }

    private fun text(id: Int): String = context.getString(id)

    private fun text(id: Int, vararg args: Any): String = context.getString(id, *args)
}

private class ElapsedClock(
    private val start: Instant,
    private val zone: ZoneId,
    private val elapsed: () -> Long,
) : java.time.Clock() {
    override fun instant(): Instant = start.plusMillis(elapsed())
    override fun getZone(): ZoneId = zone
    override fun withZone(zone: ZoneId): java.time.Clock = this
}
