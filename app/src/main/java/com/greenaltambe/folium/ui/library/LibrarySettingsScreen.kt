package com.greenaltambe.folium.ui.library

import com.greenaltambe.folium.ui.library.components.BackupSetting
import com.greenaltambe.folium.ui.library.components.DuplicatesSetting
import com.greenaltambe.folium.ui.library.components.MissingBooksSetting
import com.greenaltambe.folium.ui.library.components.RemovedBooksSetting
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.greenaltambe.folium.ui.library.components.AppColorsSetting

/** The app's own settings; folders have their own page. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibrarySettingsScreen(
    navigationBar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                expandedHeight = 52.dp,
                title = { Text("Settings", style = MaterialTheme.typography.titleMedium) },
            )
        },
        bottomBar = navigationBar,
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = paddingValues.calculateTopPadding())
                .verticalScroll(rememberScrollState())
                .padding(bottom = paddingValues.calculateBottomPadding())
        ) {
            AppColorsSetting()
            MissingBooksSetting()
            DuplicatesSetting()
            RemovedBooksSetting()
            BackupSetting()
        }
    }
}
