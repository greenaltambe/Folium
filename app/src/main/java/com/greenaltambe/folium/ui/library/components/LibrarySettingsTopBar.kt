package com.greenaltambe.folium.ui.library.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.greenaltambe.folium.ui.reader.components.BouncyToolbarButton

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibrarySettingsTopBar(onBackButtonClicked: () -> Unit, modifier: Modifier = Modifier) {
    TopAppBar(
        modifier = modifier,
        navigationIcon = {
            Box(Modifier.padding(start = 8.dp, end = 4.dp)) {
                BouncyToolbarButton(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    onClick = onBackButtonClicked,
                )
            }
        },
        title = {
            Text(
                text = "Settings"
            )
        }
    )
}