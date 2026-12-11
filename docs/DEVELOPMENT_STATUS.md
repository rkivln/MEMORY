# Development status

## Module 2 — implemented foundation

- Versioned local SQLite initialization, foreign keys, WAL checkpoint support, indexes, transactions, FTS5, and backup/restore primitives.
- Durable notes, tags, collections, favorites, trash/tombstones, attachments metadata, archive/research/highlight/journal/link schema, settings, device metadata, conflicts, and change operations.
- Persistent note editor with debounced autosave, Quick Capture, search, tags, favorites, trash restoration, collections, and local backup action.
- Repository tests cover tag normalization, FTS discovery, trash/restore, collection uniqueness, and backup/restore.
- Schema migrations v2 and v3 respectively protect root-collection uniqueness and repair FTS update/delete triggers.
- `:composeApp:desktopTest` passes after the storage/UI integration.

## Module 3 — complete

- The sidebar is collapsible and the content list/workspace divider is mouse-resizable (260–520 dp).
- `Ctrl+K` focuses the persistent FTS search field; navigation controls remain keyboard focusable.
- `:composeApp:check` passes after the workspace interaction update.

## Known limitations / next step

Module 4 is next: durable rich-text block editing, editor commands, note history, attachments, and internal references. Web extraction, PDF rendering, graph visualization, journal UI, transport pairing, restore UI, and the remainder of Modules 5–18 have not yet been implemented. The SQLDelight SQLite dependency is present for shared-layer adoption; the first versioned desktop schema uses explicit JDBC migrations so the on-disk format and recovery path remain auditable.
