package com.greenaltambe.folium.ui.reader.components

import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Timelapse
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.material.icons.filled.Battery1Bar
import androidx.compose.material.icons.filled.Battery2Bar
import androidx.compose.material.icons.filled.Battery3Bar
import androidx.compose.material.icons.filled.Battery4Bar
import androidx.compose.material.icons.filled.Battery6Bar
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DonutLarge
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import java.io.File
import com.greenaltambe.folium.data.preferences.ReaderFonts
import androidx.compose.ui.text.font.FontFamily
import android.graphics.Typeface
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.text.format.DateFormat
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.greenaltambe.folium.data.preferences.StatusAction
import com.greenaltambe.folium.data.preferences.StatusBarPreferences
import com.greenaltambe.folium.data.preferences.StatusClock
import com.greenaltambe.folium.data.preferences.StatusItem
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val SlotInset = 10.dp

private val BorderWidth = 1.dp

private val BandShape = RoundedCornerShape(12.dp) // of the band, when it is not edge to edge

/** What the status bar can say about the book; null while it is not known yet. */
data class StatusInfo(
    val title: String,
    val chapter: String?,
    val bookFraction: Float?,
    val chapterFraction: Float?,
    val screen: Int?, // in this chapter, from 1
    val screens: Int?,
    val bookPage: String, // "12 / 340"; empty when there is nothing to say
    val chapterTimeLeft: String = "", // "12 min"
    val bookTimeLeft: String = "",
    val bookFont: String?, // null = the publisher's own
    val bookBold: Boolean,
    val bookItalic: Boolean,
    val bookUnderline: Boolean,
    val bookShadow: Boolean,
)

/** The picture that stands for an item, on the bar and where it is chosen. */
internal fun iconOf(item: StatusItem): ImageVector = when (item) {
    StatusItem.NONE -> Icons.Default.Block
    StatusItem.CHAPTER -> Icons.Default.Bookmark
    StatusItem.TITLE -> Icons.Default.Book
    StatusItem.BOOK_PERCENT -> Icons.AutoMirrored.Filled.MenuBook
    StatusItem.CHAPTER_PERCENT -> Icons.Default.DonutLarge
    StatusItem.CHAPTER_SCREEN -> Icons.Default.Description
    StatusItem.BOOK_PAGE -> Icons.Default.AutoStories
    StatusItem.TIME_LEFT_CHAPTER -> Icons.Default.HourglassBottom
    StatusItem.TIME_LEFT_BOOK -> Icons.Default.Timelapse
    StatusItem.TIME -> Icons.Default.Schedule
    StatusItem.BATTERY, StatusItem.BATTERY_TIME -> Icons.Default.BatteryFull
}

// emptier as the charge drops
private fun batteryIcon(percent: Int) = when {
    percent >= 90 -> Icons.Default.BatteryFull
    percent >= 70 -> Icons.Default.Battery6Bar
    percent >= 50 -> Icons.Default.Battery4Bar
    percent >= 30 -> Icons.Default.Battery3Bar
    percent >= 15 -> Icons.Default.Battery2Bar
    else -> Icons.Default.Battery1Bar
}

/** The fixed colours offered after the two page-text ones. */
internal val statusColors = listOf(
    Color(0xFF4A90D9), Color(0xFF4CAF7A), Color(0xFFD99A2B), Color(0xFFD9645C),
)

/**
 * A bundled or added font by name, for use outside the page. Null (the phone's font) if there is
 * no such font, or it cannot be read.
 */
@Composable
internal fun rememberReaderFontFamily(name: String?): FontFamily? {
    val context = LocalContext.current
    val font = ReaderFonts.find(name)
    return remember(font) {
        // the upright face; a family's first file may be its italic
        val face = font?.faces?.firstOrNull { it.style == "normal" } ?: font?.faces?.firstOrNull()
            ?: return@remember null
        runCatching {
            val typeface = if (face.imported) {
                Typeface.createFromFile(File(File(context.filesDir, "fonts"), face.path))
            } else {
                Typeface.createFromAsset(context.assets, face.path)
            }
            FontFamily(typeface)
        }.getOrNull()
    }
}

/** How tall the bar is, so the page can keep that much room for it. */
@Composable
internal fun statusBarHeight(settings: StatusBarPreferences): Dp {
    val text = with(LocalDensity.current) { (settings.textSize * 1.5f).sp.toDp() }
    return text + (settings.padding * 2).dp
}

/** Three places that each show one thing and can be tapped or held. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ReaderStatusBar(
    settings: StatusBarPreferences,
    info: StatusInfo,
    textColor: Color, // the page's own text colour
    onAction: (StatusAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var battery by remember { mutableIntStateOf(-1) }
    // the system says when the minute or the charge changes
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                now = System.currentTimeMillis()
                if (intent.action == Intent.ACTION_BATTERY_CHANGED) battery = percentOf(intent)
            }
        }
        val filter = IntentFilter(Intent.ACTION_TIME_TICK).apply {
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_BATTERY_CHANGED)
        }
        // the last battery report is handed back straight away
        ContextCompat.registerReceiver(
            context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED
        )?.let { battery = percentOf(it) }
        onDispose { context.unregisterReceiver(receiver) }
    }

    val twelveHour = when (settings.clock) {
        StatusClock.PHONE -> !DateFormat.is24HourFormat(context)
        StatusClock.H12 -> true
        StatusClock.H24 -> false
    }
    val time = SimpleDateFormat(if (twelveHour) "h:mm a" else "HH:mm", Locale.getDefault())
        .format(Date(now))
    val charge = if (battery < 0) "" else "$battery%"

    // what an item says, as picture and text pairs; nothing while it is not known
    fun partsOf(item: StatusItem): List<Pair<ImageVector, String>> {
        val parts = when (item) {
            StatusItem.NONE -> emptyList()
            StatusItem.CHAPTER -> listOf(iconOf(item) to info.chapter.orEmpty())
            StatusItem.TITLE -> listOf(iconOf(item) to info.title)
            StatusItem.BOOK_PERCENT -> listOf(
                iconOf(item) to info.bookFraction?.let { "%.1f%%".format(it * 100) }.orEmpty()
            )
            StatusItem.CHAPTER_PERCENT -> listOf(
                iconOf(item) to info.chapterFraction?.let { "%.0f%%".format(it * 100) }.orEmpty()
            )
            StatusItem.CHAPTER_SCREEN -> listOf(
                iconOf(item) to
                        if (info.screen != null) "${info.screen} / ${info.screens}" else ""
            )
            StatusItem.BOOK_PAGE -> listOf(iconOf(item) to info.bookPage)
            StatusItem.TIME_LEFT_CHAPTER -> listOf(iconOf(item) to info.chapterTimeLeft)
            StatusItem.TIME_LEFT_BOOK -> listOf(iconOf(item) to info.bookTimeLeft)
            StatusItem.TIME -> listOf(iconOf(item) to time)
            StatusItem.BATTERY -> listOf(batteryIcon(battery) to charge)
            StatusItem.BATTERY_TIME -> listOf(
                batteryIcon(battery) to charge,
                iconOf(StatusItem.TIME) to time,
            )
        }
        return parts.filter { it.second.isNotEmpty() }
    }

    val solid = when {
        settings.matchBook -> textColor
        settings.color == 0 -> textColor.copy(alpha = 0.65f)
        settings.color == 1 -> textColor
        settings.color == StatusBarPreferences.CUSTOM_TEXT -> Color(settings.customColor)
        else -> statusColors.getOrElse(settings.color - 2) { textColor }
    }
    val color = solid.faded(settings.textFade)
    val family = rememberReaderFontFamily(
        when (if (settings.matchBook) StatusBarPreferences.BOOK_FONT else settings.font) {
            StatusBarPreferences.PHONE_FONT -> null
            StatusBarPreferences.BOOK_FONT -> info.bookFont
            else -> settings.font
        }
    )
    val style = MaterialTheme.typography.labelMedium.copy(
        fontFamily = family,
        fontSize = settings.textSize.sp,
        lineHeight = (settings.textSize * 1.5f).sp,
        fontWeight = if (if (settings.matchBook) info.bookBold else settings.bold) FontWeight.Bold
        else FontWeight.Normal,
        fontStyle = if (settings.matchBook && info.bookItalic) FontStyle.Italic else FontStyle.Normal,
        textDecoration = if (settings.matchBook && info.bookUnderline) TextDecoration.Underline
        else null,
        shadow = if (settings.matchBook && info.bookShadow) {
            Shadow(color.copy(alpha = color.alpha * 0.4f), Offset(1f, 2f), blurRadius = 4f)
        } else null,
    )

    val iconSize = with(LocalDensity.current) { (settings.textSize * 1.15f).sp.toDp() }

    // names can be long and take what room is left; numbers only take what they need
    val long = settings.slots.map { it.item == StatusItem.CHAPTER || it.item == StatusItem.TITLE }
    val middleEmpty = settings.slots[1].item == StatusItem.NONE

    @Composable
    fun RowScope.Slot(index: Int, align: Alignment, modifier: Modifier) {
        val slot = settings.slots[index]
        Box(
            contentAlignment = align,
            modifier = modifier
                .fillMaxHeight()
                // a pill, so the press highlight has round ends
                .padding(vertical = 2.dp)
                .clip(CircleShape)
                .combinedClickable(
                    onClickLabel = slot.tap.label,
                    onLongClickLabel = slot.hold.label,
                    onLongClick = { onAction(slot.hold) },
                    onClick = { onAction(slot.tap) },
                )
                // keeps the text clear of the round ends
                .padding(horizontal = SlotInset),
        ) {
            val parts = partsOf(slot.item)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                parts.forEachIndexed { part, (icon, text) ->
                    // without pictures, a dot keeps two things apart
                    if (part > 0) {
                        if (slot.icon) Spacer(Modifier.width(4.dp))
                        else Text("·", style = style, color = color)
                    }
                    if (slot.icon) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = color,
                            modifier = Modifier.size(iconSize),
                        )
                    }
                    Text(
                        text = text,
                        style = style,
                        color = color,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        // a long name gives way, so its picture stays
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(statusBarHeight(settings)),
    ) {
        if (settings.tinted) {
            val band = when (settings.bandColor) {
                0 -> textColor
                StatusBarPreferences.CUSTOM_BAND -> Color(settings.bandCustomColor)
                else -> statusColors.getOrElse(settings.bandColor - 1) { textColor }
            }
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .then(
                        if (settings.bandRounded) {
                            Modifier
                                .padding(horizontal = 8.dp)
                                .clip(BandShape)
                        } else Modifier
                    )
                    .background(band.copy(alpha = settings.bandStrength.coerceIn(0, 100) / 100f))
                    .then(
                        if (!settings.bandBorder) Modifier else {
                            val line = when (settings.borderColor) {
                                // softened, as the page's full text colour is a heavy line
                                0 -> textColor.copy(alpha = 0.5f)
                                StatusBarPreferences.CUSTOM_BAND -> Color(settings.borderCustomColor)
                                else -> statusColors.getOrElse(settings.borderColor - 1) { textColor }
                            }
                            val edge = line.faded(settings.borderFade)
                            // all round a rounded band; edge to edge has no sides to draw,
                            // only the screen's own
                            if (settings.bandRounded) Modifier.border(BorderWidth, edge, BandShape)
                            else Modifier.drawBehind {
                                val width = BorderWidth.toPx()
                                listOf(width / 2, size.height - width / 2).forEach { y ->
                                    drawLine(edge, Offset(0f, y), Offset(size.width, y), width)
                                }
                            }
                        }
                    ),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = (settings.sideMargin.dp - SlotInset).coerceAtLeast(0.dp)),
        ) {
            val short = Modifier.widthIn(min = 48.dp)
            when {
                // the middle stays an empty place to tap, and names get its room
                middleEmpty -> {
                    Slot(0, Alignment.CenterStart, if (long[0] || !long[2]) Modifier.weight(1f) else short)
                    Slot(1, Alignment.Center, Modifier.width(64.dp))
                    Slot(2, Alignment.CenterEnd, if (long[2]) Modifier.weight(1f) else short)
                }

                long[1] -> {
                    Slot(0, Alignment.CenterStart, short.widthIn(max = 112.dp))
                    Slot(1, Alignment.Center, Modifier.weight(1f).padding(horizontal = 8.dp))
                    Slot(2, Alignment.CenterEnd, short.widthIn(max = 112.dp))
                }

                // equal sides keep the middle in the middle
                else -> {
                    Slot(0, Alignment.CenterStart, Modifier.weight(1f))
                    Slot(1, Alignment.Center, short.padding(horizontal = 8.dp))
                    Slot(2, Alignment.CenterEnd, Modifier.weight(1f))
                }
            }
        }
        if (settings.progressLine) {
            val fraction = info.bookFraction?.coerceIn(0f, 1f) ?: 0f
            val edge = if (settings.atTop) Alignment.TopStart else Alignment.BottomStart
            // along the screen side's edge, of the screen or of a rounded band, over a faint track.
            // A rounded band's corners cut the ends of the line, so it follows their curve.
            val rounded = settings.tinted && settings.bandRounded
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .then(
                        if (rounded) {
                            Modifier
                                .padding(horizontal = 8.dp)
                                .clip(BandShape)
                        } else Modifier
                    ),
            ) {
                Box(
                    modifier = Modifier
                        .align(edge)
                        .fillMaxWidth()
                        .height(settings.progressThickness.dp)
                        .background(solid.faded(settings.lineFade).let { it.copy(it.alpha * 0.2f) }),
                ) {
                    Box(
                        modifier = Modifier
                            // early in a long book the true length would be too thin to see,
                            // or be lost in a corner
                            .widthIn(min = if (rounded) 16.dp else 6.dp)
                            .fillMaxWidth(fraction)
                            .fillMaxHeight()
                            .background(solid.faded(settings.lineFade)),
                    )
                }
            }
        }
    }
}

// see-through by this many percent, on top of what the colour already is
private fun Color.faded(percent: Int) = copy(alpha = alpha * (100 - percent.coerceIn(0, 90)) / 100f)

private fun percentOf(intent: Intent): Int {
    val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
    val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
    return if (level < 0 || scale <= 0) -1 else level * 100 / scale
}
