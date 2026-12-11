package com.mindvault.desktop

import com.mindvault.desktop.data.SqliteVaultRepository
import com.mindvault.desktop.data.VaultDatabase
import com.mindvault.desktop.data.VaultPaths

object AppContainer {
    private val paths = VaultPaths.default()
    val vault by lazy { SqliteVaultRepository(VaultDatabase(paths), paths) }
}
