package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.DocumentEntity
import com.example.data.model.FolderEntity
import com.example.data.repository.DocumentRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val documents: List<DocumentEntity> = emptyList(),
    val folders: List<FolderEntity> = emptyList(),
    val selectedFolder: String? = null,
    val searchQuery: String = "",
    val totalDocuments: Int = 0,
    val totalPages: Int = 0,
    val totalSizeBytes: Long = 0L,
    val isLoading: Boolean = false
)

class DocumentViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = DocumentRepository(application)

    private val _selectedFolder = MutableStateFlow<String?>(null)
    val selectedFolder: StateFlow<String?> = _selectedFolder.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    val uiState: StateFlow<HomeUiState> = combine(
        repository.getAllDocuments(),
        repository.getAllFolders(),
        _selectedFolder,
        _searchQuery
    ) { docs, folders, selectedFolder, query ->
        val filtered = docs.filter { doc ->
            val matchesFolder = selectedFolder == null || doc.folder.equals(selectedFolder, ignoreCase = true)
            val matchesQuery = query.isBlank() || doc.title.contains(query, ignoreCase = true) || doc.folder.contains(query, ignoreCase = true)
            matchesFolder && matchesQuery
        }

        val totalPages = docs.sumOf { it.pageCount }
        val totalSize = docs.sumOf { it.fileSizeBytes }

        HomeUiState(
            documents = filtered,
            folders = folders,
            selectedFolder = selectedFolder,
            searchQuery = query,
            totalDocuments = docs.size,
            totalPages = totalPages,
            totalSizeBytes = totalSize,
            isLoading = false
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        HomeUiState(isLoading = true)
    )

    fun selectFolder(folder: String?) {
        _selectedFolder.value = folder
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun createFolder(name: String, colorHex: String = "#2563EB") {
        viewModelScope.launch {
            repository.addFolder(name, colorHex)
        }
    }

    fun deleteDocument(id: Long) {
        viewModelScope.launch {
            repository.deleteDocument(id)
        }
    }

    fun updateDocument(id: Long, newTitle: String, newFolder: String) {
        viewModelScope.launch {
            repository.updateDocumentTitleAndFolder(id, newTitle, newFolder)
        }
    }
}
