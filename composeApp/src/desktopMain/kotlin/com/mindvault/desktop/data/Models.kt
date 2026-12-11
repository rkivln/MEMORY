package com.mindvault.desktop.data

import java.time.Instant

enum class KnowledgeKind { NOTE, CAPTURE, JOURNAL, WEB_ARCHIVE, RESEARCH }

data class Note(
    val id: String,
    val title: String,
    val content: String,
    val kind: KnowledgeKind,
    val collectionId: String?,
    val isFavorite: Boolean,
    val isTrashed: Boolean,
    val createdAt: Instant,
    val updatedAt: Instant,
    val revision: Long,
    val tags: List<String> = emptyList()
)

data class Collection(val id: String, val name: String, val parentId: String?, val createdAt: Instant)
data class SearchResult(val note: Note, val snippet: String)
data class BackupResult(val fileName: String, val createdAt: Instant, val bytes: Long)

data class VaultPaths(val root: java.nio.file.Path) {
    val database get() = root.resolve("mindvault.db")
    val attachments get() = root.resolve("attachments")
    val backups get() = root.resolve("backups")

    companion object {
        fun default(): VaultPaths {
            val localAppData = System.getenv("LOCALAPPDATA")?.takeIf { it.isNotBlank() }
                ?: System.getProperty("user.home")
            return VaultPaths(java.nio.file.Paths.get(localAppData, "MindVault"))
        }
    }
}
