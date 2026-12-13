package com.greenaltambe.folium.ui.library.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.greenaltambe.folium.R

/**
 * Top bar for the library screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryTopBar(
    asList: Boolean?,
    onShowAsList: (Boolean) -> Unit,
    onClickHamburgerMenu: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TopAppBar(
        modifier = modifier,
        navigationIcon = {
            Image(
                painter = painterResource(R.drawable.ic_launcher_foreground),
                contentDescription = stringResource(R.string.folium_app_name),
                modifier = Modifier.size(60.dp)
            )
        },
        title = {
            Text(text = stringResource(R.string.folium_app_name))
        },
        actions = {
            if (asList != null) {
                // shows the other layout, the one a tap would give
                IconButton(onClick = { onShowAsList(!asList) }) {
                    Icon(
                        imageVector = if (asList) Icons.Default.GridView
                        else Icons.AutoMirrored.Filled.ViewList,
                        contentDescription = if (asList) "Show as bookshelf" else "Show as list",
                    )
                }
            }
            IconButton(
                onClick = onClickHamburgerMenu
            ) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = stringResource(R.string.settings),
                )
            }
        }
    )
}