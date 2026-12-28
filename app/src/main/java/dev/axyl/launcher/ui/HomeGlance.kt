package dev.axyl.launcher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.axyl.launcher.R
import dev.axyl.launcher.Tuning
import dev.axyl.launcher.calendar.CalendarEvent
import dev.axyl.launcher.calendar.CalendarMath
import dev.axyl.launcher.data.LauncherSettings
import dev.axyl.launcher.media.MediaUiState
import dev.axyl.launcher.ui.clock.LocalClockRuntime
import dev.axyl.launcher.weather.WeatherKind
import dev.axyl.launcher.weather.WeatherMath
import dev.axyl.launcher.weather.WeatherUiState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Top-right (mirrored: top-left) glance cluster: weather, next calendar events and battery. */
@Composable
fun BoxScope.HomeGlance(
    metrics: HomeMetrics,
    settings: LauncherSettings,
    weatherState: WeatherUiState,
    calendarEvents: List<CalendarEvent>,
    batteryPercent: Int?,
    onOpenToday: (() -> Unit)? = null,
    portraitColumnWidthDp: Float = Tuning.GlanceColumnWidthDp,
) {
    val clockRuntime = LocalClockRuntime.current
    val clockTime by clockRuntime.timeSource.state.collectAsStateWithLifecycle()
    val clockPreferences by clockRuntime.preferences.collectAsStateWithLifecycle()
    val nowMillis = clockTime.nowMillis
    val system24Hour = clockTime.is24Hour
    val showWeather = settings.weatherEnabled
    val showBattery = settings.batteryPercentageEnabled && batteryPercent != null
    val showEvents = settings.calendarShowEvents && calendarEvents.isNotEmpty()
    if (!showWeather && !showBattery && !showEvents) return

    val shadow = rememberAxylShadow()
    val batteryStyle = remember(metrics, shadow) {
        axylTextStyle(metrics, Tuning.GlanceBatteryFontSizeSp, FontWeight.SemiBold, shadow)
            .copy(lineHeight = metrics.sp(Tuning.GlanceBatteryFontSizeSp * 1.2f))
    }
    val descStyle = remember(metrics, shadow) {
        axylTextStyle(metrics, Tuning.GlanceDescFontSizeSp, FontWeight.Medium, shadow)
            .copy(
                color = Tuning.TextPrimary.copy(alpha = 0.92f),
                lineHeight = metrics.sp(Tuning.GlanceDescLineHeightSp),
            )
    }
    val eventStyle = remember(metrics, shadow) {
        axylTextStyle(metrics, Tuning.GlanceEventFontSizeSp, FontWeight.Medium, shadow)
            .copy(lineHeight = metrics.sp(Tuning.GlanceEventLineHeightSp))
    }
    val accent = Color(settings.accentColorArgb)
    val fontScale = LocalDensity.current.fontScale
    val snapshot = weatherState.snapshot
    val horizontal = if (metrics.mirrored) Alignment.Start else Alignment.End
    val glanceInteraction = remember { MutableInteractionSource() }
    val canOpenToday = onOpenToday != null && (showWeather || showEvents)
    val geometry = metrics.landscapeGeometry
    val glanceBounds = if (metrics.landscape) LandscapeLayout.glanceBounds(geometry) else null
    val glanceModifier = if (glanceBounds != null) {
        Modifier
            .align(Alignment.TopStart)
            .offset(x = metrics.dp(glanceBounds.left), y = metrics.dp(glanceBounds.top))
            .width(metrics.dp(glanceBounds.width))
            .heightIn(min = metrics.dp(Tuning.LandscapeMinTouchDp))
    } else {
        Modifier
            .align(if (metrics.mirrored) Alignment.TopStart else Alignment.TopEnd)
            .padding(
                start = if (metrics.mirrored) metrics.dp(Tuning.GlanceEndMarginDp) else 0.dp,
                end = if (metrics.mirrored) 0.dp else metrics.dp(Tuning.GlanceEndMarginDp),
            )
            .padding(top = metrics.dp(Tuning.GlanceTopDp))
            .width(metrics.dp(portraitColumnWidthDp))
            .heightIn(min = metrics.dp(metrics.touchSizeDp(Tuning.MinTouchDp)))
    }.then(
        if (canOpenToday) {
            Modifier.clickable(
                interactionSource = glanceInteraction,
                indication = null,
                role = Role.Button,
                onClickLabel = axylString(R.string.open_today),
                onClick = { onOpenToday() },
            )
        } else {
            Modifier
        },
    )

    Column(
        modifier = glanceModifier,
        horizontalAlignment = horizontal,
    ) {
        if (showWeather || showBattery) {
            val stackBattery = showWeather && showBattery &&
                !metrics.landscape &&
                HomeCompanionLayout.stackBatteryUnderWeather(portraitColumnWidthDp, fontScale)
            if (stackBattery) {
                Column(horizontalAlignment = horizontal) {
                    RadarWeatherPill(snapshot, weatherState, settings, metrics)
                    Spacer(Modifier.height(metrics.dp(Tuning.GlanceStackGapDp)))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        BatteryBadge(batteryPercent, metrics, batteryStyle)
                    }
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(metrics.dp(Tuning.GlanceItemGapDp)),
                ) {
                    if (metrics.mirrored) {
                        if (showBattery) BatteryBadge(batteryPercent, metrics, batteryStyle)
                        if (showWeather) RadarWeatherPill(snapshot, weatherState, settings, metrics)
                    } else {
                        if (showWeather) RadarWeatherPill(snapshot, weatherState, settings, metrics)
                        if (showBattery) BatteryBadge(batteryPercent, metrics, batteryStyle)
                    }
                }
            }
        }
        if (showWeather) {
            Spacer(Modifier.height(metrics.dp(Tuning.GlanceDescGapDp)))
            val description = when {
                snapshot != null -> weatherDescription(snapshot.weatherCode)
                weatherState.loading -> axylString(R.string.weather_updating_short)
                else -> when (weatherState.error) {
                    "Location unavailable" -> axylString(R.string.no_location)
                    "Location permission needed" -> axylString(R.string.location_off)
                    "Weather unavailable" -> axylString(R.string.offline)
                    else -> weatherState.error?.takeIf { it.isNotBlank() } ?: axylString(R.string.unavailable)
                }
            }
            Text(
                text = description,
                style = descStyle,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                textAlign = if (metrics.mirrored) TextAlign.Start else TextAlign.End,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (showEvents) {
            Spacer(Modifier.height(metrics.dp(Tuning.GlanceEventsGapDp)))
            val shown = calendarEvents.take(Tuning.GlanceEventLimit)
            val allDayLabel = axylString(R.string.all_day)
            val tomorrowLabel = axylString(R.string.tomorrow)
            shown.forEachIndexed { index, event ->
                if (index > 0) Spacer(Modifier.height(metrics.dp(Tuning.GlanceEventRowGapDp)))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = if (metrics.mirrored) Arrangement.Start else Arrangement.End,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (metrics.mirrored) {
                        Text(
                            text = CalendarMath.line(
                                event = event,
                                hourFormat = clockPreferences.hourFormat,
                                system24Hour = system24Hour,
                                nowMillis = nowMillis,
                                allDayLabel = allDayLabel,
                                tomorrowLabel = tomorrowLabel,
                            ),
                            style = eventStyle,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Start,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Spacer(Modifier.width(metrics.dp(Tuning.GlanceEventDotGapDp)))
                        EventDot(metrics, accent)
                    } else {
                        EventDot(metrics, accent)
                        Spacer(Modifier.width(metrics.dp(Tuning.GlanceEventDotGapDp)))
                        Text(
                            text = CalendarMath.line(
                                event = event,
                                hourFormat = clockPreferences.hourFormat,
                                system24Hour = system24Hour,
                                nowMillis = nowMillis,
                                allDayLabel = allDayLabel,
                                tomorrowLabel = tomorrowLabel,
                            ),
                            style = eventStyle,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.End,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EventDot(metrics: HomeMetrics, accent: Color) {
    Box(
        modifier = Modifier
            .size(metrics.dp(Tuning.GlanceEventDotDp))
            .clip(CircleShape)
            .background(accent),
    )
}

@Composable
private fun RadarWeatherPill(
    snapshot: dev.axyl.launcher.weather.WeatherSnapshot?,
    state: WeatherUiState,
    settings: LauncherSettings,
    metrics: HomeMetrics,
) {
    val shadow = rememberAxylShadow()
    val tempStyle = remember(metrics, shadow) {
        axylTextStyle(metrics, Tuning.GlancePillTempFontSizeSp, FontWeight.SemiBold, shadow)
            .copy(lineHeight = metrics.sp(Tuning.GlancePillTempLineHeightSp))
    }
    val dewStyle = remember(metrics, shadow) {
        axylTextStyle(metrics, Tuning.GlancePillDewFontSizeSp, FontWeight.Medium, shadow)
            .copy(
                color = Tuning.TelemetryTeal.copy(alpha = 0.96f),
                lineHeight = metrics.sp(Tuning.GlancePillDewLineHeightSp),
                letterSpacing = metrics.sp(0.2f),
            )
    }
    val kind = snapshot?.let { WeatherMath.kind(it.weatherCode) } ?: WeatherKind.Cloudy
    val isDay = snapshot?.isDay ?: true
    val glyphColor = when {
        snapshot == null -> Tuning.TextPrimary.copy(alpha = 0.72f)
        kind == WeatherKind.Clear || kind == WeatherKind.Storm -> Tuning.TelemetryAmber
        else -> Tuning.TextPrimary
    }
    val tempText = when {
        snapshot != null -> WeatherMath.formatTemperature(snapshot.temperatureC, settings.weatherUnit)
        state.loading -> "…"
        else -> "—"
    }
    val dewC = snapshot?.dewPointC
    val dewText = dewC?.let {
        axylString(R.string.dew_point_short, WeatherMath.formatShortTemperature(it, settings.weatherUnit))
    }
    val spoken = axylString(
        R.string.weather_spoken_accessible,
        tempText,
        weatherDescription(snapshot?.weatherCode ?: 0),
        if (dewC != null) WeatherMath.formatTemperature(dewC, settings.weatherUnit) else "",
    )
    val shape = RoundedCornerShape(metrics.dp(Tuning.GlancePillCornerDp))
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(shape)
            .background(Tuning.GlancePillBackground)
            .border(
                width = metrics.dp(Tuning.GlancePillStrokeDp),
                color = Tuning.GlancePillStroke,
                shape = shape,
            )
            .padding(
                horizontal = metrics.dp(Tuning.GlancePillHorizontalPaddingDp),
                vertical = metrics.dp(Tuning.GlancePillVerticalPaddingDp),
            )
            .semantics(mergeDescendants = true) { contentDescription = spoken },
    ) {
        WeatherMiniGlyph(
            kind = kind,
            isDay = isDay,
            modifier = Modifier.size(metrics.dp(Tuning.GlancePillGlyphDp)),
            color = glyphColor,
        )
        Spacer(Modifier.width(metrics.dp(Tuning.GlancePillItemGapDp)))
        Column(verticalArrangement = Arrangement.Center) {
            Text(text = tempText, style = tempStyle, maxLines = 1, softWrap = false)
            if (dewText != null) {
                Spacer(Modifier.height(metrics.dp(Tuning.GlancePillDewGapDp)))
                Text(text = dewText, style = dewStyle, maxLines = 1, softWrap = false)
            }
        }
    }
}

@Composable
private fun BatteryBadge(percent: Int, metrics: HomeMetrics, style: androidx.compose.ui.text.TextStyle) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(metrics.dp(Tuning.GlanceBatteryGlyphGapDp)),
    ) {
        BatteryMiniGlyph(
            percent = percent,
            modifier = Modifier.size(metrics.dp(Tuning.GlanceBatteryGlyphDp)),
            color = Tuning.TextPrimary,
        )
        Text(text = axylString(R.string.percent_value, percent), style = style, maxLines = 1, softWrap = false)
    }
}

@Composable
fun WeatherMiniGlyph(
    kind: WeatherKind,
    isDay: Boolean,
    modifier: Modifier = Modifier,
    color: Color = Tuning.TextPrimary,
) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val stroke = Stroke(
            width = Tuning.GlanceGlyphStroke * u,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )
        fun sun(cx: Float, cy: Float, radius: Float, rayInner: Float, rayOuter: Float) {
            drawCircle(color = color, radius = radius * u, center = Offset(cx * u, cy * u), style = stroke)
            for (i in 0 until 8) {
                val angle = i * PI / 4.0
                val dx = cos(angle).toFloat()
                val dy = sin(angle).toFloat()
                drawLine(
                    color = color,
                    start = Offset((cx + dx * rayInner) * u, (cy + dy * rayInner) * u),
                    end = Offset((cx + dx * rayOuter) * u, (cy + dy * rayOuter) * u),
                    strokeWidth = stroke.width,
                    cap = StrokeCap.Round,
                )
            }
        }
        fun cloud() {
            val path = Path().apply {
                moveTo(7f * u, 16.4f * u)
                lineTo(17f * u, 16.4f * u)
                cubicTo(20.2f * u, 16.4f * u, 21.2f * u, 12.1f * u, 18.3f * u, 11.2f * u)
                cubicTo(17.8f * u, 7.4f * u, 12.5f * u, 6.5f * u, 10.6f * u, 9.6f * u)
                cubicTo(6.4f * u, 9.2f * u, 4.6f * u, 14.6f * u, 7f * u, 16.4f * u)
                close()
            }
            drawPath(path, color = color, style = stroke)
        }
        when (kind) {
            WeatherKind.Clear -> {
                if (isDay) {
                    sun(12f, 12f, 3.9f, 6.4f, 9.4f)
                } else {
                    val moon = Path().apply {
                        moveTo(14.8f * u, 5.2f * u)
                        cubicTo(9.6f * u, 6.2f * u, 7.4f * u, 12.8f * u, 12.2f * u, 16.2f * u)
                        cubicTo(14f * u, 17.4f * u, 16.2f * u, 17.4f * u, 18f * u, 16.4f * u)
                        cubicTo(14.4f * u, 15.2f * u, 12.8f * u, 10.6f * u, 14.8f * u, 5.2f * u)
                        close()
                    }
                    drawPath(moon, color = color, style = stroke)
                }
            }
            WeatherKind.Cloudy -> {
                if (isDay) sun(8.4f, 8f, 2.4f, 4.2f, 5.8f)
                cloud()
            }
            WeatherKind.Fog -> {
                cloud()
                drawLine(color = color, start = Offset(6f * u, 19f * u), end = Offset(18f * u, 19f * u), strokeWidth = stroke.width, cap = StrokeCap.Round)
            }
            WeatherKind.Rain -> {
                cloud()
                drawLine(color = color, start = Offset(8.5f * u, 18.2f * u), end = Offset(7.3f * u, 20.8f * u), strokeWidth = stroke.width, cap = StrokeCap.Round)
                drawLine(color = color, start = Offset(13.5f * u, 18.2f * u), end = Offset(12.3f * u, 20.8f * u), strokeWidth = stroke.width, cap = StrokeCap.Round)
                drawLine(color = color, start = Offset(18.2f * u, 18.2f * u), end = Offset(17f * u, 20.8f * u), strokeWidth = stroke.width, cap = StrokeCap.Round)
            }
            WeatherKind.Snow -> {
                cloud()
                drawCircle(color = color, radius = 1f * u, center = Offset(8.4f * u, 19.4f * u))
                drawCircle(color = color, radius = 1f * u, center = Offset(13.2f * u, 19.4f * u))
                drawCircle(color = color, radius = 1f * u, center = Offset(18f * u, 19.4f * u))
            }
            WeatherKind.Storm -> {
                cloud()
                val bolt = Path().apply {
                    moveTo(12.8f * u, 17.2f * u)
                    lineTo(10f * u, 21.4f * u)
                    lineTo(13.2f * u, 21.4f * u)
                    lineTo(11.4f * u, 23.6f * u)
                }
                drawPath(bolt, color = color, style = stroke)
            }
        }
    }
}

@Composable
fun BatteryMiniGlyph(percent: Int, modifier: Modifier = Modifier, color: Color = Tuning.TextPrimary) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val stroke = Stroke(width = Tuning.GlanceGlyphStroke * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawRoundRect(
            color = color,
            topLeft = Offset(2.5f * u, 7f * u),
            size = Size(16.6f * u, 10f * u),
            cornerRadius = CornerRadius(2.6f * u, 2.6f * u),
            style = stroke,
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(20.1f * u, 10.1f * u),
            size = Size(1.9f * u, 3.8f * u),
            cornerRadius = CornerRadius(0.9f * u, 0.9f * u),
        )
        val fraction = (percent.coerceIn(0, 100)) / 100f
        val fillWidth = 12.6f * fraction
        if (fillWidth > 0.25f) {
            drawRoundRect(
                color = color,
                topLeft = Offset(4.5f * u, 9f * u),
                size = Size(fillWidth * u, 6f * u),
                cornerRadius = CornerRadius(1.3f * u, 1.3f * u),
            )
        }
    }
}

/** Compact now-playing card above the navigation bar, clear of the favourites column. */
@Composable
fun MediaCard(
    media: MediaUiState,
    metrics: HomeMetrics,
    accent: Color,
    onTogglePlay: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val art = remember(media.albumArt) { media.albumArt?.asImageBitmap() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(RoundedCornerShape(metrics.dp(Tuning.MediaCardCornerDp)))
            .background(Tuning.MediaCardBackground)
            .padding(horizontal = metrics.dp(Tuning.MediaCardPaddingHorizontalDp)),
    ) {
        val artSize = metrics.dp(Tuning.MediaCardArtSizeDp)
        if (art != null) {
            Image(
                bitmap = art,
                contentDescription = axylString(R.string.album_art),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(artSize)
                    .clip(RoundedCornerShape(metrics.dp(Tuning.MediaCardArtCornerDp))),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(artSize)
                    .clip(RoundedCornerShape(metrics.dp(Tuning.MediaCardArtCornerDp)))
                    .background(accent.copy(alpha = 0.26f)),
                contentAlignment = Alignment.Center,
            ) {
                MusicNoteGlyph(
                    modifier = Modifier.size(metrics.dp(Tuning.MediaCardArtSizeDp * 0.5f)),
                    color = axylPrimaryText,
                )
            }
        }
        Spacer(Modifier.width(metrics.dp(Tuning.MediaCardArtGapDp)))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = media.title,
                style = customTextStyle(
                    metrics = metrics,
                    fontSizeSp = Tuning.MediaCardTitleFontSizeSp,
                    weight = FontWeight.SemiBold,
                    color = axylPrimaryText,
                    lineHeightSp = Tuning.MediaCardTitleLineHeightSp,
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = media.artist.ifBlank { if (media.isPlaying) axylString(R.string.now_playing) else axylString(R.string.paused) },
                style = customTextStyle(
                    metrics = metrics,
                    fontSizeSp = Tuning.MediaCardArtistFontSizeSp,
                    weight = FontWeight.Normal,
                    color = axylSecondaryText,
                    lineHeightSp = Tuning.MediaCardArtistLineHeightSp,
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(metrics.dp(6f)))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(metrics.dp(Tuning.MediaCardControlGapDp)),
        ) {
            if (media.canPrevious) {
                MediaCircleButton(
                    label = axylString(R.string.previous_track),
                    metrics = metrics,
                    sizeDp = Tuning.MediaCardButtonSizeDp,
                    background = Tuning.MediaCardControlBackground,
                    onClick = onPrevious,
                ) {
                    PreviousGlyph(Modifier.size(metrics.dp(Tuning.MediaCardGlyphDp)), axylPrimaryText)
                }
            }
            MediaCircleButton(
                label = if (media.isPlaying) axylString(R.string.pause) else axylString(R.string.play),
                metrics = metrics,
                sizeDp = Tuning.MediaCardPlayButtonDp,
                background = accent,
                onClick = onTogglePlay,
            ) {
                if (media.isPlaying) {
                    PauseGlyph(Modifier.size(metrics.dp(Tuning.MediaCardPlayGlyphDp)), contentColorOn(accent))
                } else {
                    PlayGlyph(Modifier.size(metrics.dp(Tuning.MediaCardPlayGlyphDp)), contentColorOn(accent))
                }
            }
            if (media.canNext) {
                MediaCircleButton(
                    label = axylString(R.string.next_track),
                    metrics = metrics,
                    sizeDp = Tuning.MediaCardButtonSizeDp,
                    background = Tuning.MediaCardControlBackground,
                    onClick = onNext,
                ) {
                    NextGlyph(Modifier.size(metrics.dp(Tuning.MediaCardGlyphDp)), axylPrimaryText)
                }
            }
        }
    }
}

@Composable
private fun MediaCircleButton(
    label: String,
    metrics: HomeMetrics,
    sizeDp: Float,
    background: Color,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val touchSizeDp = metrics.touchSizeDp(sizeDp)
    Box(
        modifier = Modifier
            .size(metrics.dp(touchSizeDp))
            .clip(CircleShape)
            .background(background)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClickLabel = label,
                onClick = onClick,
            )
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}
