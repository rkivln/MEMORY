# Architecture

MindVault is a local-first Compose Desktop client. `ui/` contains the presentation shell and `VaultViewModel`; `data/` owns SQLite schema migration, transactions, repository access, FTS search, backup, and sync-operation logging. `AppContainer` is the composition root.

The database is the source of truth. UI state is refreshed from repository flows after each committed transaction. UUIDs and ISO-8601 UTC timestamps are used for every durable entity.
