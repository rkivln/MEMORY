# Shared synchronization contract (draft v1)

Each entity uses a lowercase UUID string, a monotonically increasing revision, and UTC ISO-8601 timestamps. A `sync_operations` row has an operation UUID, entity UUID/type, revision, operation (`UPSERT`, `TOMBSTONE`, or `RESTORE`), origin device UUID, timestamp, and versionable JSON payload.

Deletion is represented by a tombstone and is never a remote hard-delete. Concurrent revisions must create a `conflict_records` row; a peer must not silently overwrite local content. Attachments are addressed by SHA-256 and transferred from manifests only after hash verification. The transport, QR pairing, and encryption handshake are intentionally not specified until the Android peer implementation is available.
