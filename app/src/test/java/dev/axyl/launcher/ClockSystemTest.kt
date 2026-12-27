package dev.axyl.launcher

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import dev.axyl.launcher.clock.ClockTimeState
import dev.axyl.launcher.clock.ClockWordFormatter
import dev.axyl.launcher.data.ClockAlignment
import dev.axyl.launcher.data.ClockHourFormat
import dev.axyl.launcher.data.ClockPreferenceRules
import dev.axyl.launcher.data.ClockPreferences
import dev.axyl.launcher.data.ClockStyleIds
import dev.axyl.launcher.ui.Anton
import dev.axyl.launcher.ui.EdgeInsetsDp
import dev.axyl.launcher.ui.HomeMetrics
import dev.axyl.launcher.ui.Nunito
import dev.axyl.launcher.ui.PlayfairDisplay
import dev.axyl.launcher.ui.PromptMono
import dev.axyl.launcher.data.TemperatureUnit
import dev.axyl.launcher.ui.clock.ClockStyleRegistry
import dev.axyl.launcher.ui.clock.ClockTelemetry
import dev.axyl.launcher.ui.clock.ClockTokenInput
import dev.axyl.launcher.ui.clock.ClockViewport
import dev.axyl.launcher.ui.clock.LegacyClockStyle
import dev.axyl.launcher.ui.clock.TerminalClockStyle
import dev.axyl.launcher.ui.clock.clockContentColumnLeftDp
import dev.axyl.launcher.ui.clock.clockContentColumnWidthDp
import dev.axyl.launcher.ui.clock.clockSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import kotlin.math.abs

class ClockSystemTest {
    private val utc = ZoneId.of("UTC")

    private fun time(
        iso: String,
        is24Hour: Boolean = false,
        zone: ZoneId = utc,
        locale: Locale = Locale.US,
    ) = ClockTimeState(
        nowMillis = Instant.parse(iso).toEpochMilli(),
        zone = zone,
        locale = locale,
        is24Hour = is24Hour,
    )

    private fun input(
        preferences: ClockPreferences = ClockPreferences(),
        viewport: ClockViewport = ClockViewport.preview(),
        font: FontFamily = Nunito,
    ) = ClockTokenInput(
        preferences = preferences,
        viewport = viewport,
        launcherFont = font,
        accent = Color(0xFFFAB283),
        is24Hour = preferences.hourFormat == ClockHourFormat.Hour24,
    )

    // ---------------------------------------------------------------- shared time state

    @Test
    fun `time state formats 24 hour without suffix and respects midnight`() {
        val t = time("2026-12-27T00:05:00Z", is24Hour = true)
        assertEquals("00:05", t.timeText)
        assertEquals("00", t.paddedHour)
        assertEquals("05", t.paddedMinute)
        assertEquals(0, t.displayHour)
        assertEquals(5, t.minuteOfDay)
        assertEquals("Sun, Dec 27", t.dateText)
        assertEquals("2026-12-27", t.isoDate)
    }

    @Test
    fun `time state formats 12 hour with padded poster hour and noon midnight rules`() {
        val midnight = time("2026-12-27T00:05:00Z")
        assertEquals("12:05", midnight.timeText)
        assertEquals("12", midnight.paddedHour)
        assertEquals(0, midnight.displayHour)

        val eye = time("2026-12-27T07:07:00Z")
        assertEquals("7:07", eye.timeText)
        assertEquals("07", eye.paddedHour)

        val noon = time("2026-12-27T12:00:00Z")
        assertEquals("12:00", noon.timeText)
        assertEquals("12", noon.paddedHour)

        val evening = time("2026-12-27T19:09:00Z")
        assertEquals("7:09", evening.timeText)
        assertEquals("07", evening.paddedHour)
    }

    @Test
    fun `time state follows supplied timezone and locale`() {
        val instant = Instant.parse("2026-12-26T20:00:00Z")
        val india = time(instant.toString(), is24Hour = true, zone = ZoneId.of("Asia/Kolkata"))
        assertEquals("01:30", india.timeText)
        assertEquals("Sun, Dec 27", india.dateText)
        assertEquals("2026-12-27", india.isoDate)

        val french = time(instant.toString(), is24Hour = true, zone = utc, locale = Locale.FRANCE)
        assertTrue(french.dateText.isNotBlank())
        assertTrue(french.dateText.contains("26"))
    }

    @Test
    fun `word clock formats hour minute and special cases`() {
        fun words(iso: String, is24: Boolean = false) =
            ClockWordFormatter.words(time(iso, is24Hour = is24))

        assertEquals("seven", words("2026-12-27T07:00:00Z").hour)
        assertEquals("o'clock", words("2026-12-27T07:00:00Z").minute)
        assertEquals("twelve", words("2026-12-27T00:00:00Z").hour)
        assertEquals("oh five", words("2026-12-27T00:05:00Z").minute)
        assertEquals("one", words("2026-12-27T13:45:00Z").hour)
        assertEquals("forty five", words("2026-12-27T13:45:00Z").minute)
        assertEquals("nineteen", words("2026-12-27T19:21:00Z", is24 = true).hour)
        assertEquals("twenty one", words("2026-12-27T19:21:00Z", is24 = true).minute)
        assertEquals("twenty three", words("2026-12-27T23:59:00Z", is24 = true).hour)
        assertEquals("fifty nine", words("2026-12-27T23:59:00Z", is24 = true).minute)
        assertEquals("ten", words("2026-12-27T10:10:00Z").minute)
    }

    // ---------------------------------------------------------------- preference rules

    @Test
    fun `preference rules alias classic parse alignment and clamp size steps`() {
        assertEquals(ClockStyleIds.TERMINAL, ClockPreferenceRules.styleIdOrNull("classic"))
        assertEquals(ClockStyleIds.EDITORIAL, ClockPreferenceRules.styleIdOrNull("  editorial "))
        assertNull(ClockPreferenceRules.styleIdOrNull("   "))
        assertNull(ClockPreferenceRules.styleIdOrNull(null))

        assertEquals(ClockAlignment.Start, ClockPreferenceRules.alignmentOrNull("left"))
        assertEquals(ClockAlignment.Center, ClockPreferenceRules.alignmentOrNull("center"))
        assertNull(ClockPreferenceRules.alignmentOrNull("right"))

        assertEquals(Tuning.ClockSizeMinScale, ClockPreferenceRules.clampSizeScale(0.1f), 0f)
        assertEquals(Tuning.ClockSizeMaxScale, ClockPreferenceRules.clampSizeScale(9f), 0f)
        assertEquals(0.9f, ClockPreferenceRules.clampSizeScale(0.92f), 0f)
        assertEquals(0.8f, ClockPreferenceRules.clampSizeScale(0.82f), 0f)
        assertEquals(1.25f, ClockPreferenceRules.clampSizeScale(1.24f), 0f)
        assertEquals(1f, ClockPreferenceRules.clampSizeScale(Float.NaN), 0f)
        assertEquals(1f, ClockPreferenceRules.clampSizeScale(Float.POSITIVE_INFINITY), 0f)
    }

    @Test
    fun `sanitize repairs style and size without touching other clock options`() {
        val broken = ClockPreferences(
            styleId = "  unknown ",
            hourFormat = ClockHourFormat.Hour24,
            showDate = false,
            sizeScale = 12f,
            alignment = ClockAlignment.Center,
        )
        val fixed = ClockPreferenceRules.sanitize(broken)
        assertEquals(ClockStyleIds.TERMINAL, fixed.styleId)
        assertEquals(ClockHourFormat.Hour24, fixed.hourFormat)
        assertFalse(fixed.showDate)
        assertEquals(Tuning.ClockSizeMaxScale, fixed.sizeScale, 0f)
        assertEquals(ClockAlignment.Center, fixed.alignment)

        val blank = ClockPreferenceRules.sanitize(ClockPreferences(styleId = ""))
        assertEquals(ClockStyleIds.TERMINAL, blank.styleId)
        assertEquals(ClockStyleIds.TERMINAL, ClockPreferenceRules.sanitize(ClockPreferences(styleId = "classic")).styleId)
    }

    // ---------------------------------------------------------------- registry contract

    @Test
    fun `registry lists visible styles in the specified order and hides legacy weights`() {
        val ids = ClockStyleRegistry.visible.map { it.id }
        assertEquals(
            listOf(
                "terminal", "stacked", "thin", "editorial", "word", "prompt", "analog", "kaiju",
                "orbital", "split", "readout",
            ),
            ids,
        )
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(ClockStyleRegistry.visible.all { it.showInPicker })
        assertTrue(ClockStyleRegistry.visible.all { it.displayName.isNotBlank() && it.subtitle.isNotBlank() })

        assertEquals(
            listOf(ClockStyleIds.BOLD, ClockStyleIds.LIGHT, ClockStyleIds.WIDE),
            ClockStyleRegistry.legacy.map { it.id },
        )
        assertTrue(ClockStyleRegistry.legacy.all { !it.showInPicker })
        assertTrue(ClockStyleRegistry.legacy.all { it is LegacyClockStyle })
    }

    @Test
    fun `registry resolves classic and legacy ids while unknown ids fall back to terminal`() {
        assertSame(TerminalClockStyle, ClockStyleRegistry.resolve(ClockStyleIds.TERMINAL))
        assertSame(TerminalClockStyle, ClockStyleRegistry.resolve(ClockStyleIds.CLASSIC))
        assertSame(LegacyClockStyle.Bold, ClockStyleRegistry.resolve(ClockStyleIds.BOLD))
        assertSame(LegacyClockStyle.Light, ClockStyleRegistry.resolve(ClockStyleIds.LIGHT))
        assertSame(LegacyClockStyle.Wide, ClockStyleRegistry.resolve(ClockStyleIds.WIDE))
        assertSame(TerminalClockStyle, ClockStyleRegistry.resolve("does-not-exist"))
        assertSame(TerminalClockStyle, ClockStyleRegistry.resolve(""))
        assertEquals(0, ClockStyleRegistry.indexOfVisible("classic"))
        assertEquals(4, ClockStyleRegistry.indexOfVisible(ClockStyleIds.WORD))
        assertEquals(7, ClockStyleRegistry.indexOfVisible(ClockStyleIds.KAIJU))
        assertEquals(0, ClockStyleRegistry.indexOfVisible("missing"))
    }

    @Test
    fun `telemetry aware styles carry live readings without fabricating missing values`() {
        val readings = ClockTelemetry(
            batteryPercent = 64,
            temperatureC = 18.5,
            dewPointC = 9.0,
            temperatureUnit = TemperatureUnit.Celsius,
            sunriseMillis = 1_000L,
            sunsetMillis = 2_000L,
            nextAlarmMillis = 3_000L,
            loadAverage = 0.42f,
            memoryUsedPercent = 37,
            networkOnline = true,
        )
        val withReadings = ClockTokenInput(
            preferences = ClockPreferences(styleId = ClockStyleIds.READOUT),
            viewport = ClockViewport.preview(),
            launcherFont = Nunito,
            accent = Color(0xFFFAB283),
            is24Hour = true,
            telemetry = readings,
        )
        listOf(ClockStyleIds.ORBITAL, ClockStyleIds.SPLIT, ClockStyleIds.READOUT).forEach { id ->
            val tokens = ClockStyleRegistry.resolve(id).tokens(
                withReadings.copy(preferences = ClockPreferences(styleId = id)),
            )
            assertEquals(id, readings, tokens.telemetry)
        }
        val unknown = ClockTelemetry()
        val emptyInput = withReadings.copy(telemetry = unknown)
        assertEquals(unknown, ClockStyleRegistry.resolve(ClockStyleIds.ORBITAL).tokens(emptyInput).telemetry)
        assertNull(unknown.batteryPercent)
        assertNull(unknown.loadAverage)
        assertNull(unknown.memoryUsedPercent)
    }

    @Test
    fun `home portrait optical column leaves room for the widened search capsule`() {
        val home = ClockViewport(
            widthDp = 352f,
            heightDp = 235f,
            slotLeftDp = 16f,
            slotTopDp = 44f,
            windowWidthDp = 384f,
            windowHeightDp = 832f,
            landscape = false,
            mirrored = false,
        )
        val width = clockContentColumnWidthDp(home)
        val capsuleLeft = Tuning.DesignWidthDp -
            Tuning.SearchButtonMarginDp -
            Tuning.ClockSearchClearanceWidthDp
        assertTrue(Tuning.ClockLeftDp + width <= capsuleLeft - 7.9f)
        assertEquals(187.4f, width, 0.01f)
        // Center-aligned portrait styles share the safe column so a centered dial clears the capsule.
        val centeredLeft = clockContentColumnLeftDp(
            viewport = home,
            alignment = ClockAlignment.Center,
            mirrored = false,
            columnWidthDp = width,
        )
        assertEquals(Tuning.ClockLeftDp - home.slotLeftDp, centeredLeft, 0.001f)
        assertEquals(Tuning.ClockLeftDp + width / 2f + 75f, 209.3f, 0.01f)
        assertTrue(Tuning.ClockLeftDp + width / 2f + 75f <= capsuleLeft - 26.6f)
        // When the glance cluster is visible the column narrows so the dial still fits at 100%.
        val companionWidth = clockContentColumnWidthDp(home, Tuning.ClockColumnCapWithGlanceDp)
        assertEquals(150f, companionWidth, 0.001f)
        assertTrue(150f >= 150f)
        assertEquals(
            Tuning.ClockLeftDp - home.slotLeftDp,
            clockContentColumnLeftDp(home, ClockAlignment.Center, false, companionWidth),
            0.001f,
        )
        // Mirrored portrait centers inside the right-hand safe column.
        val mirroredLeft = clockContentColumnLeftDp(
            viewport = home.copy(mirrored = true),
            alignment = ClockAlignment.Center,
            mirrored = true,
            columnWidthDp = width,
        )
        assertEquals(home.windowWidthDp - Tuning.ClockLeftDp - width - home.slotLeftDp, mirroredLeft, 0.001f)
        // Picker previews and landscape panes keep the full optical cap.
        assertEquals(220f, clockContentColumnWidthDp(ClockViewport.preview()), 0.001f)
        val landscape = home.copy(landscape = true, widthDp = 378f, windowWidthDp = 832f, windowHeightDp = 384f)
        assertEquals(220f, clockContentColumnWidthDp(landscape), 0.001f)
        assertEquals(
            378f / 2f - 220f / 2f,
            clockContentColumnLeftDp(landscape, ClockAlignment.Center, false, 220f),
            0.001f,
        )
    }

    // ---------------------------------------------------------------- per-style tokens

    @Test
    fun `every visible style honors date visibility alignment mirroring and size scale`() {
        val wide = ClockViewport.preview(mirrored = true)
        ClockStyleRegistry.visible.forEach { style ->
            val withDate = style.tokens(input(ClockPreferences(styleId = style.id, showDate = true)))
            assertNotNull("${style.id} should supply date tokens", withDate.date)
            val noDate = style.tokens(input(ClockPreferences(styleId = style.id, showDate = false)))
            assertNull("${style.id} should hide date", noDate.date)

            val center = style.tokens(
                input(ClockPreferences(styleId = style.id, alignment = ClockAlignment.Center)),
            )
            assertEquals(ClockAlignment.Center, center.alignment)
            assertFalse(center.mirrored)

            val mirrored = style.tokens(
                input(ClockPreferences(styleId = style.id, alignment = ClockAlignment.Start), wide),
            )
            assertTrue(mirrored.mirrored)

            val base = style.tokens(input(ClockPreferences(styleId = style.id, sizeScale = 1f)))
            val large = style.tokens(input(ClockPreferences(styleId = style.id, sizeScale = 1.25f)))
            assertEquals(1.25f, large.fontSizeSp / base.fontSizeSp, 0.0005f)
            if (base.date != null && large.date != null) {
                assertEquals(1.25f, large.date.fontSizeSp / base.date.fontSizeSp, 0.0005f)
            }
            assertEquals(1.25f, large.sizeScale / base.sizeScale, 0.0005f)
        }
    }

    @Test
    fun `token contract keeps tabular figures subtle scrims and deterministic values`() {
        ClockStyleRegistry.visible.forEach { style ->
            val prefs = ClockPreferences(styleId = style.id, showDate = true)
            val tokens = style.tokens(input(prefs))
            val again = style.tokens(input(prefs))
            assertEquals("${style.id} must be deterministic", tokens, again)
            assertTrue("${style.id} needs tabular figures", tokens.fontFeatureSettings.contains("tnum"))
            assertTrue("${style.id} alpha", tokens.alpha in 0f..1f)
            assertTrue("${style.id} line height", tokens.lineHeightSp > 0f)
            assertTrue("${style.id} spacing", tokens.spacingDp >= 0f)
            if (tokens.scrim == null) {
                assertEquals("${style.id} only Terminal skips the scrim", ClockStyleIds.TERMINAL, style.id)
            } else {
                assertTrue("${style.id} scrim must stay subtle", tokens.scrim.alpha <= 0.3f)
            }
        }
    }

    @Test
    fun `styles use the intended bundled or platform fonts`() {
        assertEquals(PlayfairDisplay, style("editorial").tokens(input()).fontFamily)
        assertEquals(Anton, style("kaiju").tokens(input()).fontFamily)
        assertEquals(PromptMono, style("prompt").tokens(input()).fontFamily)
        assertEquals(Nunito, style("stacked").tokens(input()).fontFamily)
        assertEquals(Nunito, style("thin").tokens(input()).fontFamily)
        assertEquals(Nunito, style("word").tokens(input()).fontFamily)
        assertEquals(Nunito, style("analog").tokens(input()).fontFamily)
        assertEquals(Nunito, style("orbital").tokens(input()).fontFamily)
        assertEquals(PromptMono, style("split").tokens(input()).fontFamily)
        assertEquals(PromptMono, style("readout").tokens(input()).fontFamily)
        // Terminal follows the launcher font choice, including Mono.
        assertEquals(PromptMono, TerminalClockStyle.tokens(input(font = PromptMono)).fontFamily)
        assertNull(TerminalClockStyle.tokens(input()).scrim)
        assertFalse(TerminalClockStyle.tokens(input()).cursorAnimates)
    }

    @Test
    fun `only prompt requests a cursor animation and previews stay on the synthetic slot`() {
        val animated = ClockStyleRegistry.visible.filter { it.tokens(input()).cursorAnimates }
        assertEquals(listOf(ClockStyleIds.PROMPT), animated.map { it.id })

        val preview = ClockViewport.preview(mirrored = true)
        assertTrue(preview.isPreview)
        assertTrue(preview.mirrored)
        assertEquals(ClockViewport.PREVIEW_WIDTH_DP, preview.widthDp, 0f)
        assertEquals(ClockViewport.PREVIEW_HEIGHT_DP, preview.heightDp, 0f)
        assertEquals(ClockViewport.PREVIEW_SLOT_TOP_DP, preview.slotTopDp, 0f)
        assertEquals(286f, preview.widthDp, 0f)
        assertEquals(237f, preview.heightDp, 0f)
    }

    @Test
    fun `hidden legacy weights remain renderable through terminal geometry`() {
        listOf(LegacyClockStyle.Bold, LegacyClockStyle.Light, LegacyClockStyle.Wide).forEach { style ->
            val tokens = style.tokens(input(ClockPreferences(style.id, showDate = false)))
            assertFalse(style.showInPicker)
            assertNull(tokens.date)
            assertEquals(false, tokens.cursorAnimates)
            assertTrue(tokens.fontWeight.weight >= 300)
            assertTrue(tokens.scrim == null)
            assertTrue(tokens.fontSizeSp > 0f)
            assertTrue(abs(tokens.lineHeightSp - tokens.fontSizeSp * 1.2f) < 0.01f)
            assertNotNull(ClockStyleRegistry.resolve(style.id))
        }
    }

    // ---------------------------------------------------------------- fixed slot geometry

    @Test
    fun `fixed portrait slot respects asymmetric insets and ends above favorites`() {
        val slot = clockSlot(
            HomeMetrics(
                scale = 1f,
                widthDp = 384f,
                heightDp = 832f,
                insets = EdgeInsetsDp(left = 8f, top = 20f, right = 12f),
            ),
        )
        assertEquals(24f, slot.leftDp, 0.001f)
        assertEquals(384f - 12f - 16f, slot.leftDp + slot.widthDp, 0.001f)
        assertEquals(Tuning.FavoritesTopDp - Tuning.ClockSlotBottomGapDp, slot.topDp + slot.heightDp, 0.001f)
        assertEquals(Tuning.ClockSlotMinTopDp, slot.topDp, 0.001f)
        assertTrue(slot.heightDp > 0f)
        assertEquals(384f, slot.windowWidthDp, 0.001f)
        assertFalse(slot.landscape)
        assertEquals(slot.leftDp, slot.viewport.slotLeftDp, 0f)
        assertEquals(slot.topDp, slot.viewport.slotTopDp, 0f)
        assertEquals(slot.widthDp, slot.viewport.widthDp, 0f)
        assertEquals(slot.heightDp, slot.viewport.heightDp, 0f)
    }

    @Test
    fun `tall status bar pushes the slot down without moving favorites or the bottom edge`() {
        val metrics = HomeMetrics(
            scale = 1f,
            widthDp = 384f,
            heightDp = 832f,
            insets = EdgeInsetsDp(top = 48f),
        )
        val slot = clockSlot(metrics)
        assertEquals(54f, slot.topDp, 0.001f)
        assertEquals(Tuning.FavoritesTopDp - Tuning.ClockSlotBottomGapDp, slot.topDp + slot.heightDp, 0.001f)
        assertFalse(metrics.landscape)
    }

    @Test
    fun `slot width stays symmetric across phone sizes and non-terminal column clears search`() {
        listOf(384f to 832f, 320f to 640f).forEach { (w, h) ->
            val scale = Tuning.layoutScale(w, h)
            val designW = w / scale
            val slot = clockSlot(HomeMetrics(scale = scale, widthDp = w, heightDp = h))
            assertEquals(16f, slot.leftDp, 0.001f)
            assertEquals(designW - 16f, slot.leftDp + slot.widthDp, 0.001f)
            assertEquals(designW / 2f, slot.leftDp + slot.widthDp / 2f, 0.001f)
        }
        // Optical column anchored left or centered never reaches the search button at x~304.
        assertTrue(Tuning.ClockLeftDp + Tuning.ClockContentMaxWidthDp < 304f)
        assertTrue((Tuning.DesignWidthDp - Tuning.ClockContentMaxWidthDp) / 2f + Tuning.ClockContentMaxWidthDp < 304f)
        assertTrue(Tuning.DesignWidthDp - Tuning.ClockLeftDp - Tuning.ClockContentMaxWidthDp > 0f)
    }

    @Test
    fun `landscape slot stays inside the primary pane and uses landscape heights`() {
        val metrics = HomeMetrics(
            scale = 1f,
            widthDp = 832f,
            heightDp = 384f,
            landscape = true,
            insets = EdgeInsetsDp(left = 6f, right = 6f),
        )
        val pane = metrics.landscapeGeometry.primaryPane
        val slot = clockSlot(metrics)
        assertTrue(slot.landscape)
        assertEquals(pane.left / metrics.scale, slot.leftDp, 0.001f)
        assertEquals(pane.width / metrics.scale, slot.widthDp, 0.001f)
        assertEquals(pane.top / metrics.scale, slot.topDp, 0.001f)
        assertEquals(
            Tuning.LandscapeFavoritesTopDp - Tuning.ClockSlotBottomGapDp,
            slot.heightDp,
            0.001f,
        )
    }

    private fun style(id: String) = ClockStyleRegistry.resolve(id)

}
