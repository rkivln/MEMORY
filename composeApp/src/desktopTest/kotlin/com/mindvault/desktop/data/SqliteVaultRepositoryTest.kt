package com.mindvault.desktop.data

import kotlinx.coroutines.runBlocking
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class SqliteVaultRepositoryTest {
    private val root = createTempDirectory("mindvault-test-")
    private val paths = VaultPaths(root)
    private val repository = SqliteVaultRepository(VaultDatabase(paths), paths)

    @AfterTest
    fun cleanup() { root.toFile().deleteRecursively() }

    @Test
    fun `save normalizes tags and FTS finds content`() = runBlocking {
        val note = repository.save(null, "Research plan", "Graph-based retrieval is local and private.", tags = listOf("AI", " research ", "AI"))

        assertEquals(listOf("ai", "research"), note.tags.sorted())
        assertEquals(note.id, repository.search("retrieval").single().note.id)
        assertTrue(repository.search("private").single().snippet.contains("‹private›"))
    }

    @Test
    fun `trash hides a note from search and restoration returns it`() = runBlocking {
        val note = repository.save(null, "Keep me", "recoverable knowledge")
        repository.moveToTrash(note.id)

        assertTrue(repository.notes().isEmpty())
        assertTrue(repository.search("recoverable").isEmpty())
        assertTrue(repository.notes(includeTrashed = true).single().isTrashed)

        repository.restore(note.id)
        assertFalse(repository.notes().single().isTrashed)
        assertEquals(note.id, repository.search("recoverable").single().note.id)
    }

    @Test
    fun `backup and restore retain committed data`() = runBlocking {
        val note = repository.save(null, "Original", "a durable first revision")
        val backup = repository.backup()
        repository.save(note.id, "Changed", "a later revision")

        repository.restoreFrom(paths.backups.resolve(backup.fileName))
        val restored = assertNotNull(repository.find(note.id))
        assertEquals("Original", restored.title)
        assertEquals("a durable first revision", restored.content)
    }

    @Test
    fun `collection names are case insensitive`() = runBlocking {
        repository.createCollection("Research")
        val duplicate = runCatching { repository.createCollection("research") }

        assertTrue(duplicate.isFailure)
        assertEquals(listOf("Research"), repository.collections().map { it.name })
    }
}
