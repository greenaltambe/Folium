package com.greenaltambe.folium.ui.library

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.greenaltambe.folium.FoliumApplication
import com.greenaltambe.folium.data.db.DirectoryScannerResult
import com.greenaltambe.folium.data.db.ScanDirectory
import com.greenaltambe.folium.data.db.ScanDirectoryRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

sealed class LibrarySettingsUiState {
    object Loading : LibrarySettingsUiState()
    data class Success(
        val scanDirectoryList: List<ScanDirectory>,
        val isScanningForBooks: Boolean = false,
        val lastScanResult: DirectoryScannerResult? = null,
    ) : LibrarySettingsUiState()

    data class Error(val exception: Throwable) : LibrarySettingsUiState()
}

class LibrarySettingsViewModel(
    private val scanDirectoryRepository: ScanDirectoryRepository
) : ViewModel() {
    private var _uiState = MutableStateFlow<LibrarySettingsUiState>(LibrarySettingsUiState.Loading)
    val uiState: StateFlow<LibrarySettingsUiState> = _uiState.asStateFlow()

    companion object {
        private const val TAG = "LibrarySettingsViewModel"

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as FoliumApplication).container
                LibrarySettingsViewModel(container.scanDirectoryRepository)
            }
        }
    }

    init {
        loadScanDirectories(showLoading = false)
    }

    fun loadScanDirectories(showLoading: Boolean = false) {
        if (showLoading) {
            _uiState.value = LibrarySettingsUiState.Loading
        }

        viewModelScope.launch {
            try {
                val directories = scanDirectoryRepository.getDirectories()
                _uiState.update { currentUiState ->
                    (currentUiState as? LibrarySettingsUiState.Success)
                        ?.copy(scanDirectoryList = directories)
                        ?: LibrarySettingsUiState.Success(scanDirectoryList = directories)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = LibrarySettingsUiState.Error(e)
            }
        }
    }

    fun addDirectory(selectedUriString: String, selectedFolderName: String) {
        viewModelScope.launch {
            try {

                scanDirectoryRepository.addDirectory(
                    selectedUriString, selectedFolderName
                )
                loadScanDirectories()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = LibrarySettingsUiState.Error(e)
                Log.e(TAG, "Could not add directory", e)
            }
        }
    }

    fun removeDirectory(directory: ScanDirectory) {
        viewModelScope.launch {
            try {
                scanDirectoryRepository.removeDirectory(directory)
                loadScanDirectories()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to remove directory: ${directory.displayName}", e)
            }
        }
    }

    fun scanAllDirectories() {
        val currentState = _uiState.value as? LibrarySettingsUiState.Success ?: return
        if (currentState.isScanningForBooks) return

        setScanning(true)

        viewModelScope.launch {
            try {
                val directories = scanDirectoryRepository.getDirectories()
                val results = coroutineScope {
                    directories.map { directory ->
                        async { scanSafely(directory) }
                    }.awaitAll()
                }.filterNotNull()

                val total = DirectoryScannerResult(
                    directoryName = "Total",
                    found = results.sumOf { it.found },
                    failed = results.sumOf { it.failed })

                _uiState.update { currentState ->
                    if (currentState is LibrarySettingsUiState.Success) {
                        currentState.copy(
                            lastScanResult = total
                        )
                    } else {
                        currentState
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to fetch directories for scanning", e)
            } finally {
                setScanning(false)
            }
        }
    }

    fun scanResultSeen() {
        _uiState.update { (it as? LibrarySettingsUiState.Success)?.copy(lastScanResult = null) ?: it }
    }

    private fun setScanning(isScanning: Boolean) {
        _uiState.update { currentState ->
            if (currentState is LibrarySettingsUiState.Success) {
                currentState.copy(isScanningForBooks = isScanning)
            } else {
                currentState
            }
        }
    }

    private suspend fun scanSafely(directory: ScanDirectory): DirectoryScannerResult? {
        return try {
            scanDirectoryRepository.scanDirectory(directory)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Could not scan ${directory.displayName}", e)
            null
        }
    }
}
