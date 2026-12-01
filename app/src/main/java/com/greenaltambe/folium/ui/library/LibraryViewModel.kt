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
import com.greenaltambe.folium.data.db.Book
import com.greenaltambe.folium.data.db.BookRepository
import kotlinx.coroutines.launch

sealed class LibraryUiState {
    object Loading : LibraryUiState()
    data class Success(val library: List<Book>) : LibraryUiState()
    data class Error(val exception: Throwable) : LibraryUiState()
}

class LibraryViewModel(
    private val bookRepository: BookRepository
) : ViewModel() {
    private var _uiState by mutableStateOf<LibraryUiState>(LibraryUiState.Loading)
    val uiState: LibraryUiState
        get() = _uiState

    companion object {
        val Factory : ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as FoliumApplication).container
                val bookRepository = container.bookRepository
                LibraryViewModel(
                    bookRepository = bookRepository,
                )
            }
        }
    }

    init {
        loadLibrary()
    }

    fun loadLibrary() {
        _uiState = LibraryUiState.Loading
        viewModelScope.launch {
            bookRepository.observeBooks().collect {
                _uiState = LibraryUiState.Success(it)
            }
        }
    }
}