package com.mindvault.desktop.ui

import com.mindvault.desktop.data.Collection
import com.mindvault.desktop.data.KnowledgeKind
import com.mindvault.desktop.data.Note
import com.mindvault.desktop.data.SearchResult
import com.mindvault.desktop.data.VaultRepository
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter

internal class VaultViewModel(private val repository: VaultRepository) {
    private val scope = MainScope()
    private var autosave: Job? = null
    var notes by androidx.compose.runtime.mutableStateOf<List<Note>>(emptyList()); private set
    var trashed by androidx.compose.runtime.mutableStateOf<List<Note>>(emptyList()); private set
    var collections by androidx.compose.runtime.mutableStateOf<List<Collection>>(emptyList()); private set
    var results by androidx.compose.runtime.mutableStateOf<List<SearchResult>>(emptyList()); private set
    var selected by androidx.compose.runtime.mutableStateOf<Note?>(null); private set
    var title by androidx.compose.runtime.mutableStateOf(""); private set
    var content by androidx.compose.runtime.mutableStateOf(""); private set
    var tags by androidx.compose.runtime.mutableStateOf(""); private set
    var message by androidx.compose.runtime.mutableStateOf<String?>(null); private set
    init { scope.launch { repository.observeNotes(false).collectLatest { current -> notes = current; if (selected != null) selected = current.firstOrNull { it.id == selected?.id } ?: selected } }; refreshSecondary() }
    fun newNote(kind: KnowledgeKind = KnowledgeKind.NOTE) { autosave?.cancel(); selected = null; title = ""; content = ""; tags = ""; message = if (kind == KnowledgeKind.CAPTURE) "Capture is saved locally as you type." else null }
    fun select(note: Note) { autosave?.cancel(); selected = note; title = note.title; content = note.content; tags = note.tags.joinToString(", "); message = null }
    fun editTitle(value: String) { title = value; scheduleSave() }
    fun editContent(value: String) { content = value; scheduleSave() }
    fun editTags(value: String) { tags = value; scheduleSave() }
    fun insertMarkdown(prefix: String, suffix: String = "") { content += if (content.isBlank()) "$prefix$suffix" else "\n$prefix$suffix"; scheduleSave() }
    fun saveNow(kind: KnowledgeKind = KnowledgeKind.NOTE) { autosave?.cancel(); scope.launch { save(kind) } }
    private fun scheduleSave() { autosave?.cancel(); autosave = scope.launch { delay(650); if (title.isNotBlank() || content.isNotBlank()) save(KnowledgeKind.NOTE) } }
    private suspend fun save(kind: KnowledgeKind) { if (title.isBlank() && content.isBlank()) return; val saved = repository.save(selected?.id, title, content, kind, tags.split(',').map(String::trim)); selected = saved; title = saved.title; content = saved.content; tags = saved.tags.joinToString(", "); message = "Saved ${DateTimeFormatter.ofPattern("HH:mm").withZone(java.time.ZoneId.systemDefault()).format(saved.updatedAt)}" }
    fun toggleFavorite() { selected?.let { note -> scope.launch { repository.setFavorite(note.id, !note.isFavorite) } } }
    fun trashSelected() { selected?.let { note -> scope.launch { repository.moveToTrash(note.id); selected = null; title = ""; content = ""; tags = ""; message = "Moved to Trash"; refreshSecondary() } } }
    fun restore(note: Note) { scope.launch { repository.restore(note.id); refreshSecondary(); message = "Restored note" } }
    fun search(query: String) { scope.launch { results = if (query.isBlank()) emptyList() else repository.search(query) } }
    fun createCollection(name: String) { scope.launch { runCatching { repository.createCollection(name) }.onSuccess { collections = repository.collections(); message = "Collection created" }.onFailure { message = it.message } } }
    fun createBackup() { scope.launch { runCatching { repository.backup() }.onSuccess { message = "Backup saved: ${it.fileName}" }.onFailure { message = "Backup failed: ${it.message}" } } }
    fun storageLocation() = repository.storageRoot().toString()
    private fun refreshSecondary() { scope.launch { trashed = repository.notes(true).filter { it.isTrashed }; collections = repository.collections() } }
}
