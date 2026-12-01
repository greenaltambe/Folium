package com.greenaltambe.folium.ui.library

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.greenaltambe.folium.FoliumApplication
import com.greenaltambe.folium.data.db.ScanDirectory
import com.greenaltambe.folium.data.db.ScanDirectoryRepository
import kotlinx.coroutines.launch

sealed class LibrarySettingsUiState {
    object Loading: LibrarySettingsUiState()
    data class Success(val scanDirectoryList: List<ScanDirectory>): LibrarySettingsUiState()
    data class Error(val exception: Throwable): LibrarySettingsUiState()
}

class LibrarySettingsViewModel (
    private val scanDirectoryRepository: ScanDirectoryRepository
) : ViewModel() {
    private var _uiState by mutableStateOf<LibrarySettingsUiState>(LibrarySettingsUiState.Loading)
    val uiState: LibrarySettingsUiState
        get() = _uiState

    companion object {
        val Factory : ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as FoliumApplication).container
                LibrarySettingsViewModel(container.scanDirectoryRepository)
            }
        }
    }

    init {
        getScanDirectories()
    }

    fun getScanDirectories() {
        _uiState = LibrarySettingsUiState.Loading
        viewModelScope.launch {
            val scanDirectories = scanDirectoryRepository.getDirectories()
            _uiState = LibrarySettingsUiState.Success(scanDirectories)
        }
    }

    fun addDirectory(selectedUriString: String, selectedFolderName: String) {
        viewModelScope.launch {
            scanDirectoryRepository.addDirectory(
                selectedUriString, selectedFolderName
            )
            getScanDirectories()
        }
    }

    fun removeDirectory(directory: ScanDirectory) {
        viewModelScope.launch {
            scanDirectoryRepository.removeDirectory(directory)
            getScanDirectories()
        }
    }
}
