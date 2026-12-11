package com.mindvault.desktop

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import com.mindvault.desktop.ui.MindVaultApp

fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "MindVault"
    ) {
        MindVaultApp()
    }
}
