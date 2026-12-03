package com.greenaltambe.folium.ui.library.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

@Composable
fun ScanAllDirectoriesSetting(onScanClicked: () -> Unit, isScanning: Boolean, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth()
    ) {
        Text(
            text = "Storage",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
        ListItem(
            headlineContent = { Text("Scan all directories") },
            supportingContent = {
                if(isScanning) {
                    Text("Scanning in progress...")
                } else {
                    Text("Scan all the directories for books")
                }
            },
            leadingContent = {
                val rotation = remember {
                    Animatable(0f)
                }
                // Animate the icon rotation
                // Launched effect is used to trigger the animation when isScanning changes
                LaunchedEffect(isScanning) {
                    if (isScanning) {
                        rotation.animateTo(
                            targetValue =360f,
                            animationSpec = infiniteRepeatable(tween(1000, easing = LinearEasing))
                        )
                    } else {
                        rotation.snapTo(0f)
                    }
                }

                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = null,
                    modifier = Modifier.graphicsLayer { rotationZ = rotation.value }
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    onScanClicked()
                }
        )
    }
}