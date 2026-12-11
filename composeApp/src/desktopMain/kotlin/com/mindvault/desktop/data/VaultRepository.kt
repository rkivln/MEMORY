package com.mindvault.desktop.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.sql.Connection
import java.time.Instant
import java.util.UUID

interface VaultRepository {
    fun observeNotes(includeTrashed: Boolean = false): Flow<List<Note>>
    suspend fun notes(includeTrashed: Boolean = false): List<Note>
    suspend fun find(id: String): Note?
    suspend fun save(id: String?, title: String, content: String, kind: KnowledgeKind = KnowledgeKind.NOTE, tags: List<String> = emptyList(), collectionId: String? = null): Note
    suspend fun setFavorite(id: String, favorite: Boolean)
    suspend fun moveToTrash(id: String)
    suspend fun restore(id: String)
    suspend fun search(query: String): List<SearchResult>
    suspend fun collections(): List<Collection>
    suspend fun createCollection(name: String, parentId: String? = null): Collection
    suspend fun backup(): BackupResult
    suspend fun restoreFrom(backup: java.nio.file.Path)
    fun storageRoot(): java.nio.file.Path
}

@Serializable private data class SyncPayload(val id: String, val entityType: String, val revision: Long, val changedAt: String, val tombstone: Boolean)

class SqliteVaultRepository(private val database: VaultDatabase, private val paths: VaultPaths = VaultPaths.default()) : VaultRepository {
    private val changes = MutableStateFlow(0L)
    private val json = Json { encodeDefaults = true }

    init { database.migrate() }

    override fun observeNotes(includeTrashed: Boolean): Flow<List<Note>> = changes.map { notesBlocking(includeTrashed) }
    override suspend fun notes(includeTrashed: Boolean): List<Note> = withContext(Dispatchers.IO) { notesBlocking(includeTrashed) }
    override suspend fun find(id: String): Note? = withContext(Dispatchers.IO) { database.read { c -> readNotes(c, "WHERE n.id = ?", listOf(id)).firstOrNull() } }

    override suspend fun save(id: String?, title: String, content: String, kind: KnowledgeKind, tags: List<String>, collectionId: String?): Note = withContext(Dispatchers.IO) {
        val cleanTitle = title.trim().ifBlank { content.lineSequence().firstOrNull()?.trim()?.take(100).orEmpty().ifBlank { "Untitled note" } }
        val noteId = id ?: UUID.randomUUID().toString()
        val now = Instant.now().toString()
        database.transaction { c ->
            val existing = readNotes(c, "WHERE n.id = ?", listOf(noteId)).firstOrNull()
            val revision = (existing?.revision ?: 0) + 1
            if (existing == null) c.prepareStatement("INSERT INTO notes(id,title,content,kind,collection_id,created_at,updated_at,revision,device_id,content_hash) VALUES(?,?,?,?,?,?,?,?,(SELECT value FROM vault_meta WHERE key='device_id'),?)").use { s ->
                s.setString(1, noteId); s.setString(2, cleanTitle); s.setString(3, content); s.setString(4, kind.name); s.setString(5, collectionId); s.setString(6, now); s.setString(7, now); s.setLong(8, revision); s.setString(9, sha256(content)); s.executeUpdate()
            } else c.prepareStatement("UPDATE notes SET title=?,content=?,kind=?,collection_id=?,updated_at=?,revision=?,deleted_at=NULL,content_hash=? WHERE id=?").use { s ->
                s.setString(1, cleanTitle); s.setString(2, content); s.setString(3, kind.name); s.setString(4, collectionId); s.setString(5, now); s.setLong(6, revision); s.setString(7, sha256(content)); s.setString(8, noteId); s.executeUpdate()
            }
            replaceTags(c, noteId, tags)
            recordChange(c, noteId, "NOTE", "UPSERT", revision, now, false)
            readNotes(c, "WHERE n.id = ?", listOf(noteId)).single()
        }.also { signalChange() }
    }

    override suspend fun setFavorite(id: String, favorite: Boolean) = updateFlag(id, "is_favorite", favorite)
    override suspend fun moveToTrash(id: String) = withContext(Dispatchers.IO) { setTrash(id, true) }
    override suspend fun restore(id: String) = withContext(Dispatchers.IO) { setTrash(id, false) }

    override suspend fun search(query: String): List<SearchResult> = withContext(Dispatchers.IO) {
        val tokens = query.trim().split(Regex("\\s+")).filter { it.isNotBlank() }.joinToString(" AND ") { "${it.replace("\"", "")}*" }
        if (tokens.isBlank()) return@withContext emptyList()
        database.read { c ->
            c.prepareStatement("SELECT n.id, snippet(notes_fts, 1, '‹', '›', '…', 16) FROM notes_fts JOIN notes n ON n.id=notes_fts.note_id WHERE notes_fts MATCH ? AND n.is_trashed=0 ORDER BY bm25(notes_fts) LIMIT 100").use { s ->
                s.setString(1, tokens); s.executeQuery().use { rs -> buildList { while (rs.next()) { val note = readNotes(c, "WHERE n.id = ?", listOf(rs.getString(1))).firstOrNull(); if (note != null) add(SearchResult(note, rs.getString(2))) } } }
            }
        }
    }

    override suspend fun collections(): List<Collection> = withContext(Dispatchers.IO) { database.read { c -> c.createStatement().executeQuery("SELECT id,name,parent_id,created_at FROM collections ORDER BY name").use { rs -> buildList { while (rs.next()) add(Collection(rs.getString(1), rs.getString(2), rs.getString(3), Instant.parse(rs.getString(4)))) } } } }
    override suspend fun createCollection(name: String, parentId: String?): Collection = withContext(Dispatchers.IO) {
        require(name.trim().isNotEmpty()) { "A collection needs a name." }; val item = Collection(UUID.randomUUID().toString(), name.trim(), parentId, Instant.now())
        database.transaction { c -> c.prepareStatement("INSERT INTO collections(id,name,parent_id,created_at,updated_at) VALUES(?,?,?,?,?)").use { s -> s.setString(1,item.id); s.setString(2,item.name); s.setString(3,item.parentId); s.setString(4,item.createdAt.toString()); s.setString(5,item.createdAt.toString()); s.executeUpdate() } }; signalChange(); item
    }

    override suspend fun backup(): BackupResult = withContext(Dispatchers.IO) {
        database.checkpoint(); val created = Instant.now(); val target = paths.backups.resolve("mindvault-${created.toString().replace(':', '-')}.db")
        Files.copy(paths.database, target, StandardCopyOption.REPLACE_EXISTING); BackupResult(target.fileName.toString(), created, Files.size(target))
    }
    override suspend fun restoreFrom(backup: java.nio.file.Path) = withContext(Dispatchers.IO) {
        require(Files.exists(backup)) { "Backup file was not found." }; require(Files.size(backup) > 0) { "Backup file is empty." }
        database.checkpoint(); Files.copy(backup, paths.database, StandardCopyOption.REPLACE_EXISTING); database.migrate(); signalChange()
    }
    override fun storageRoot() = paths.root

    private fun notesBlocking(includeTrashed: Boolean) = database.read { c -> readNotes(c, "WHERE n.is_trashed = ?", listOf(if (includeTrashed) "1" else "0")) }
    private fun readNotes(c: Connection, where: String, args: List<String>): List<Note> = c.prepareStatement("SELECT n.id,n.title,n.content,n.kind,n.collection_id,n.is_favorite,n.is_trashed,n.created_at,n.updated_at,n.revision,COALESCE(group_concat(t.name, char(31)), '') FROM notes n LEFT JOIN note_tags nt ON nt.note_id=n.id LEFT JOIN tags t ON t.id=nt.tag_id $where GROUP BY n.id ORDER BY n.updated_at DESC").use { s ->
        args.forEachIndexed { i, arg -> s.setString(i + 1, arg) }; s.executeQuery().use { rs -> buildList { while (rs.next()) add(Note(rs.getString(1),rs.getString(2),rs.getString(3),KnowledgeKind.valueOf(rs.getString(4)),rs.getString(5),rs.getInt(6)==1,rs.getInt(7)==1,Instant.parse(rs.getString(8)),Instant.parse(rs.getString(9)),rs.getLong(10),rs.getString(11).takeIf { it.isNotBlank() }?.split(31.toChar()) ?: emptyList())) } }
    }
    private fun replaceTags(c: Connection, noteId: String, tags: List<String>) { c.prepareStatement("DELETE FROM note_tags WHERE note_id=?").use { it.setString(1,noteId); it.executeUpdate() }; tags.map { it.trim().lowercase() }.filter { it.isNotBlank() }.distinct().forEach { name -> val id = UUID.randomUUID().toString(); c.prepareStatement("INSERT INTO tags(id,name,created_at) VALUES(?,?,?) ON CONFLICT(name) DO NOTHING").use { s -> s.setString(1,id); s.setString(2,name); s.setString(3,Instant.now().toString()); s.executeUpdate() }; c.prepareStatement("INSERT INTO note_tags(note_id,tag_id) SELECT ?,id FROM tags WHERE name=?").use { s -> s.setString(1,noteId); s.setString(2,name); s.executeUpdate() } } }
    private suspend fun updateFlag(id: String, column: String, value: Boolean) = withContext(Dispatchers.IO) { database.transaction { c -> c.prepareStatement("UPDATE notes SET $column=?, updated_at=?, revision=revision+1 WHERE id=?").use { s -> s.setInt(1,if(value)1 else 0); s.setString(2,Instant.now().toString()); s.setString(3,id); s.executeUpdate() } }; signalChange() }
    private fun setTrash(id: String, trashed: Boolean) = database.transaction { c -> val now=Instant.now().toString(); c.prepareStatement("UPDATE notes SET is_trashed=?, deleted_at=?, updated_at=?, revision=revision+1 WHERE id=?").use { s -> s.setInt(1,if(trashed)1 else 0); s.setString(2,if(trashed)now else null); s.setString(3,now); s.setString(4,id); s.executeUpdate() }; val rev=c.prepareStatement("SELECT revision FROM notes WHERE id=?").use { s -> s.setString(1,id); s.executeQuery().use { if(it.next())it.getLong(1) else 0 } }; recordChange(c,id,"NOTE",if(trashed)"TOMBSTONE" else "RESTORE",rev,now,trashed) }.also { signalChange() }
    private fun recordChange(c: Connection, id: String, type: String, operation: String, revision: Long, now: String, tombstone: Boolean) { c.prepareStatement("INSERT INTO sync_operations(id,entity_id,entity_type,operation,revision,payload_json,created_at,device_id) VALUES(?,?,?,?,?,?,?,(SELECT value FROM vault_meta WHERE key='device_id'))").use { s -> s.setString(1,UUID.randomUUID().toString()); s.setString(2,id); s.setString(3,type); s.setString(4,operation); s.setLong(5,revision); s.setString(6,json.encodeToString(SyncPayload(id,type,revision,now,tombstone))); s.setString(7,now); s.executeUpdate() } }
    private fun signalChange() { changes.value++ }
    private fun sha256(value: String): String = MessageDigest.getInstance("SHA-256").digest(value.toByteArray()).joinToString("") { "%02x".format(it) }
}
