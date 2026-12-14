package com.greenaltambe.folium.ui.navigation

import androidx.compose.material3.HorizontalDivider
import com.greenaltambe.folium.data.preferences.Place
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.greenaltambe.folium.ui.icons.Ph
import com.greenaltambe.folium.ui.reader.components.BouncyToolbarButton

/** The way to a page, for the headers: not every page has a button in the bar. */
val LocalShowPage = compositionLocalOf<(Page) -> Unit> { {} }

/** Where each page stands until it is moved. */
val DEFAULT_PLACES = mapOf(
    Page.FOLDERS to Place.MENU, Page.DISCOVER to Place.BAR, Page.JOURNAL to Place.BAR,
    Page.STATISTICS to Place.MENU,
)

/** What the Library's name offers, the Library itself first; empty when there is no choice. */
val LocalMenuPages = compositionLocalOf<List<Page>> { emptyList() }

/** One line of a pill's menu. */
class PillChoice(
    val label: String,
    val icon: ImageVector,
    val chosen: Boolean = false,
    val divided: Boolean = false, // a line above, where another kind of choice begins
    val onClick: () -> Unit,
)

/**
 * The menu that hangs from a pill, with what is in use marked. [offset] brings its edge into
 * line with the pill's, wherever in the pill it hangs from.
 */
@Composable
internal fun PillMenu(open: Boolean, offset: Dp, onDismiss: () -> Unit, choices: List<PillChoice>) {
    DropdownMenu(
        expanded = open,
        onDismissRequest = onDismiss,
        offset = DpOffset(offset, 8.dp),
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        shadowElevation = 8.dp,
        modifier = Modifier.widthIn(min = 208.dp, max = 300.dp).padding(horizontal = 8.dp),
    ) {
        choices.forEach { choice ->
            val chosen = choice.chosen
            if (choice.divided) HorizontalDivider(Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            Surface(
                selected = chosen,
                onClick = {
                    onDismiss()
                    choice.onClick()
                },
                shape = CircleShape,
                color = if (chosen) MaterialTheme.colorScheme.secondaryContainer
                else Color.Transparent,
                contentColor = if (chosen) MaterialTheme.colorScheme.onSecondaryContainer
                else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .heightIn(min = 52.dp)
                        .padding(horizontal = 16.dp),
                ) {
                    Icon(choice.icon, contentDescription = null, Modifier.size(22.dp))
                    Text(
                        choice.label, style = MaterialTheme.typography.titleSmall,
                        maxLines = 2,
                        modifier = Modifier.weight(1f),
                    )
                    if (chosen) Icon(Ph.Check, contentDescription = null, Modifier.size(18.dp))
                }
            }
        }
    }
}

/** The menu under the name of the books or the folders, whichever [current] is in view. */
@Composable
internal fun PagesMenu(open: Boolean, current: Page, offset: Dp, onDismiss: () -> Unit) {
    val show = LocalShowPage.current
    PillMenu(
        open, offset, onDismiss,
        LocalMenuPages.current.map { page ->
            val chosen = page == current
            PillChoice(page.label, if (chosen) page.chosenIcon else page.icon, chosen) {
                if (!chosen) show(page)
            }
        },
    )
}

@Composable
internal fun SettingsButton() {
    val show = LocalShowPage.current
    BouncyToolbarButton(Ph.Gear, "Settings", { show(Page.SETTINGS) }, compact = true)
}
