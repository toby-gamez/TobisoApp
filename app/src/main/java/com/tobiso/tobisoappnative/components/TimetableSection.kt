package com.tobiso.tobisoappnative.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.offset
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tobiso.tobisoappnative.model.Event
import com.tobiso.tobisoappnative.model.TimetableChange
import com.tobiso.tobisoappnative.model.TimetableDay
import com.tobiso.tobisoappnative.model.TimetableDayEvent
import com.tobiso.tobisoappnative.model.TimetableEvents
import com.tobiso.tobisoappnative.model.TimetableGroups
import com.tobiso.tobisoappnative.model.TimetableLesson
import com.tobiso.tobisoappnative.model.TimetableWeekData
import com.tobiso.tobisoappnative.model.TimetableWeekKind
import com.tobiso.tobisoappnative.ui.theme.Baloo2
import com.tobiso.tobisoappnative.viewmodel.timetable.TimetableIntent
import com.tobiso.tobisoappnative.viewmodel.timetable.TimetableState
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val cs = Locale.forLanguageTag("cs-CZ")
private val dayMonth = DateTimeFormatter.ofPattern("d. M.")
private val hm = DateTimeFormatter.ofPattern("H:mm")
private val savedFormat = DateTimeFormatter.ofPattern("d. M. 'v' H:mm")

// Grid geometry (web .tt-grid: 92px day column, periods minmax(92px, 1fr), 8px gap, rows min 72px).
private val DayHeadWidth = 84.dp
/** The day column once the grid scrolls sideways: just wide enough for the weekday + date label at full size. */
private val DayHeadCollapsed = 50.dp
/** Side padding of the day label in the collapsed column. */
private val DayLabelPadCollapsed = 4.dp
/** Widest an all-day event pill gets in the collapsed day column. */
private val DayEventCollapsed = 40.dp
/** Scroll distance over which the day column narrows. */
private val CollapseDistance = 64.dp
private val CellWidth = 96.dp
private val Gap = 8.dp
private val RowMinHeight = 72.dp
private val CardRadius = 14.dp
private val ChipHeight = 22.dp
private val ChipGap = 4.dp
private val CardPadding = 8.dp

/** "Měsíc / Rozvrh" switch above the calendar (signed-in users only, like the web). */
@Composable
fun CalendarViewSwitch(timetable: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    CozyTabs(
        labels = listOf("Měsíc", "Rozvrh"),
        selectedIndex = if (timetable) 1 else 0,
        onSelect = { onChange(it == 1) },
        modifier = modifier
    )
}

/** The web's timetable palette (variables.css: ice, sage accent-2, terracotta accent), light and dark. */
private data class TtColors(
    val lesson: Color,
    val subst: Color, val substFlag: Color, val substFlagOn: Color,
    val added: Color, val addedFlag: Color, val addedFlagOn: Color,
    val goneBorder: Color, val goneText: Color, val goneFlag: Color, val goneFlagOn: Color,
    val dayOff: Color, val dayOffText: Color,
    val school: Color, val schoolText: Color,
    val divider: Color
)

@Composable
private fun ttColors(): TtColors {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.background.luminance() < 0.5f
    return if (dark) TtColors(
        lesson = Color(0xFF2F2A24),
        subst = Color(0xFF243845), substFlag = Color(0xFF9BCBE4), substFlagOn = Color(0xFF243845),
        added = Color(0xFF262D1E), addedFlag = Color(0xFF819260), addedFlagOn = Color(0xFF1D2218),
        goneBorder = Color(0xFF513C2F), goneText = Color(0xFF997056), goneFlag = Color(0xFF30261C), goneFlagOn = Color(0xFFB7876C),
        dayOff = Color(0xFF262D1E), dayOffText = Color(0xFF9CAE77),
        school = Color(0xFF30261C), schoolText = Color(0xFFB7876C),
        divider = scheme.onSurface.copy(alpha = 0.14f)
    ) else TtColors(
        lesson = Color(0xFFEDE3D0),
        subst = Color(0xFFD6E8F2), substFlag = Color(0xFF2F6683), substFlagOn = Color(0xFFD6E8F2),
        added = Color(0xFFE1EECC), addedFlag = Color(0xFF4E6535), addedFlagOn = Color(0xFFF0F5E6),
        goneBorder = Color(0xFFE8935C), goneText = Color(0xFF954F23), goneFlag = Color(0xFFFDE3CA), goneFlagOn = Color(0xFF7A3D1B),
        dayOff = Color(0xFFE1EECC), dayOffText = Color(0xFF4A5534),
        school = Color(0xFFFDE3CA), schoolText = Color(0xFF7A3D1B),
        divider = scheme.onSurface.copy(alpha = 0.16f)
    )
}

/** Background, flag background and flag foreground of a lesson card by its change. */
private fun TtColors.forChange(c: TimetableChange): Triple<Color, Color, Color> = when (c) {
    TimetableChange.Substitution -> Triple(subst, substFlag, substFlagOn)
    TimetableChange.Added, TimetableChange.Changed -> Triple(added, addedFlag, addedFlagOn)
    TimetableChange.Removed, TimetableChange.Cancelled -> Triple(Color.Transparent, goneFlag, goneFlagOn)
    TimetableChange.None -> Triple(lesson, Color.Transparent, Color.Transparent)
}

private fun changeIcon(c: TimetableChange): ImageVector = when (c) {
    TimetableChange.Substitution -> Icons.Rounded.Person
    TimetableChange.Added -> Icons.Rounded.SwapHoriz
    TimetableChange.Changed -> Icons.Rounded.Info
    else -> Icons.Rounded.Close
}

/** A dashed rounded outline (web `border: 1.5px dashed`). */
private fun Modifier.dashedBorder(color: Color, radius: Dp, width: Dp = 1.5.dp): Modifier = drawBehind {
    val w = width.toPx()
    drawRoundRect(
        color = color,
        topLeft = androidx.compose.ui.geometry.Offset(w / 2, w / 2),
        size = androidx.compose.ui.geometry.Size(size.width - w, size.height - w),
        cornerRadius = CornerRadius(radius.toPx()),
        style = Stroke(width = w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())))
    )
}

private fun weekdayName(d: LocalDate, style: TextStyle = TextStyle.FULL): String =
    d.dayOfWeek.getDisplayName(style, cs).replaceFirstChar { it.uppercase() }

private fun hourLabel(l: TimetableLesson): String =
    (l.hourCaption?.takeIf { it.isNotEmpty() }?.let { "$it. hod, " } ?: "") +
        listOfNotNull(l.startTime?.format(hm), l.endTime?.format(hm)).joinToString("–")

/**
 * The class timetable from Bakaláři (web Calendar.razor "Rozvrh"): class picker, this/next/permanent week, group
 * filter and the week as a grid - days are rows, lesson periods columns, the way Bakaláři show it - scrolling
 * sideways with the day column pinned. [eventsFor] lists calendar events (tests…) of a day.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TimetableSection(
    state: TimetableState,
    onIntent: (TimetableIntent) -> Unit,
    eventsFor: (LocalDate) -> List<Event>,
    modifier: Modifier = Modifier,
    onOpenEvent: (Event) -> Unit = {}
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val classes = state.classes
        if (classes != null && classes.isEmpty()) {
            TimetableNotice(Icons.Rounded.EventBusy, "Zatím žádná třída nemá propojený rozvrh z Bakalářů.")
            return@Column
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (classes != null && classes.size > 1) {
                var open by remember { mutableStateOf(false) }
                Box {
                    OutlinedButton(onClick = { open = true }) {
                        Text(classes.firstOrNull { it.id == state.classId }?.name ?: "Třída")
                        Icon(Icons.Rounded.ExpandMore, null, Modifier.size(18.dp))
                    }
                    DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                        classes.forEach { c ->
                            DropdownMenuItem(text = { Text(c.name) }, onClick = { open = false; onIntent(TimetableIntent.SelectClass(c.id)) })
                        }
                    }
                }
            } else if (classes != null && classes.size == 1) {
                Text(classes[0].name, fontFamily = Baloo2, fontWeight = FontWeight.Bold, fontSize = 19.sp)
            }
            CozyTabs(
                labels = TimetableWeekKind.entries.map { it.label },
                selectedIndex = TimetableWeekKind.entries.indexOf(state.week).coerceAtLeast(0),
                onSelect = { onIntent(TimetableIntent.SelectWeek(TimetableWeekKind.entries[it])) },
                modifier = Modifier.weight(1f)
            )
        }

        if (state.loading && state.data != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                Text("Načítám…", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        if (state.data != null && state.families.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth().cozyEntrance(key = "ttGroups")
            ) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.families.forEach { family ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(family.label, fontFamily = Baloo2, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                family.groups.forEach { g ->
                                    FilterChip(
                                        selected = g.code in state.myGroups,
                                        onClick = { onIntent(TimetableIntent.PickGroup(family, g.code)) },
                                        label = { Text(g.code) }
                                    )
                                }
                            }
                        }
                    }
                    if (state.families.any { f -> f.groups.none { it.code in state.myGroups } }) {
                        Text("Vyber svou skupinu a uvidíš jen své hodiny.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        state.savedAt?.let { at ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.CloudOff, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    "Offline – uložený rozvrh z " + Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).format(savedFormat),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        when {
            state.loading && state.data == null -> TimetableLoading()
            state.error != null -> TimetableError(state.error) { onIntent(TimetableIntent.Retry) }
            state.data != null -> {
                val data = state.data
                if (data.isPermanent) {
                    Text("Stálý rozvrh třídy podle Bakalářů, bez suplování a změn.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                // The permanent timetable's dates are nominal: weekday only, no events.
                // Events of another group (e.g. group 1's test once the student picked group 2) are left out.
                val events: (LocalDate) -> List<Event> = if (data.isPermanent) { _ -> emptyList() } else { d ->
                    TimetableEvents.forMyGroups(eventsFor(d), state.myGroups, state.families)
                }
                val days = TimetableGroups.shownDays(data)
                val visible = days.flatMap { d -> d.lessons.filterNot { TimetableEvents.hidden(d, it) } }
                    .filter { TimetableGroups.visible(it, state.myGroups, state.families) }
                val slots = TimetableGroups.slots(data, visible)
                if (days.isEmpty() || slots.isEmpty()) {
                    TimetableNotice(Icons.Rounded.EventBusy, "Na tento týden není rozvrh.")
                } else {
                    TimetableGrid(data, days, slots, state, onIntent, events, onOpenEvent, Modifier.cozyEntrance(key = "ttGrid-${state.week}-${state.classId}"))
                }

                if (data.isPermanent) {
                    if (data.lessons.any { it.cycle != null }) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            CycleTag("L"); NoteText("lichý týden ·"); CycleTag("S"); NoteText("sudý týden")
                        }
                    }
                } else {
                    Legend()
                }

                state.selected?.let { sel -> LessonDetail(sel, data.isPermanent, events, state.families, onIntent, onOpenEvent) }

                if (!data.isPermanent) {
                    ChangesCard(
                        TimetableGroups.changes(data, state.myGroups, state.families).filter { it in visible },
                        days.flatMap { it.events }, onIntent
                    )
                }
            }
        }
    }
}

@Composable
private fun NoteText(text: String) =
    Text(text, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

/** Odd/even week tag of the permanent timetable ("L" / "S"). */
@Composable
private fun CycleTag(cycle: String) {
    Text(
        cycle,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(6.dp))
            .padding(horizontal = 5.dp)
    )
}

/**
 * The week grid. Every row scrolls sideways on one shared [androidx.compose.foundation.ScrollState], so the
 * day column on the left stays put while the periods move (web `.tt-dayhead { position: sticky }`).
 */
@Composable
private fun TimetableGrid(
    data: TimetableWeekData,
    days: List<TimetableDay>,
    slots: List<TimetableGroups.Slot>,
    state: TimetableState,
    onIntent: (TimetableIntent) -> Unit,
    eventsFor: (LocalDate) -> List<Event>,
    onOpenEvent: (Event) -> Unit,
    modifier: Modifier = Modifier
) {
    val scroll = rememberScrollState()
    // Scrolled away from the start: the day column shrinks to its minimum so the lessons get the room.
    // The day column narrows as the grid scrolls sideways, following the finger over the first CollapseDistance.
    // Read only in layout/draw (never in composition), so scrolling doesn't recompose the grid every frame.
    val density = androidx.compose.ui.platform.LocalDensity.current
    val collapseDistancePx = with(density) { CollapseDistance.toPx() }
    val progress: () -> Float = { (scroll.value / collapseDistancePx).coerceIn(0f, 1f) }
    val headWidth = Modifier.layout { measurable, constraints ->
        val w = androidx.compose.ui.unit.lerp(DayHeadWidth, DayHeadCollapsed, progress()).roundToPx()
        val placeable = measurable.measure(constraints.copy(minWidth = w, maxWidth = w))
        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }
    val colors = ttColors()
    val rowWidth = CellWidth * slots.size + Gap * (slots.size - 1)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Gap)) {
        // Period header: number + time, underlined.
        Row {
            Spacer(headWidth)
            Spacer(Modifier.width(Gap))
            Row(Modifier.weight(1f).horizontalScroll(scroll), horizontalArrangement = Arrangement.spacedBy(Gap)) {
                slots.forEach { slot ->
                    Column(
                        Modifier.width(CellWidth).drawBehind {
                            val w = 1.5.dp.toPx()
                            drawLine(colors.divider, androidx.compose.ui.geometry.Offset(0f, size.height - w / 2), androidx.compose.ui.geometry.Offset(size.width, size.height - w / 2), w)
                        }.padding(bottom = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(slot.caption, fontFamily = Baloo2, fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = 20.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${slot.begin.format(hm)}–${slot.end.format(hm)}", fontSize = 11.sp, lineHeight = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f))
                    }
                }
            }
        }

        days.forEach { day ->
            val date = day.localDate
            val dayEvents = date?.let(eventsFor).orEmpty()
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                DayHead(day, data.isPermanent, dayEvents, slots, onOpenEvent, progress, headWidth.fillMaxHeight())
                Spacer(Modifier.width(Gap))
                Box(Modifier.weight(1f).horizontalScroll(scroll)) {
                    if (day.dayOff) {
                        DayOffBlock(day.dayOffName ?: "Volno", Icons.Rounded.WbSunny, colors.dayOff, colors.dayOffText, Modifier.width(rowWidth))
                    } else {
                        DayRow(day, date, slots, dayEvents, state, onIntent, colors)
                    }
                }
            }
        }
    }
}

/** A stretch without lessons: a holiday, or a school event in their place. */
@Composable
private fun DayOffBlock(text: String, icon: ImageVector, background: Color, content: Color, modifier: Modifier = Modifier) {
    Row(
        modifier.heightIn(min = RowMinHeight).fillMaxHeight()
            .background(background, RoundedCornerShape(20.dp)).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(icon, null, Modifier.size(22.dp), tint = content)
        Spacer(Modifier.width(8.dp))
        Text(text, fontFamily = Baloo2, fontWeight = FontWeight.Bold, color = content)
    }
}

/** The pinned day cell: weekday + date (accent pill for today) and the day's all-day events. */
@Composable
private fun DayHead(
    day: TimetableDay,
    permanent: Boolean,
    dayEvents: List<Event>,
    slots: List<TimetableGroups.Slot>,
    onOpenEvent: (Event) -> Unit,
    progress: () -> Float,
    modifier: Modifier
) {
    val date = day.localDate
    val today = !permanent && date == LocalDate.now()
    val scheme = MaterialTheme.colorScheme
    // Timed events that fall into a period are drawn in the grid; the rest go here.
    val headerEvents = if (date == null) emptyList() else dayEvents.filter { e ->
        !e.type.equals("DayOff", ignoreCase = true) &&
            !(TimetableEvents.isTimed(e) && slots.any { s -> TimetableEvents.during(listOf(e), date.atTime(s.begin), date.atTime(s.end)).isNotEmpty() })
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)) {
        Column(
            // Always its full size: the column only narrows down to what the label needs.
            Modifier.wrapContentWidth(Alignment.Start, unbounded = true)
                .clip(RoundedCornerShape(CardRadius))
                .background(if (today) scheme.primary else Color.Transparent)
                .padding(vertical = 5.dp)
                // Side padding shrinks with the column, so the label moves toward the screen edge
                // (read in layout, so it follows the scroll smoothly).
                .layout { measurable, constraints ->
                    val pad = androidx.compose.ui.unit.lerp(10.dp, DayLabelPadCollapsed, progress()).roundToPx()
                    val placeable = measurable.measure(constraints.offset(horizontal = -pad * 2))
                    layout(placeable.width + pad * 2, placeable.height) { placeable.place(pad, 0) }
                }
        ) {
            Text(
                date?.let { weekdayName(it, TextStyle.SHORT) } ?: "",
                fontFamily = Baloo2, fontWeight = FontWeight.Bold,
                fontSize = 19.sp, lineHeight = 21.sp, maxLines = 1,
                color = if (today) scheme.onPrimary else scheme.onSurface
            )
            if (!permanent && date != null) {
                Text(
                    date.format(dayMonth), fontSize = 13.sp, lineHeight = 15.sp, maxLines = 1, softWrap = false,
                    color = if (today) scheme.onPrimary.copy(alpha = 0.85f) else scheme.onSurfaceVariant
                )
            }
        }
        day.events.filter { s -> slots.none { s.overlaps(it) } }.forEach { SchoolEventChip(it) }
        // All-day (and other off-period) events: tap one to open its detail; "+N" shows the rest.
        var showAll by remember(date) { mutableStateOf(false) }
        (if (showAll) headerEvents else headerEvents.take(2)).forEach { e ->
            val (bg, fg) = eventColors(e)
            Text(
                e.title.orEmpty(), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    // Narrower than the column once it collapses: just the start of the title.
                    .layout { measurable, constraints ->
                        val max = androidx.compose.ui.unit.lerp(DayHeadWidth, DayEventCollapsed, progress()).roundToPx()
                        val placeable = measurable.measure(constraints.copy(maxWidth = minOf(constraints.maxWidth, max)))
                        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
                    }
                    .cozyPress(0.94f).clip(RoundedCornerShape(50)).background(bg)
                    .clickable(onClickLabel = "Otevřít detail události") { onOpenEvent(e) }
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            )
        }
        if (headerEvents.size > 2 && !showAll) {
            Text(
                "+${headerEvents.size - 2}", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = scheme.onSurfaceVariant,
                modifier = Modifier.clip(RoundedCornerShape(50)).clickable(onClickLabel = "Zobrazit všechny události dne") { showAll = true }
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            )
        }
    }
}

/** One day's periods; events over several neighbouring periods are laid over them as one wide chip. */
@Composable
private fun DayRow(
    day: TimetableDay,
    date: LocalDate?,
    slots: List<TimetableGroups.Slot>,
    dayEvents: List<Event>,
    state: TimetableState,
    onIntent: (TimetableIntent) -> Unit,
    colors: TtColors
) {
    val shownLessons = day.lessons.filter {
        TimetableGroups.visible(it, state.myGroups, state.families) && !TimetableEvents.hidden(day, it)
    }
    val allSpans = if (date == null) emptyList() else TimetableEvents.spans(dayEvents, date, slots, school = day.events)
    val blocks = if (date == null) emptyList() else TimetableEvents.blocks(allSpans, shownLessons, dayEvents, date, slots)
    val spans = allSpans - blocks.toSet()
    Box(Modifier.fillMaxHeight()) {
        Row(Modifier.fillMaxHeight(), horizontalArrangement = Arrangement.spacedBy(Gap)) {
            slots.forEachIndexed { si, slot ->
                val block = blocks.firstOrNull { si >= it.first && si < it.first + it.count }
                if (block != null) {
                    if (si == block.first) {
                        DayOffBlock(
                            block.school?.name.orEmpty(), Icons.Rounded.School, colors.school, colors.schoolText,
                            Modifier.width(CellWidth * block.count + Gap * (block.count - 1))
                        )
                    }
                    return@forEachIndexed
                }
                val covering = spans.filter { it.first <= si && si < it.first + it.count }
                val lanes = if (covering.isEmpty()) 0 else covering.maxOf { it.lane } + 1
                val inSlot = shownLessons.filter { it.startTime?.toLocalTime() == slot.begin }
                val active = inSlot.filter { !it.changeKind.isGone }
                val gone = inSlot.filter { it.changeKind.isGone }
                val slotEvents = if (date == null) emptyList() else
                    TimetableEvents.during(dayEvents, date.atTime(slot.begin), date.atTime(slot.end)).filter { e -> covering.none { it.event === e } }
                Column(
                    Modifier.width(CellWidth).heightIn(min = RowMinHeight).fillMaxHeight()
                        .then(if (inSlot.isEmpty()) Modifier.dashedBorder(colors.divider, CardRadius) else Modifier),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // What was cancelled here is shown on the lesson that took its place.
                    val shown = active.ifEmpty { gone }
                    val cardEvents = TimetableEvents.assign(slotEvents, shown, state.families)
                    shown.forEachIndexed { i, l ->
                        val last = i == shown.size - 1
                        LessonCard(
                            l, state, onIntent, colors,
                            instead = if (last && active.isNotEmpty()) gone else emptyList(),
                            events = cardEvents[i],
                            spanLanes = if (last) lanes else 0,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (shown.isEmpty() && (slotEvents.isNotEmpty() || lanes > 0)) {
                        Column(
                            Modifier.weight(1f).fillMaxWidth().padding(CardPadding),
                            verticalArrangement = Arrangement.spacedBy(ChipGap, Alignment.Bottom)
                        ) {
                            slotEvents.forEach { EventChip(it) }
                            repeat(lanes) { Spacer(Modifier.height(ChipHeight)) }
                        }
                    }
                }
            }
        }
        spans.forEach { sp ->
            val place = Modifier.align(Alignment.BottomStart)
                    .offset(x = (CellWidth + Gap) * sp.first + CardPadding, y = -(CardPadding + (ChipHeight + ChipGap) * sp.lane))
                    .width(CellWidth * sp.count + Gap * (sp.count - 1) - CardPadding * 2)
            sp.school?.let { SchoolEventChip(it, place) }
            sp.event?.let { EventChip(it, place) }
        }
    }
}

@Composable
private fun LessonCard(
    l: TimetableLesson,
    state: TimetableState,
    onIntent: (TimetableIntent) -> Unit,
    colors: TtColors,
    instead: List<TimetableLesson>,
    events: List<Event>,
    spanLanes: Int,
    modifier: Modifier = Modifier
) {
    val change = l.changeKind
    val gone = change.isGone
    val selected = state.selected == l
    val (bg, flagBg, flagFg) = colors.forChange(change)
    val shape = RoundedCornerShape(CardRadius)
    Column(
        modifier.fillMaxWidth()
            .cozyPress(0.97f)
            .clip(shape)
            .background(bg)
            .then(if (gone) Modifier.dashedBorder(colors.goneBorder, CardRadius) else Modifier)
            .then(if (selected) Modifier.border(1.5.dp, MaterialTheme.colorScheme.onSurface, shape) else Modifier)
            .clickable { onIntent(TimetableIntent.SelectLesson(l)) }
            .padding(horizontal = 10.dp, vertical = CardPadding),
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            // Subject + cycle take all the room left of the flag (two weighted children would split it in half).
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    l.title,
                    fontFamily = Baloo2, fontWeight = FontWeight.Bold, fontSize = 17.sp, lineHeight = 19.sp,
                    textDecoration = if (gone) TextDecoration.LineThrough else null,
                    color = if (gone) colors.goneText else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                l.cycle?.let { CycleTag(it) }
            }
            if (change != TimetableChange.None) {
                Box(Modifier.size(20.dp).background(flagBg, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(changeIcon(change), change.label, Modifier.size(12.dp), tint = flagFg)
                }
            }
        }
        val meta = if (gone) change.label else listOfNotNull(l.room, TimetableGroups.label(l, state.myGroups)).joinToString(" · ")
        if (meta.isNotEmpty()) {
            Text(meta, fontSize = 12.sp, lineHeight = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        instead.forEach { g ->
            Text(
                buildAnnotatedString {
                    append("místo ")
                    withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) { append(g.title) }
                },
                fontSize = 11.sp, lineHeight = 13.sp, color = colors.goneText
            )
        }
        if (events.isNotEmpty() || spanLanes > 0) {
            Column(Modifier.padding(top = 2.dp), verticalArrangement = Arrangement.spacedBy(ChipGap)) {
                events.forEach { EventChip(it) }
                // Room at the bottom for the events drawn across several periods.
                repeat(spanLanes) { Spacer(Modifier.height(ChipHeight)) }
            }
        }
    }
}

/** Chip background and text of a calendar event (web: event colour 20 % over the page, text 70 % toward black). */
@Composable
private fun eventColors(e: Event): Pair<Color, Color> {
    val scheme = MaterialTheme.colorScheme
    val color = runCatching { Color(android.graphics.Color.parseColor(e.color ?: "")) }.getOrDefault(scheme.primary)
    val dark = scheme.background.luminance() < 0.5f
    return lerp(scheme.background, color, 0.2f) to if (dark) lerp(color, Color.White, 0.35f) else lerp(Color.Black, color, 0.7f)
}

/** A school event from Bakaláři; the full name and time are also listed under the grid. */
@Composable
private fun SchoolEventChip(e: TimetableDayEvent, modifier: Modifier = Modifier) {
    val colors = ttColors()
    Box(
        modifier.fillMaxWidth().height(ChipHeight).background(colors.school, RoundedCornerShape(50)).padding(horizontal = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(e.name, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = colors.schoolText, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** A calendar event (test, …) as a small coloured chip. */
@Composable
private fun EventChip(e: Event, modifier: Modifier = Modifier) {
    val (bg, fg) = eventColors(e)
    val dot = runCatching { Color(android.graphics.Color.parseColor(e.color ?: "")) }.getOrDefault(MaterialTheme.colorScheme.primary)
    Row(
        modifier.fillMaxWidth().height(ChipHeight).background(bg, RoundedCornerShape(50)).padding(horizontal = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(Modifier.size(7.dp).background(dot, CircleShape))
        Text(e.title.orEmpty(), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Legend() {
    val colors = ttColors()
    FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        @Composable
        fun item(label: String, swatch: Modifier) = Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.size(14.dp).then(swatch))
            Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item("Suplování", Modifier.background(colors.subst, RoundedCornerShape(5.dp)))
        item("Přesun / výměna", Modifier.background(colors.added, RoundedCornerShape(5.dp)))
        item("Odpadá", Modifier.dashedBorder(colors.goneBorder, 5.dp))
        item("Školní akce", Modifier.background(colors.school, RoundedCornerShape(5.dp)))
    }
}

/** Detail of the tapped lesson under the grid (web `.tt-detail`). */
@Composable
private fun LessonDetail(
    sel: TimetableLesson,
    permanent: Boolean,
    eventsFor: (LocalDate) -> List<Event>,
    families: List<TimetableGroups.Family>,
    onIntent: (TimetableIntent) -> Unit,
    onOpenEvent: (Event) -> Unit
) {
    val colors = ttColors()
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = scheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth().cozyEntrance(key = "ttDetail-${sel.start}-${sel.subjectAbbrev}")
    ) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(sel.subjectName.ifEmpty { sel.title }, fontFamily = Baloo2, fontWeight = FontWeight.Bold, fontSize = 20.sp, modifier = Modifier.weight(1f))
                IconButton(onClick = { onIntent(TimetableIntent.SelectLesson(null)) }) {
                    Icon(Icons.Rounded.Close, "Zavřít")
                }
            }
            val change = sel.changeKind
            if (change != TimetableChange.None) {
                val (pillBg, pillFg) = when (change) {
                    TimetableChange.Substitution -> colors.subst to colors.substFlag
                    TimetableChange.Removed, TimetableChange.Cancelled -> colors.goneFlag to colors.goneFlagOn
                    else -> colors.added to colors.dayOffText
                }
                Row(
                    Modifier.background(pillBg, RoundedCornerShape(50)).padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(changeIcon(change), null, Modifier.size(15.dp), tint = pillFg)
                    Text(sel.changeInfo ?: change.label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = pillFg)
                }
            }
            val start = sel.startTime
            val rows = listOfNotNull(
                "Kdy" to ((start?.toLocalDate()?.let { if (permanent) weekdayName(it) else weekdayName(it) + " " + it.format(dayMonth) } ?: "") +
                    ", " + hourLabel(sel) + (sel.cycleName?.let { ", $it" } ?: "")),
                sel.teacher?.let { "Vyučující" to it },
                sel.room?.let { "Učebna" to it },
                (sel.groupFullName ?: sel.group)?.let { "Skupina" to it },
                sel.theme?.let { "Téma" to it }
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                rows.forEach { (k, v) ->
                    Row {
                        Text(k, fontSize = 14.sp, color = scheme.onSurfaceVariant, modifier = Modifier.width(86.dp))
                        Text(v, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    }
                }
            }
            val end = sel.endTime
            if (!permanent && start != null && end != null) {
                TimetableEvents.during(eventsFor(start.toLocalDate()), start, end)
                    .filter { TimetableEvents.belongsTo(it, sel, families) }
                    .forEach { e -> LessonEventCard(e) { onOpenEvent(e) } }
            }
        }
    }
}

private val eventDateTime = DateTimeFormatter.ofPattern("d. M. H:mm")

/** When an event runs: "8:00–9:40" on one day, otherwise dates too; "celý den" for all-day events. */
private fun eventWhen(e: Event): String {
    val zone = ZoneId.systemDefault()
    val s = e.getStartDateSafe().toInstant().atZone(zone).toLocalDateTime()
    val en = e.endDate?.toInstant()?.atZone(zone)?.toLocalDateTime()?.takeIf { it.isAfter(s) }
    if (e.isAllDaySafe()) {
        val last = en?.toLocalDate()?.takeIf { it != s.toLocalDate() }
        return "celý den" + (last?.let { " · do " + weekdayName(it, TextStyle.SHORT) + " " + it.format(dayMonth) } ?: "")
    }
    return when {
        en == null -> s.format(hm)
        en.toLocalDate() == s.toLocalDate() -> s.format(hm) + "–" + en.format(hm)
        else -> s.format(eventDateTime) + " – " + en.format(eventDateTime)
    }
}

/**
 * A calendar event inside the selected lesson's detail, with everything that matters at a glance (type, time,
 * who it is for, place, description, themes, author); tapping it opens the event's own detail.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LessonEventCard(e: Event, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val (bg, fg) = eventColors(e)
    val accent = runCatching { Color(android.graphics.Color.parseColor(e.color ?: "")) }.getOrDefault(scheme.primary)
    val shape = RoundedCornerShape(CardRadius)
    Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min)
            .cozyPress(0.98f)
            .clip(shape)
            .background(bg)
            .clickable(onClickLabel = "Otevřít detail události", onClick = onClick)
    ) {
        Box(Modifier.width(5.dp).fillMaxHeight().background(accent))
        Column(Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(e.getTitleSafe(), fontFamily = Baloo2, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 19.sp, color = fg)
            Text(
                listOfNotNull(
                    e.eventType?.label,
                    eventWhen(e),
                    when (e.eventScope) {
                        com.tobiso.tobisoappnative.model.EventScope.Class -> e.className?.let { "třída $it" } ?: "třída"
                        com.tobiso.tobisoappnative.model.EventScope.Group -> e.groupName?.let { "skupina $it" } ?: "skupina"
                        com.tobiso.tobisoappnative.model.EventScope.Personal -> "osobní"
                        else -> null
                    },
                    "místní".takeIf { e.isLocalSafe() }
                ).joinToString(" · "),
                fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = fg.copy(alpha = 0.85f)
            )
            e.location?.takeIf { it.isNotBlank() }?.let {
                Text("Místo: $it", fontSize = 13.sp, color = scheme.onSurface)
            }
            e.description?.takeIf { it.isNotBlank() }?.let {
                Text(it, fontSize = 13.sp, lineHeight = 17.sp, color = scheme.onSurface)
            }
            if (e.themes.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 2.dp)) {
                    e.themes.forEach { t ->
                        Text(
                            t.name, fontSize = 12.sp, color = fg,
                            modifier = Modifier.background(scheme.surface.copy(alpha = 0.6f), RoundedCornerShape(50)).padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            val footer = listOfNotNull(e.createdByName?.let { "Přidal(a) $it" }, "V Bakalářích".takeIf { e.isInBakalari })
            if (footer.isNotEmpty()) {
                Text(footer.joinToString(" · "), fontSize = 12.sp, color = scheme.onSurfaceVariant)
            }
        }
        Icon(
            Icons.AutoMirrored.Rounded.KeyboardArrowRight, null,
            Modifier.align(Alignment.CenterVertically).padding(end = 8.dp).size(22.dp),
            tint = fg.copy(alpha = 0.7f)
        )
    }
}

/** "Změny v rozvrhu": the week's changes in one list; tapping one opens its detail. */
@Composable
private fun ChangesCard(changes: List<TimetableLesson>, schoolEvents: List<TimetableDayEvent>, onIntent: (TimetableIntent) -> Unit) {
    val colors = ttColors()
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().cozyEntrance(key = "ttChanges", index = 2), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Změny v rozvrhu", fontFamily = Baloo2, fontWeight = FontWeight.Bold, fontSize = 20.sp)
        if (changes.isEmpty() && schoolEvents.isEmpty()) NoteText("Tento týden žádné změny.")
        schoolEvents.forEach { e ->
            Surface(shape = RoundedCornerShape(CardRadius), color = scheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    IconCircle(Icons.Rounded.School, size = 36.dp, background = colors.school, tint = colors.schoolText)
                    Column(Modifier.weight(1f)) {
                        Text(
                            listOfNotNull(
                                e.startTime?.let { weekdayName(it.toLocalDate(), TextStyle.SHORT) + " " + it.format(dayMonth) },
                                listOfNotNull(e.startTime?.format(hm), e.endTime?.format(hm)).joinToString("–")
                            ).joinToString(" · "),
                            fontSize = 12.sp, color = scheme.onSurfaceVariant
                        )
                        Text(
                            buildAnnotatedString {
                                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("Školní akce") }
                                append(" — ${e.name}")
                            },
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }
        changes.forEach { l ->
            val change = l.changeKind
            val (iconBg, iconFg) = when (change) {
                TimetableChange.Substitution -> colors.subst to colors.substFlag
                TimetableChange.Removed, TimetableChange.Cancelled -> colors.goneFlag to colors.goneFlagOn
                else -> colors.added to colors.dayOffText
            }
            Surface(
                shape = RoundedCornerShape(CardRadius),
                color = scheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth().cozyPress(0.98f).clip(RoundedCornerShape(CardRadius)).clickable { onIntent(TimetableIntent.SelectLesson(l)) }
            ) {
                Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    IconCircle(changeIcon(change), size = 36.dp, background = iconBg, tint = iconFg)
                    Column(Modifier.weight(1f)) {
                        Text(
                            listOfNotNull(l.startTime?.let { weekdayName(it.toLocalDate(), TextStyle.SHORT) + " " + it.format(dayMonth) }, hourLabel(l).takeIf { it.isNotEmpty() })
                                .joinToString(" · "),
                            fontSize = 12.sp, color = scheme.onSurfaceVariant
                        )
                        Text(
                            buildAnnotatedString {
                                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                                    append(change.label + if (l.subjectAbbrev.isNotEmpty()) " ${l.subjectAbbrev}" else "")
                                }
                                l.changeInfo?.let { append(" — $it") }
                            },
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }
    }
}

/** Grid-shaped skeleton while the timetable loads. */
@Composable
private fun TimetableLoading() {
    Column(verticalArrangement = Arrangement.spacedBy(Gap)) {
        repeat(5) { i ->
            Row(Modifier.cozyEntrance(key = "ttSkeleton$i", index = i), horizontalArrangement = Arrangement.spacedBy(Gap)) {
                Column(Modifier.width(DayHeadWidth).padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    CozySkeleton(Modifier.width(32.dp).height(16.dp))
                    CozySkeleton(Modifier.width(40.dp).height(10.dp))
                }
                repeat(3) { CozySkeleton(Modifier.width(CellWidth).height(RowMinHeight), RoundedCornerShape(CardRadius)) }
            }
        }
        CozyLoading(label = "Načítám rozvrh…")
    }
}

@Composable
private fun TimetableError(message: String, onRetry: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = Modifier.fillMaxWidth().cozyEntrance(key = "ttError")
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Rounded.ErrorOutline, null, tint = MaterialTheme.colorScheme.onErrorContainer)
                Text(message, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodyMedium)
            }
            Button(onClick = onRetry) {
                Icon(Icons.Rounded.Refresh, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Zkusit znovu")
            }
        }
    }
}

@Composable
private fun TimetableNotice(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth().cozyEntrance(key = "ttNotice-$text")
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconCircle(icon, size = 40.dp)
            Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
