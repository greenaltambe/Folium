package com.greenaltambe.folium.ui.reader.components

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.ArrowBackIosNew
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.TextDecrease
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.TextIncrease
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FlexibleBottomAppBar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import com.greenaltambe.folium.data.preferences.ReaderFonts

/**
 * The reader's bottom bar: chapter navigation, font size, font family and theme.
 * It is stateless apart from whether the font menu is open.
 *
 * @param currentFontFamily the selected font's css name, or null for the publisher's default
 */
@Composable
fun ReaderScreenBottomBar(
    hasPrevChapter: Boolean,
    hasNextChapter: Boolean,
    currentFontFamily: String?,
    onPrevButtonClicked: () -> Unit,
    onNextButtonClicked: () -> Unit,
    onDecreaseFontClicked: () -> Unit,
    onIncreaseFontClicked: () -> Unit,
    onFontFamilySelected: (String?) -> Unit,
    onToggleThemeClicked: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var fontMenuExpanded by remember { mutableStateOf(false) }

    BottomAppBar(
        modifier = modifier,
        actions = {
            IconButton(
                onClick = onPrevButtonClicked,
                enabled = hasPrevChapter,
            ) {
                Icon(
                    imageVector = Icons.Default.ArrowBackIosNew,
                    contentDescription = "Prev Chapter",
                )
            }

            IconButton(
                onClick = onNextButtonClicked,
                enabled = hasNextChapter,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
                    contentDescription = "Next Chapter",
                )
            }

            IconButton(onClick = onDecreaseFontClicked) {
                Icon(
                    imageVector = Icons.Default.TextDecrease,
                    contentDescription = "Decrease Font Size",
                )
            }

            IconButton(onClick = onIncreaseFontClicked) {
                Icon(
                    imageVector = Icons.Default.TextIncrease,
                    contentDescription = "Increase Font Size",
                )
            }

            // Font picker: a button that opens a dropdown of the bundled fonts
            Box {
                IconButton(onClick = { fontMenuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Default.TextFields,
                        contentDescription = "Change Font",
                    )
                }

                DropdownMenu(
                    expanded = fontMenuExpanded,
                    onDismissRequest = { fontMenuExpanded = false },
                ) {
                    // null = keep the font the book itself specifies
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "Publisher default",
                                fontWeight = if (currentFontFamily == null) FontWeight.Bold else FontWeight.Normal,
                            )
                        },
                        onClick = {
                            fontMenuExpanded = false
                            onFontFamilySelected(null)
                        },
                    )

                    ReaderFonts.all.forEach { font ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = font.cssName,
                                    fontWeight = if (font.cssName == currentFontFamily) FontWeight.Bold else FontWeight.Normal,
                                )
                            },
                            onClick = {
                                fontMenuExpanded = false
                                onFontFamilySelected(font.cssName)
                            },
                        )
                    }
                }
            }

            IconButton(onClick = onToggleThemeClicked) {
                Icon(
                    imageVector = Icons.Default.ColorLens,
                    contentDescription = "Toggle Theme",
                )
            }
        }
    )
}
