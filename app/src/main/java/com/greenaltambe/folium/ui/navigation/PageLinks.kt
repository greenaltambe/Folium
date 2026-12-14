package com.greenaltambe.folium.ui.navigation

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

/** The two ways the Library tab shows the books. */
enum class LibraryView(val label: String, val icon: ImageVector, val chosenIcon: ImageVector) {
    BOOKS("Library", Ph.Books, Ph.BooksFill),
    FOLDERS("Folders", Ph.Folder, Ph.FolderFill),
}

val LocalShowView = compositionLocalOf<(LibraryView) -> Unit> { {} }

/**
 * The choice between all books and folders, hung from the name of either, with [current] marked.
 * [offset] brings its edge into line with the pill's, wherever in the pill it hangs from.
 */
@Composable
internal fun FoldersSwitch(
    open: Boolean, current: LibraryView, offset: Dp, onDismiss: () -> Unit,
) {
    val show = LocalShowView.current
    DropdownMenu(
        expanded = open,
        onDismissRequest = onDismiss,
        offset = DpOffset(offset, 8.dp),
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        shadowElevation = 8.dp,
        modifier = Modifier.widthIn(min = 208.dp).padding(horizontal = 8.dp),
    ) {
        LibraryView.entries.forEach { view ->
            val chosen = view == current
            Surface(
                selected = chosen,
                onClick = {
                    onDismiss()
                    if (!chosen) show(view)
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
                    Icon(
                        if (chosen) view.chosenIcon else view.icon, contentDescription = null,
                        Modifier.size(22.dp),
                    )
                    Text(
                        view.label, style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f),
                    )
                    if (chosen) Icon(Ph.Check, contentDescription = null, Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
internal fun SettingsButton() {
    val show = LocalShowPage.current
    BouncyToolbarButton(Ph.Gear, "Settings", { show(Page.SETTINGS) }, compact = true)
}
