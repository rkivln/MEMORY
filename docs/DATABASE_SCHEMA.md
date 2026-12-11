# Database schema

Schema version 3 creates `notes`, `collections`, `tags`, `note_tags`, `attachments`, `web_archives`, `research_documents`, `highlights`, `journal_entries`, `knowledge_links`, `devices`, `sync_operations`, `conflict_records`, `user_settings`, and FTS5 `notes_fts`. Version 2 adds a normalized-root collection uniqueness index because SQLite treats `NULL` composite-key values as distinct. Version 3 repairs FTS update/delete triggers for the contentful FTS table.

Notes are soft-deleted (`is_trashed`, `deleted_at`); attachments are stored under the vault attachment directory, not BLOBs. Schema migration is transactional and `vault_meta.schema_version` records the applied version.
