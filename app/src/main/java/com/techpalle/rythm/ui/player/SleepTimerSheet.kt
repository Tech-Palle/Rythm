package com.techpalle.rythm.ui.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.techpalle.rythm.ui.components.bottomOverscrollStretch
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.techpalle.rythm.R
import com.techpalle.rythm.playback.SleepTimerState
import com.techpalle.rythm.ui.theme.CinemaTokens
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.round
import kotlin.math.sin

/** The dial covers 1–120 minutes, matching the HTML's 2-hour maximum. */
internal const val SLEEP_TIMER_MAX_MINUTES = 120

private const val DIAL_VIEWBOX = 220f
private const val DIAL_RADIUS = 88f
private const val DIAL_STROKE = 10f
private const val DIAL_TICKS = 24
private val PresetMinutes = listOf(5, 10, 15, 30)

/**
 * The Sleep Timer sheet from the "Now Playing (Sleep Timer)" design: a compact dark sheet with
 * a draggable 2-hour dial, four quick presets, two option switches and Cancel/Set actions.
 *
 * All state lives here (it only describes the pending configuration); the committed timer stays
 * in [SleepTimerState] via [PlayerEvent.StartSleepTimer] / [PlayerEvent.CancelSleepTimer].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SleepTimerSheet(
    timerState: SleepTimerState,
    onDismiss: () -> Unit,
    onSet: (minutes: Int, finishCurrentSong: Boolean, fadeOut: Boolean) -> Unit,
    onCancel: () -> Unit,
) {
    val initialMinutes = when (val state = timerState) {
        is SleepTimerState.Running ->
            ((state.remainingMs + 59_999L) / 60_000L).toInt()
        SleepTimerState.EndOfTrack, SleepTimerState.Off -> 30
    }.coerceIn(1, SLEEP_TIMER_MAX_MINUTES)

    var minutes by rememberSaveable { mutableStateOf(initialMinutes) }
    var finishCurrentSong by rememberSaveable { mutableStateOf(true) }
    var fadeOut by rememberSaveable { mutableStateOf(true) }

    val minutePattern = stringResource(R.string.sleep_timer_format_minutes)
    val hourPattern = stringResource(R.string.sleep_timer_format_hours)
    val hourMinutePattern = stringResource(R.string.sleep_timer_format_hours_minutes)
    val stopsAtPattern = stringResource(R.string.sleep_timer_stops_at)
    val timeFormat = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }
    val stopTime = remember(minutes) {
        formatStopsAt(
            nowMillis = System.currentTimeMillis(),
            minutes = minutes,
            timeFormat = timeFormat,
            pattern = stopsAtPattern,
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(
            topStart = CinemaTokens.RadiusSheet,
            topEnd = CinemaTokens.RadiusSheet,
        ),
        containerColor = CinemaTokens.Slate,
        contentColor = CinemaTokens.Ivory,
        dragHandle = null,
        sheetMaxWidth = 448.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .sheetOutline(CinemaTokens.DarkBorder)
                .padding(horizontal = CinemaTokens.PageMargin)
                .padding(top = 10.dp, bottom = 20.dp)
                .verticalScroll(rememberScrollState())
                .bottomOverscrollStretch(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Sheet grabber (the ModalBottomSheet drag gesture still works).
            Box(
                Modifier
                    .size(width = 40.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(CinemaTokens.Muted.copy(alpha = 0.6f))
                    .align(Alignment.CenterHorizontally),
            )

            Text(
                text = stringResource(R.string.sleep_timer),
                style = CinemaTokens.SleepTimerHeadline,
                color = CinemaTokens.Ivory,
            )

            SleepTimerDial(
                minutes = minutes,
                durationLabel = formatSleepDuration(minutes, minutePattern, hourPattern, hourMinutePattern),
                onMinutesChange = { minutes = it },
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            // "Stops at" lives below the dial (not inside it) so long/large-font
            // labels never collide with the duration and can wrap across the sheet.
            Text(
                text = stopTime,
                style = CinemaTokens.Clock,
                color = CinemaTokens.Coral,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PresetMinutes.forEach { preset ->
                    SleepTimerPreset(
                        text = stringResource(R.string.sleep_timer_preset_short, preset),
                        active = preset == minutes,
                        onClick = { minutes = preset },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SleepTimerSwitchRow(
                    icon = Icons.Filled.MusicNote,
                    label = stringResource(R.string.sleep_timer_finish_song),
                    checked = finishCurrentSong,
                    onCheckedChange = { finishCurrentSong = it },
                )
                SleepTimerSwitchRow(
                    icon = Icons.AutoMirrored.Filled.VolumeDown,
                    label = stringResource(R.string.sleep_timer_fade_out),
                    checked = fadeOut,
                    onCheckedChange = { fadeOut = it },
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                SleepTimerActionButton(
                    text = stringResource(R.string.sleep_timer_cancel),
                    primary = false,
                    onClick = {
                        onCancel()
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f),
                )
                SleepTimerActionButton(
                    text = stringResource(R.string.sleep_timer_set),
                    primary = true,
                    onClick = {
                        onSet(minutes, finishCurrentSong, fadeOut)
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/** Circular clock dial: background track, 24 ticks, progress arc and draggable knob. */
@Composable
private fun SleepTimerDial(
    minutes: Int,
    durationLabel: String,
    onMinutesChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val dialDescription = stringResource(R.string.sleep_timer_dial)
    val increaseLabel = stringResource(R.string.sleep_timer_increase)
    val decreaseLabel = stringResource(R.string.sleep_timer_decrease)

    Box(
        modifier = modifier
            .size(176.dp)
            .semantics {
                contentDescription = dialDescription
                stateDescription = durationLabel
                customActions = listOf(
                    CustomAccessibilityAction(increaseLabel) {
                        onMinutesChange((minutes + 5).coerceIn(1, SLEEP_TIMER_MAX_MINUTES))
                        true
                    },
                    CustomAccessibilityAction(decreaseLabel) {
                        onMinutesChange((minutes - 5).coerceIn(1, SLEEP_TIMER_MAX_MINUTES))
                        true
                    },
                )
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    updateFromPointer(down.position, size, onMinutesChange)
                    drag(down.id) { change ->
                        updateFromPointer(change.position, size, onMinutesChange)
                        change.consume()
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val scale = size.minDimension / DIAL_VIEWBOX
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = DIAL_RADIUS * scale
            val ratio = minutes.toFloat() / SLEEP_TIMER_MAX_MINUTES

            for (i in 0 until DIAL_TICKS) {
                val angle = (i.toFloat() / DIAL_TICKS) * 2f * PI.toFloat() - PI.toFloat() / 2f
                val major = i % 6 == 0
                val inner = (if (major) 72f else 75f) * scale
                val outer = 78f * scale
                drawLine(
                    color = CinemaTokens.Muted.copy(alpha = if (major) 0.6f else 0.3f),
                    start = center + Offset(cos(angle) * inner, sin(angle) * inner),
                    end = center + Offset(cos(angle) * outer, sin(angle) * outer),
                    strokeWidth = (if (major) 2f else 1f) * scale,
                )
            }

            drawCircle(
                color = CinemaTokens.SlateHighest,
                radius = radius,
                center = center,
                style = Stroke(width = DIAL_STROKE * scale),
            )
            drawArc(
                color = CinemaTokens.Terracotta,
                startAngle = -90f,
                sweepAngle = ratio * 360f,
                useCenter = false,
                topLeft = Offset(center.x - radius, center.y - radius),
                size = Size(radius * 2f, radius * 2f),
                style = Stroke(width = DIAL_STROKE * scale, cap = StrokeCap.Round),
            )

            val knobAngle = ratio * 2f * PI.toFloat() - PI.toFloat() / 2f
            val knob = center + Offset(cos(knobAngle) * radius, sin(knobAngle) * radius)
            drawCircle(color = CinemaTokens.Ivory, radius = 14f * scale, center = knob)
            drawCircle(color = CinemaTokens.Terracotta, radius = 6f * scale, center = knob)
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = durationLabel,
                style = CinemaTokens.SleepTimerHeadline,
                color = CinemaTokens.Ivory,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private fun updateFromPointer(
    position: Offset,
    size: IntSize,
    onMinutesChange: (Int) -> Unit,
) {
    val centerX = size.width / 2f
    val centerY = size.height / 2f
    var angle = atan2(position.y - centerY, position.x - centerX) + PI / 2.0
    if (angle < 0) angle += 2 * PI
    val selected = round((angle / (2 * PI)) * SLEEP_TIMER_MAX_MINUTES).toInt()
    onMinutesChange(if (selected == 0) SLEEP_TIMER_MAX_MINUTES else selected)
}

@Composable
private fun SleepTimerPreset(
    text: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(CinemaTokens.RadiusPill)
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(if (active) CinemaTokens.Terracotta else CinemaTokens.Graphite)
            .border(
                1.dp,
                if (active) CinemaTokens.Terracotta else CinemaTokens.DarkBorder,
                shape,
            )
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = CinemaTokens.QueueDuration,
            color = if (active) CinemaTokens.SheetWhite else CinemaTokens.Ivory,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun SleepTimerSwitchRow(
    icon: ImageVector,
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val shape = RoundedCornerShape(CinemaTokens.Radius)
    val stateLabel = stringResource(if (checked) R.string.switch_on else R.string.switch_off)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(shape)
            .background(CinemaTokens.Graphite)
            .border(1.dp, CinemaTokens.DarkBorder, shape)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = CinemaTokens.Muted,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            style = CinemaTokens.Subtitle,
            color = CinemaTokens.Ivory,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(16.dp))
        Box(
            modifier = Modifier
                .size(width = 48.dp, height = 28.dp)
                .clip(CircleShape)
                .background(if (checked) CinemaTokens.Terracotta else CinemaTokens.SlateHighest)
                .clickable(role = Role.Switch, onClick = { onCheckedChange(!checked) })
                .semantics { stateDescription = stateLabel }
                .padding(2.dp),
            contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
        ) {
            Box(
                Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(if (checked) CinemaTokens.SheetWhite else CinemaTokens.Ivory),
            )
        }
    }
}

@Composable
private fun SleepTimerActionButton(
    text: String,
    primary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(CinemaTokens.RadiusPill)
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(if (primary) CinemaTokens.Terracotta else CinemaTokens.SlateHigh)
            .border(
                1.dp,
                if (primary) CinemaTokens.Terracotta else CinemaTokens.DarkBorder,
                shape,
            )
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = CinemaTokens.SheetOption,
            color = if (primary) CinemaTokens.SheetWhite else CinemaTokens.Ivory,
            textAlign = TextAlign.Center,
        )
    }
}

/** "30 min" / "1 hr" / "1h 30m" — patterns come from strings.xml. */
internal fun formatSleepDuration(
    minutes: Int,
    minutePattern: String,
    hourPattern: String,
    hourMinutePattern: String,
): String {
    val value = minutes.coerceIn(1, SLEEP_TIMER_MAX_MINUTES)
    return when {
        value < 60 -> String.format(Locale.getDefault(), minutePattern, value)
        value % 60 == 0 -> String.format(Locale.getDefault(), hourPattern, value / 60)
        else -> String.format(
            Locale.getDefault(),
            hourMinutePattern,
            value / 60,
            value % 60,
        )
    }
}

/** "Stops at 1:47 PM" — computed from the real current time, not a fixed clock. */
internal fun formatStopsAt(
    nowMillis: Long,
    minutes: Int,
    timeFormat: DateFormat,
    pattern: String,
): String {
    val stop = Date(nowMillis + minutes.coerceIn(1, SLEEP_TIMER_MAX_MINUTES) * 60_000L)
    return String.format(Locale.getDefault(), pattern, timeFormat.format(stop))
}
