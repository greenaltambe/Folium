package com.greenaltambe.folium.ui.library

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.greenaltambe.folium.ui.library.components.AppColorsSetting
import com.greenaltambe.folium.ui.library.components.DirectoryList
import com.greenaltambe.folium.ui.library.components.LibrarySettingsTopBar
import com.greenaltambe.folium.ui.library.components.PickFolderSetting
import com.greenaltambe.folium.ui.library.components.ScanAllDirectoriesSetting

@Composable
fun LibrarySettingsScreen(
    onBackClicked: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LibrarySettingsViewModel = viewModel(factory = LibrarySettingsViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle() // Current ui state obtained from viewmodel

    Scaffold(
        modifier = modifier, topBar = {
            LibrarySettingsTopBar(
                onBackButtonClicked = onBackClicked // go back to library screen when library is blocked
            )
        }) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            AppColorsSetting()

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            // The setting list item that shows the button to ask user to pick folder
            PickFolderSetting(
                onFolderPickerClick = { selectedFolderName, selectedUriString ->
                    viewModel.addDirectory(selectedUriString, selectedFolderName)
                })

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            ScanAllDirectoriesSetting(
                onScanClicked = {
                    viewModel.scanAllDirectories()
                },
                isScanning = (uiState as? LibrarySettingsUiState.Success)?.isScanningForBooks ?: false,
                lastScanResult = (uiState as? LibrarySettingsUiState.Success)?.lastScanResult
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            when (uiState) {
                is LibrarySettingsUiState.Loading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }

                is LibrarySettingsUiState.Error -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Could not load scan directories.",
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }

                is LibrarySettingsUiState.Success -> {
                    // The list of scan directories
                    DirectoryList(
                        scanDirectoryList = (uiState as LibrarySettingsUiState.Success).scanDirectoryList,
                        onRemoveDirectoryClicked = { directory ->
                            // Rename to match your ViewModel method (e.g., removeDirectory / deleteDirectory)
                            viewModel.removeDirectory(directory)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                }
            }
        }
    }
}
