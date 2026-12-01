package com.greenaltambe.folium.ui.library

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.greenaltambe.folium.ui.library.components.LibraryTopBar
import com.greenaltambe.folium.ui.library.components.LibraryList

@Composable
fun LibraryScreen(onBookClick: (String) -> Unit, onSettingsButtonClicked: () -> Unit,modifier: Modifier = Modifier, viewModel: LibraryViewModel = viewModel(factory = LibraryViewModel.Factory)) {
    val uiState = viewModel.uiState

    Scaffold(
        modifier = modifier,
        topBar = {
            LibraryTopBar(
                onClickHamburgerMenu = onSettingsButtonClicked
            )
        }
    ) {
        paddingValues ->
        Box (
            modifier = modifier.padding(paddingValues)
        ) {
            when (uiState) {
                is LibraryUiState.Loading -> CircularProgressIndicator()
                is LibraryUiState.Error -> Text(
                    text = "Error, Failed to fetch library"
                )
                is LibraryUiState.Success -> LibraryList(items = uiState.library, onBookClick = onBookClick)
            }
        }
    }
}