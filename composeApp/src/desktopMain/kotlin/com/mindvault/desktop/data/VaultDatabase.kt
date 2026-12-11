package com.mindvault.desktop.data

import java.nio.file.Files
import java.sql.Connection
import java.sql.DriverManager
import java.time.Instant

/**
 * Local SQLite store. The schema is deliberately plain SQLite so it remains portable to the
 * Android client; the desktop repository uses the same stable UUID and UTC timestamp contract.
 * SQLDelight's SQLite driver is included for the shared-data layer migration, while JDBC keeps
 * this first desktop schema migration transparent and independently repairable.
 */
class VaultDatabase(private val paths: VaultPaths = VaultPaths.default()) {
    init {
        Class.forName("org.sqlite.JDBC")
        Files.createDirectories(paths.root)
        Files.createDirectories(paths.attachments)
        Files.createDirectories(paths.backups)
    }

    fun <T> read(block: (Connection) -> T): T = connection().use(block)

    fun <T> transaction(block: (Connection) -> T): T = connection().use { connection ->
        connection.autoCommit = false
        try {
            val result = block(connection)
            connection.commit()
            result
        } catch (error: Throwable) {
            runCatching { connection.rollback() }
            throw error
        }
    }

    fun migrate() = transaction { connection ->
        connection.createStatement().use { statement ->
            statement.execute("PRAGMA foreign_keys = ON")
            statement.execute("CREATE TABLE IF NOT EXISTS vault_meta (key TEXT PRIMARY KEY NOT NULL, value TEXT NOT NULL)")
            val version = statement.executeQuery("SELECT value FROM vault_meta WHERE key = 'schema_version'").use { rs ->
                if (rs.next()) rs.getInt(1) else 0
            }
            if (version < 1) createV1(statement)
            if (version < 2) createV2(statement)
            if (version < 3) createV3(statement)
            statement.executeUpdate("INSERT INTO vault_meta(key, value) VALUES ('schema_version', '3') ON CONFLICT(key) DO UPDATE SET value = excluded.value")
            statement.executeUpdate("INSERT INTO vault_meta(key, value) VALUES ('device_id', lower(hex(randomblob(16)))) ON CONFLICT(key) DO NOTHING")
        }
    }

    fun checkpoint() = read { connection -> connection.createStatement().use { it.execute("PRAGMA wal_checkpoint(FULL)") } }

    private fun connection(): Connection = DriverManager.getConnection("jdbc:sqlite:${paths.database.toAbsolutePath()}").apply {
        createStatement().use { it.execute("PRAGMA foreign_keys = ON"); it.execute("PRAGMA busy_timeout = 5000") }
    }

    private fun createV1(s: java.sql.Statement) {
        listOf(
            "CREATE TABLE IF NOT EXISTS collections (id TEXT PRIMARY KEY NOT NULL, name TEXT NOT NULL COLLATE NOCASE, parent_id TEXT REFERENCES collections(id) ON DELETE SET NULL, created_at TEXT NOT NULL, updated_at TEXT NOT NULL, UNIQUE(name, parent_id))",
            "CREATE TABLE IF NOT EXISTS notes (id TEXT PRIMARY KEY NOT NULL, title TEXT NOT NULL DEFAULT '', content TEXT NOT NULL DEFAULT '', kind TEXT NOT NULL DEFAULT 'NOTE', collection_id TEXT REFERENCES collections(id) ON DELETE SET NULL, is_favorite INTEGER NOT NULL DEFAULT 0, is_trashed INTEGER NOT NULL DEFAULT 0, created_at TEXT NOT NULL, updated_at TEXT NOT NULL, opened_at TEXT, revision INTEGER NOT NULL DEFAULT 1, deleted_at TEXT, device_id TEXT NOT NULL, content_hash TEXT)",
            "CREATE TABLE IF NOT EXISTS tags (id TEXT PRIMARY KEY NOT NULL, name TEXT NOT NULL COLLATE NOCASE UNIQUE, created_at TEXT NOT NULL)",
            "CREATE TABLE IF NOT EXISTS note_tags (note_id TEXT NOT NULL REFERENCES notes(id) ON DELETE CASCADE, tag_id TEXT NOT NULL REFERENCES tags(id) ON DELETE CASCADE, PRIMARY KEY(note_id, tag_id))",
            "CREATE TABLE IF NOT EXISTS attachments (id TEXT PRIMARY KEY NOT NULL, note_id TEXT REFERENCES notes(id) ON DELETE SET NULL, file_name TEXT NOT NULL, relative_path TEXT NOT NULL UNIQUE, mime_type TEXT, byte_size INTEGER NOT NULL, sha256 TEXT NOT NULL, created_at TEXT NOT NULL)",
            "CREATE TABLE IF NOT EXISTS web_archives (id TEXT PRIMARY KEY NOT NULL, note_id TEXT NOT NULL REFERENCES notes(id) ON DELETE CASCADE, source_url TEXT NOT NULL, author TEXT, captured_at TEXT NOT NULL, extraction_status TEXT NOT NULL DEFAULT 'PENDING')",
            "CREATE TABLE IF NOT EXISTS research_documents (id TEXT PRIMARY KEY NOT NULL, note_id TEXT NOT NULL REFERENCES notes(id) ON DELETE CASCADE, attachment_id TEXT REFERENCES attachments(id) ON DELETE SET NULL, page_count INTEGER, extraction_status TEXT NOT NULL DEFAULT 'PENDING', reading_progress INTEGER NOT NULL DEFAULT 0)",
            "CREATE TABLE IF NOT EXISTS highlights (id TEXT PRIMARY KEY NOT NULL, research_document_id TEXT NOT NULL REFERENCES research_documents(id) ON DELETE CASCADE, page_number INTEGER NOT NULL, selected_text TEXT NOT NULL, color TEXT, note TEXT, created_at TEXT NOT NULL)",
            "CREATE TABLE IF NOT EXISTS journal_entries (id TEXT PRIMARY KEY NOT NULL, note_id TEXT NOT NULL UNIQUE REFERENCES notes(id) ON DELETE CASCADE, entry_date TEXT NOT NULL UNIQUE)",
            "CREATE TABLE IF NOT EXISTS knowledge_links (id TEXT PRIMARY KEY NOT NULL, source_note_id TEXT NOT NULL REFERENCES notes(id) ON DELETE CASCADE, target_note_id TEXT NOT NULL REFERENCES notes(id) ON DELETE CASCADE, link_type TEXT NOT NULL DEFAULT 'REFERENCE', created_at TEXT NOT NULL, UNIQUE(source_note_id, target_note_id, link_type))",
            "CREATE TABLE IF NOT EXISTS devices (id TEXT PRIMARY KEY NOT NULL, name TEXT NOT NULL, platform TEXT NOT NULL, public_key TEXT, paired_at TEXT NOT NULL, last_sync_at TEXT, status TEXT NOT NULL DEFAULT 'PENDING', revoked_at TEXT)",
            "CREATE TABLE IF NOT EXISTS sync_operations (id TEXT PRIMARY KEY NOT NULL, entity_id TEXT NOT NULL, entity_type TEXT NOT NULL, operation TEXT NOT NULL, revision INTEGER NOT NULL, payload_json TEXT NOT NULL, created_at TEXT NOT NULL, device_id TEXT NOT NULL, synced_at TEXT)",
            "CREATE TABLE IF NOT EXISTS conflict_records (id TEXT PRIMARY KEY NOT NULL, entity_id TEXT NOT NULL, local_revision INTEGER NOT NULL, remote_revision INTEGER NOT NULL, local_payload_json TEXT NOT NULL, remote_payload_json TEXT NOT NULL, status TEXT NOT NULL DEFAULT 'OPEN', created_at TEXT NOT NULL, resolved_at TEXT)",
            "CREATE TABLE IF NOT EXISTS user_settings (key TEXT PRIMARY KEY NOT NULL, value TEXT NOT NULL, updated_at TEXT NOT NULL)",
            "CREATE VIRTUAL TABLE IF NOT EXISTS notes_fts USING fts5(title, content, note_id UNINDEXED)",
            "CREATE INDEX IF NOT EXISTS idx_notes_updated ON notes(updated_at DESC)",
            "CREATE INDEX IF NOT EXISTS idx_notes_active ON notes(is_trashed, kind, updated_at DESC)",
            "CREATE INDEX IF NOT EXISTS idx_sync_pending ON sync_operations(synced_at, created_at)",
            "CREATE TRIGGER IF NOT EXISTS notes_ai AFTER INSERT ON notes BEGIN INSERT INTO notes_fts(rowid, title, content, note_id) VALUES (new.rowid, new.title, new.content, new.id); END",
            "CREATE TRIGGER IF NOT EXISTS notes_au AFTER UPDATE OF title, content ON notes BEGIN INSERT INTO notes_fts(notes_fts, rowid, title, content, note_id) VALUES ('delete', old.rowid, old.title, old.content, old.id); INSERT INTO notes_fts(rowid, title, content, note_id) VALUES (new.rowid, new.title, new.content, new.id); END",
            "CREATE TRIGGER IF NOT EXISTS notes_ad AFTER DELETE ON notes BEGIN INSERT INTO notes_fts(notes_fts, rowid, title, content, note_id) VALUES ('delete', old.rowid, old.title, old.content, old.id); END"
        ).forEach(s::execute)
    }

    private fun createV2(s: java.sql.Statement) {
        // SQLite considers NULL values distinct in a composite unique constraint. Root collections
        // use a NULL parent, so enforce their case-insensitive uniqueness explicitly.
        s.execute("CREATE UNIQUE INDEX IF NOT EXISTS idx_collections_name_parent ON collections(name, COALESCE(parent_id, ''))")
    }

    private fun createV3(s: java.sql.Statement) {
        s.execute("DROP TRIGGER IF EXISTS notes_au")
        s.execute("DROP TRIGGER IF EXISTS notes_ad")
        s.execute("CREATE TRIGGER notes_au AFTER UPDATE OF title, content ON notes BEGIN DELETE FROM notes_fts WHERE rowid = old.rowid; INSERT INTO notes_fts(rowid, title, content, note_id) VALUES (new.rowid, new.title, new.content, new.id); END")
        s.execute("CREATE TRIGGER notes_ad AFTER DELETE ON notes BEGIN DELETE FROM notes_fts WHERE rowid = old.rowid; END")
    }
}
