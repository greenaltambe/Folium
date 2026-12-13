package com.greenaltambe.folium.ui.library.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.greenaltambe.folium.FoliumApplication
import com.greenaltambe.folium.ui.reader.components.SlidingTabs
import kotlinx.coroutines.launch

/** Which colours the app wears: those of its icon, or none. */
@Composable
fun AppColorsSetting(modifier: Modifier = Modifier) {
    val preferences = (LocalContext.current.applicationContext as FoliumApplication)
        .container.readerPreferencesRepository
    val monochrome by remember(preferences) { preferences.monochromeFlow }.collectAsState(false)
    val scope = rememberCoroutineScope()

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = "App colours",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        Column(Modifier.padding(horizontal = 16.dp)) {
            SlidingTabs(
                titles = listOf("Folium", "Monochrome"),
                selected = if (monochrome) 1 else 0,
                onSelected = { scope.launch { preferences.setMonochrome(it == 1) } },
            )
        }
    }
}
